package com.kbank.ui.screen;

import com.kbank.ui.ApplicationState;
import com.kbank.ui.MainApp;
import com.kbank.ui.api.ApiException;
import com.kbank.ui.components.KButton;
import com.kbank.ui.components.PageHeader;
import com.kbank.ui.model.AdminTransaction;
import com.kbank.ui.util.Async;
import com.kbank.ui.util.Formatters;
import com.kbank.ui.util.TransactionDisplay;
import com.kbank.ui.util.UiErrors;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Read-only customer transaction details.
 * <p>
 * The full record is loaded from GET /api/transactions/{transactionId}, which
 * lets the backend re-check ownership. Nothing is edited, deleted, reversed or
 * recreated, and missing fields are shown honestly rather than invented.
 */
public final class CustomerTransactionDetailsScreen extends ScrollPane {

    private final Long transactionId;
    private final Map<Long, String> accountNumbers;
    private final Runnable onBack;

    private final VBox page = new VBox(20);
    private final VBox body = new VBox(20);
    private final Label statusLabel = new Label();
    private final ProgressIndicator spinner = new ProgressIndicator();
    private final Button retryButton = KButton.primary("Retry");

    public CustomerTransactionDetailsScreen(Long transactionId,
                                            Map<Long, String> accountNumbers,
                                            Runnable onBack) {
        this.transactionId = transactionId;
        this.accountNumbers = accountNumbers == null
                ? Map.of()
                : java.util.Collections.unmodifiableMap(new java.util.LinkedHashMap<>(accountNumbers));
        this.onBack = onBack;

        setFitToWidth(true);
        setHbarPolicy(ScrollBarPolicy.NEVER);
        setVbarPolicy(ScrollBarPolicy.AS_NEEDED);
        getStyleClass().add("kb-page-scroll");

        page.getStyleClass().add("kb-page");
        setContent(page);

        page.getChildren().addAll(header(), body, statusRow());
        load();
    }

    private HBox header() {
        Button back = KButton.outline("Back to Transactions");
        back.setOnAction(e -> {
            if (onBack != null) {
                onBack.run();
            }
        });

        VBox pageHeader = PageHeader.create(
                "Transaction Details",
                "A read-only record from the MERIDIAN transaction ledger.");
        HBox.setHgrow(pageHeader, Priority.ALWAYS);

        HBox header = new HBox(16);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getChildren().addAll(back, pageHeader);
        return header;
    }

    private HBox statusRow() {
        spinner.setPrefSize(16, 16);
        spinner.getStyleClass().add("kb-busy");

        statusLabel.getStyleClass().addAll("kb-page-status", "kb-status-muted");
        statusLabel.setWrapText(true);

        retryButton.getStyleClass().add("kb-btn-small");
        retryButton.setVisible(false);
        retryButton.setManaged(false);
        retryButton.setOnAction(e -> load());

        HBox row = new HBox(10);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getChildren().addAll(spinner, statusLabel, retryButton);
        return row;
    }

    private void load() {
        body.getChildren().clear();

        if (transactionId == null) {
            showFailure("This transaction could not be identified.");
            return;
        }

        spinner.setVisible(true);
        spinner.setManaged(true);
        retryButton.setVisible(false);
        retryButton.setManaged(false);
        setStatus("Loading transaction details…", false);

        Async.call(
                () -> ApplicationState.instance().api().getTransaction(token(), transactionId),
                this::showTransaction,
                this::showError);
    }

    private void showTransaction(AdminTransaction transaction) {
        if (transaction == null) {
            showFailure("The server returned an empty transaction response.");
            return;
        }

        spinner.setVisible(false);
        spinner.setManaged(false);
        retryButton.setVisible(false);
        retryButton.setManaged(false);

        body.getChildren().setAll(
                transactionSection(transaction),
                balanceSection(transaction),
                descriptionSection(transaction),
                readOnlyNote());
        setStatus("Transaction details are up to date.", false);
    }

    private VBox transactionSection(AdminTransaction transaction) {
        VBox section = section("Transaction");
        GridPane grid = grid();
        grid.add(detail("Reference Number", transaction.getReferenceNumber()), 0, 0);
        grid.add(detail("Transaction Type",
                TransactionDisplay.typeLabel(transaction.getTransactionType())), 1, 0);
        grid.add(detail("Account", accountNumber(transaction.getAccountId())), 2, 0);
        grid.add(detail("Related Account",
                accountNumber(transaction.getRelatedAccountId())), 0, 1);
        grid.add(detail("Date/Time", Formatters.date(transaction.getCreatedAt())), 1, 1);
        section.getChildren().add(grid);
        return section;
    }

    private VBox balanceSection(AdminTransaction transaction) {
        VBox section = section("Balances");
        GridPane grid = grid();
        grid.add(detail("Amount", amount(transaction)), 0, 0);
        grid.add(detail("Balance Before", money(transaction.getBalanceBefore())), 1, 0);
        grid.add(detail("Balance After", money(transaction.getBalanceAfter())), 2, 0);
        section.getChildren().add(grid);
        return section;
    }

    private VBox descriptionSection(AdminTransaction transaction) {
        VBox section = section("Description");
        Label description = new Label(TransactionDisplay.descriptionText(transaction));
        description.getStyleClass().add("kb-detail-value");
        description.setWrapText(true);
        section.getChildren().add(description);
        return section;
    }

    private Label readOnlyNote() {
        Label note = new Label(
                "Transactions are read-only. They cannot be edited, deleted or recreated.");
        note.getStyleClass().add("kb-muted");
        note.setWrapText(true);
        return note;
    }

    private void showError(ApiException error) {
        if (UiErrors.isSessionExpired(error)) {
            MainApp.handleSessionExpired();
            return;
        }
        showFailure(UiErrors.message(error));
    }

    private void showFailure(String message) {
        spinner.setVisible(false);
        spinner.setManaged(false);
        retryButton.setVisible(true);
        retryButton.setManaged(true);
        body.getChildren().clear();
        setStatus(message, true);
    }

    private String accountNumber(Long accountId) {
        if (accountId == null) {
            return "—";
        }
        String number = accountNumbers.get(accountId);
        return number == null || number.isBlank() ? "#" + accountId : number;
    }

    private Label amount(AdminTransaction transaction) {
        Label label = new Label(TransactionDisplay.amountText(transaction));
        label.getStyleClass().add("kb-money");
        if (transaction.getAmount() != null) {
            String type = transaction.getTransactionType();
            if (TransactionDisplay.isCredit(type)) {
                label.getStyleClass().add("kb-money-credit");
            } else if (TransactionDisplay.isDebit(type)) {
                label.getStyleClass().add("kb-money-debit");
            }
        }
        return label;
    }

    private Label money(BigDecimal value) {
        Label label = new Label(value == null ? "—" : "PHP " + Formatters.money(value));
        label.getStyleClass().add("kb-money");
        return label;
    }

    private void setStatus(String message, boolean error) {
        statusLabel.getStyleClass().removeAll("kb-status-muted", "kb-status-error");
        statusLabel.getStyleClass().add(error ? "kb-status-error" : "kb-status-muted");
        statusLabel.setText(message);
    }

    private VBox section(String title) {
        VBox box = new VBox(14);
        box.getStyleClass().add("kb-section");
        Label heading = new Label(title);
        heading.getStyleClass().add("kb-section-title");
        box.getChildren().add(heading);
        return box;
    }

    private GridPane grid() {
        GridPane grid = new GridPane();
        grid.setHgap(48);
        grid.setVgap(12);
        return grid;
    }

    private HBox detail(String label, String value) {
        Label current = new Label(value == null || value.isBlank() ? "—" : value);
        current.getStyleClass().add("kb-detail-value");
        current.setWrapText(true);
        return detail(label, current);
    }

    private HBox detail(String label, Node value) {
        Label key = new Label(label);
        key.getStyleClass().add("kb-detail-label");
        HBox box = new HBox(12);
        box.setAlignment(Pos.CENTER_LEFT);
        box.getChildren().addAll(key, value);
        return box;
    }

    private String token() {
        return ApplicationState.instance().token();
    }
}
