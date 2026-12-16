package com.kbank.ui.screen;

import com.kbank.ui.ApplicationState;
import com.kbank.ui.MainApp;
import com.kbank.ui.api.ApiException;
import com.kbank.ui.components.Dialogs;
import com.kbank.ui.components.KButton;
import com.kbank.ui.components.PageHeader;
import com.kbank.ui.components.StatusBadge;
import com.kbank.ui.model.AdminTransaction;
import com.kbank.ui.model.CustomerAccount;
import com.kbank.ui.util.Async;
import com.kbank.ui.util.Formatters;
import com.kbank.ui.util.MoneyOperationInput;
import com.kbank.ui.util.SubmissionGuard;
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
import java.util.Optional;

/**
 * Customer account details backed by GET /api/accounts/{accountId}. The
 * backend owns ownership, status and balance rules. Deposits and withdrawals
 * are only offered for ACTIVE accounts, require client validation and an
 * explicit confirmation, and refresh the account from the server afterwards.
 */
public final class CustomerAccountDetailsScreen extends ScrollPane {

    private final long accountId;
    private final String summaryAccountNumber;
    private final Runnable onBack;
    private final SubmissionGuard operationGuard = new SubmissionGuard();

    private final VBox page = new VBox(20);
    private final VBox balanceSection = new VBox();
    private final VBox detailsSection = new VBox();
    private final VBox actionsSection = new VBox();

    private final Label statusLabel = new Label();
    private final ProgressIndicator spinner = new ProgressIndicator();
    private final Button backButton = KButton.outline("‹  Back to Accounts");
    private final Button refreshButton = KButton.outline("Refresh");

    private Button depositButton;
    private Button withdrawButton;

    public CustomerAccountDetailsScreen(CustomerAccount summary, Runnable onBack) {
        this.accountId = summary == null || summary.getId() == null ? -1L : summary.getId();
        this.summaryAccountNumber = summary == null ? null : summary.getAccountNumber();
        this.onBack = onBack;

        setFitToWidth(true);
        setHbarPolicy(ScrollBarPolicy.NEVER);
        setVbarPolicy(ScrollBarPolicy.AS_NEEDED);
        getStyleClass().add("kb-page-scroll");

        page.getStyleClass().add("kb-page");
        setContent(page);

        VBox content = new VBox(20);
        content.getChildren().addAll(balanceSection, detailsSection, actionsSection, statusRow());
        page.getChildren().addAll(header(), content);

        load();
    }

    private HBox header() {
        backButton.setOnAction(e -> {
            if (onBack != null) {
                onBack.run();
            }
        });
        refreshButton.setOnAction(e -> load());

        String subtitle = summaryAccountNumber == null || summaryAccountNumber.isBlank()
                ? "Your MERIDIAN account."
                : "Account " + summaryAccountNumber;
        VBox pageHeader = PageHeader.create("Account Details", subtitle);
        HBox.setHgrow(pageHeader, Priority.ALWAYS);

        HBox header = new HBox(16);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getChildren().addAll(backButton, pageHeader, refreshButton);
        return header;
    }

    private HBox statusRow() {
        spinner.setPrefSize(16, 16);
        spinner.getStyleClass().add("kb-busy");

        statusLabel.getStyleClass().addAll("kb-page-status", "kb-status-muted");
        statusLabel.setWrapText(true);

        HBox row = new HBox(10);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getChildren().addAll(spinner, statusLabel);
        return row;
    }

    private void load() {
        if (accountId <= 0) {
            showError(new ApiException(404, "Account not found"));
            return;
        }

        spinner.setVisible(true);
        spinner.setManaged(true);
        refreshButton.setDisable(true);
        backButton.setDisable(false);
        depositButton = null;
        withdrawButton = null;
        balanceSection.getChildren().clear();
        detailsSection.getChildren().clear();
        actionsSection.getChildren().clear();
        setStatus("Loading account details…", false);

        Async.call(
                () -> ApplicationState.instance().api().getMyAccount(token(), accountId),
                this::showAccount,
                this::showError);
    }

    private void showAccount(CustomerAccount account) {
        spinner.setVisible(false);
        spinner.setManaged(false);
        refreshButton.setDisable(false);

        if (account == null) {
            showError(new ApiException(500, "Account details were not returned."));
            return;
        }

        render(account);
        setStatus("Account details are up to date.", false);
    }

    private void showError(ApiException error) {
        if (UiErrors.isSessionExpired(error)) {
            MainApp.handleSessionExpired();
            return;
        }

        spinner.setVisible(false);
        spinner.setManaged(false);
        refreshButton.setDisable(false);
        backButton.setDisable(false);
        balanceSection.getChildren().clear();
        actionsSection.getChildren().clear();
        depositButton = null;
        withdrawButton = null;

        String message = error.statusCode() == 404
                ? "The requested account was not found."
                : UiErrors.message(error);
        setStatus(message, true);

        VBox section = section("Account Unavailable");
        Label note = new Label(message);
        note.getStyleClass().add("kb-muted");
        note.setWrapText(true);
        section.getChildren().add(note);
        detailsSection.getChildren().setAll(section);
    }

    private void render(CustomerAccount account) {
        renderBalance(account);
        renderDetails(account);
        renderActions(account);
    }

    private void renderBalance(CustomerAccount account) {
        VBox card = new VBox(6);
        card.getStyleClass().add("kb-balance-card");

        Label caption = new Label("Current Balance");
        caption.getStyleClass().add("kb-balance-caption");

        BigDecimal balance = account.getBalance();
        Label amount = new Label(balance == null ? "—" : "PHP " + Formatters.money(balance));
        amount.getStyleClass().add("kb-balance-amount");

        Label sub = new Label("Refreshed from the MERIDIAN ledger.");
        sub.getStyleClass().add("kb-balance-sub");

        card.getChildren().addAll(caption, amount, sub);
        balanceSection.getChildren().setAll(card);
    }

    private void renderDetails(CustomerAccount account) {
        VBox section = section("Account Information");

        GridPane grid = new GridPane();
        grid.setHgap(64);
        grid.setVgap(12);
        grid.add(detail("Account Number", account.getAccountNumber()), 0, 0);
        grid.add(detail("Account Type", account.getAccountType()), 1, 0);
        grid.add(detail("Status", StatusBadge.of(account.getStatus(), "—")), 0, 1);
        grid.add(detail("Opened", Formatters.date(account.getCreatedAt())), 1, 1);
        grid.add(detail("Last Updated", Formatters.date(account.getUpdatedAt())), 2, 0);

        section.getChildren().add(grid);
        detailsSection.getChildren().setAll(section);
    }

    private void renderActions(CustomerAccount account) {
        VBox section = section("Money Movement");

        if (CustomerAccountOperations.canMoveMoney(account)) {
            Label hint = new Label(
                    "Deposits and withdrawals are validated by MERIDIAN. "
                            + "You will be asked to confirm the amount before it is submitted.");
            hint.getStyleClass().add("kb-muted");
            hint.setWrapText(true);

            depositButton = KButton.primary("Deposit");
            depositButton.setOnAction(e -> beginOperation("Deposit", account));

            withdrawButton = KButton.outline("Withdraw");
            withdrawButton.setOnAction(e -> beginOperation("Withdraw", account));

            HBox buttons = new HBox(10);
            buttons.setAlignment(Pos.CENTER_LEFT);
            buttons.getChildren().addAll(depositButton, withdrawButton);

            section.getChildren().addAll(hint, buttons);
        } else {
            Label note = new Label(CustomerAccountOperations.unavailableReason(account));
            note.getStyleClass().add("kb-muted");
            note.setWrapText(true);
            section.getChildren().add(note);
        }

        actionsSection.getChildren().setAll(section);
    }

    private void beginOperation(String action, CustomerAccount account) {
        if (!operationGuard.begin()) {
            return;
        }

        Optional<MoneyOperationInput> input = MoneyOperationDialog.show(action, account);
        if (input.isEmpty()) {
            operationGuard.finish();
            return;
        }
        MoneyOperationInput operation = input.get();

        if (!Dialogs.confirm(action + " Funds", confirmation(action, account, operation))) {
            operationGuard.finish();
            return;
        }

        setOperationBusy(true, action);
        Async.call(
                () -> submit(action, operation),
                transaction -> {
                    operationGuard.finish();
                    setOperationBusy(false, action);
                    Dialogs.info(action + " Successful", successMessage(action, transaction));
                    load();
                },
                error -> {
                    operationGuard.finish();
                    setOperationBusy(false, action);
                    if (UiErrors.isSessionExpired(error)) {
                        MainApp.handleSessionExpired();
                        return;
                    }
                    String message = UiErrors.accountOperationMessage(error);
                    setStatus(message, true);
                    Dialogs.error(action + " Failed", message);
                });
    }

    private AdminTransaction submit(String action, MoneyOperationInput operation) {
        String token = token();
        if ("Deposit".equals(action)) {
            return ApplicationState.instance().api()
                    .deposit(token, accountId, operation.amount(), operation.description());
        }
        return ApplicationState.instance().api()
                .withdraw(token, accountId, operation.amount(), operation.description());
    }

    private void setOperationBusy(boolean busy, String action) {
        if (depositButton != null) {
            depositButton.setDisable(busy);
        }
        if (withdrawButton != null) {
            withdrawButton.setDisable(busy);
        }
        refreshButton.setDisable(busy);
        backButton.setDisable(busy);
        spinner.setVisible(busy);
        spinner.setManaged(busy);
        if (busy) {
            setStatus(action + " in progress. Please wait…", false);
        }
    }

    private static String confirmation(String action, CustomerAccount account, MoneyOperationInput operation) {
        String number = account == null || account.getAccountNumber() == null
                ? "—"
                : account.getAccountNumber();
        String preposition = "Deposit".equals(action) ? " to " : " from ";
        String description = operation.description() == null
                ? ""
                : "\n\nDescription: " + operation.description();
        return action + " PHP " + Formatters.money(operation.amount())
                + preposition + "account " + number + "?"
                + description
                + "\n\nMERIDIAN will validate the amount before updating your balance.";
    }

    private static String successMessage(String action, AdminTransaction transaction) {
        StringBuilder message = new StringBuilder(action).append(" completed.");
        if (transaction != null) {
            if (transaction.getAmount() != null) {
                message.append("\nAmount: PHP ").append(Formatters.money(transaction.getAmount()));
            }
            if (transaction.getBalanceAfter() != null) {
                message.append("\nNew balance: PHP ")
                        .append(Formatters.money(transaction.getBalanceAfter()));
            }
            if (transaction.getReferenceNumber() != null
                    && !transaction.getReferenceNumber().isBlank()) {
                message.append("\nReference: ").append(transaction.getReferenceNumber());
            }
        }
        message.append("\n\nThe account balance has been refreshed from MERIDIAN.");
        return message.toString();
    }

    private void setStatus(String message, boolean error) {
        statusLabel.getStyleClass().removeAll("kb-status-muted", "kb-status-error");
        statusLabel.getStyleClass().add(error ? "kb-status-error" : "kb-status-muted");
        statusLabel.setText(message);
    }

    private String token() {
        return ApplicationState.instance().token();
    }

    private VBox section(String title) {
        VBox box = new VBox(14);
        box.getStyleClass().add("kb-section");
        Label heading = new Label(title);
        heading.getStyleClass().add("kb-section-title");
        box.getChildren().add(heading);
        return box;
    }

    private HBox detail(String label, Node value) {
        Label key = new Label(label);
        key.getStyleClass().add("kb-detail-label");
        HBox box = new HBox(12);
        box.setAlignment(Pos.CENTER_LEFT);
        box.getChildren().addAll(key, value);
        return box;
    }

    private HBox detail(String label, String value) {
        Label current = new Label(value == null || value.isBlank() ? "—" : value);
        current.getStyleClass().add("kb-detail-value");
        return detail(label, (Node) current);
    }
}
