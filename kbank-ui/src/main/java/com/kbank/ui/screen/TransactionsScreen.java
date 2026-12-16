package com.kbank.ui.screen;

import com.kbank.ui.ApplicationState;
import com.kbank.ui.api.ApiException;
import com.kbank.ui.components.KButton;
import com.kbank.ui.components.PageHeader;
import com.kbank.ui.model.AdminAccount;
import com.kbank.ui.model.AdminTransaction;
import com.kbank.ui.model.TransactionPage;
import com.kbank.ui.util.Async;
import com.kbank.ui.util.Formatters;
import com.kbank.ui.util.UiErrors;
import com.kbank.ui.MainApp;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Read-only admin transaction history backed by GET /api/admin/transactions
 * with page-based navigation. Account numbers are resolved from the existing
 * GET /api/admin/accounts endpoint. No edit/delete/reverse/create actions.
 */
public final class TransactionsScreen extends VBox {

    private static final int PAGE_SIZE = 20;

    private final TableView<AdminTransaction> table = new TableView<>();
    private final Label statusLabel = new Label();
    private final Label pageLabel = new Label("Page 1 of 1");
    private final Label captionLabel = new Label();
    private final Button previousButton = KButton.outline("‹  Previous");
    private final Button nextButton = KButton.outline("Next  ›");
    private final ProgressIndicator spinner = new ProgressIndicator();
    private final Consumer<TransactionSelection> onView;

    private int page;
    private long sequence;
    private Map<Long, String> accountNumbers = new LinkedHashMap<>();

    public TransactionsScreen(Consumer<TransactionSelection> onView) {
        this.onView = onView;
        getStyleClass().add("kb-page");

        VBox pageHeader = PageHeader.create("Transactions", "Read-only history across all accounts.");
        HBox header = new HBox(16);
        header.setAlignment(Pos.CENTER_LEFT);
        Button refresh = KButton.outline("Refresh");
        refresh.setOnAction(e -> load());
        HBox.setHgrow(pageHeader, Priority.ALWAYS);
        header.getChildren().addAll(pageHeader, refresh);

        buildTable();
        table.setPlaceholder(new Label("No transactions found."));

        HBox paging = new HBox(12);
        paging.setAlignment(Pos.CENTER_LEFT);
        pageLabel.getStyleClass().add("kb-page-label");
        previousButton.setOnAction(e -> goTo(page - 1));
        nextButton.setOnAction(e -> goTo(page + 1));
        captionLabel.getStyleClass().add("kb-page-label");
        captionLabel.getStyleClass().add("kb-muted");
        paging.getChildren().addAll(previousButton, pageLabel, nextButton, captionLabel);

        spinner.setPrefSize(16, 16);
        spinner.getStyleClass().add("kb-busy");

        HBox loading = new HBox(10);
        loading.setAlignment(Pos.CENTER_LEFT);
        statusLabel.getStyleClass().add("kb-page-status");
        statusLabel.getStyleClass().add("kb-status-muted");
        loading.getChildren().addAll(spinner, statusLabel);

        getChildren().addAll(header, table, paging, loading);
        load();
    }

    private void buildTable() {
        TableColumn<AdminTransaction, String> dateCol = column("Date", c -> Formatters.date(c.getCreatedAt()));
        dateCol.setPrefWidth(140);

        TableColumn<AdminTransaction, String> refCol = column("Reference Number", AdminTransaction::getReferenceNumber);
        refCol.setPrefWidth(190);

        TableColumn<AdminTransaction, String> typeCol = column("Transaction Type", AdminTransaction::getTransactionType);
        typeCol.setPrefWidth(130);

        TableColumn<AdminTransaction, String> accountCol =
                column("Account", c -> accountNumber(c.getAccountId()));
        accountCol.setPrefWidth(150);

        TableColumn<AdminTransaction, String> amountCol = new TableColumn<>("Amount");
        amountCol.setPrefWidth(130);
        amountCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(Formatters.signedMoney(c.getValue().getAmount())));
        amountCol.setCellFactory(col -> new AmountCell());

        TableColumn<AdminTransaction, String> descCol =
                column("Description", c -> Formatters.nullable(c.getDescription()));
        descCol.setPrefWidth(220);

        TableColumn<AdminTransaction, AdminTransaction> viewCol = new TableColumn<>("View");
        viewCol.setPrefWidth(90);
        viewCol.setSortable(false);
        viewCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        viewCol.setCellFactory(col -> new ViewCell());

        table.getColumns().addAll(dateCol, refCol, typeCol, accountCol, amountCol, descCol, viewCol);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
    }

    private void goTo(int newPage) {
        load(Math.max(0, newPage));
    }

    private void load() {
        load(page);
    }

    private void load(int newPage) {
        long request = ++sequence;
        spinner.setVisible(true);
        spinner.setManaged(true);
        statusLabel.setText("Loading transactions…");
        statusLabel.getStyleClass().remove("kb-status-error");
        statusLabel.getStyleClass().add("kb-status-muted");

        Async.call(
                () -> {
                    String token = ApplicationState.instance().token();
                    List<AdminAccount> accounts = ApplicationState.instance().api().adminAccounts(token);
                    Map<Long, String> numbers = new LinkedHashMap<>();
                    for (AdminAccount account : accounts) {
                        numbers.put(account.getId(), account.getAccountNumber());
                    }
                    TransactionPage data = ApplicationState.instance().api().adminTransactions(token, newPage, PAGE_SIZE);
                    return new PageData(data, numbers);
                },
                result -> {
                    if (request != sequence) {
                        return;
                    }
                    showPage(result);
                },
                error -> {
                    if (request != sequence) {
                        return;
                    }
                    showError(error);
                });
    }

    private void showPage(PageData result) {
        spinner.setVisible(false);
        spinner.setManaged(false);
        accountNumbers = result.accounts();

        TransactionPage data = result.page();
        table.getItems().setAll(data.getTransactions());

        int totalPages = Math.max(1, data.getTotalPages());
        page = Math.max(0, Math.min(data.getPage(), totalPages - 1));
        pageLabel.setText("Page " + (page + 1) + " of " + totalPages);
        previousButton.setDisable(page <= 0);
        nextButton.setDisable(page >= totalPages - 1);
        captionLabel.setText(data.getTotalElements() + " transactions in total.");
        statusLabel.setText("Showing " + data.getTransactions().size() + " transactions.");
    }

    private void showError(ApiException error) {

        if (UiErrors.isSessionExpired(error)) {
            MainApp.handleSessionExpired();
            return;
        }
        spinner.setVisible(false);
        spinner.setManaged(false);
        table.getItems().clear();
        statusLabel.getStyleClass().remove("kb-status-muted");
        statusLabel.getStyleClass().add("kb-status-error");
        statusLabel.setText(UiErrors.message(error));
    }

    private void open(AdminTransaction transaction) {
        if (transaction != null && onView != null) {
            onView.accept(new TransactionSelection(transaction, new LinkedHashMap<>(accountNumbers)));
        }
    }

    private String accountNumber(Long accountId) {
        if (accountId == null) {
            return "—";
        }
        String number = accountNumbers.get(accountId);
        return number == null || number.isBlank() ? ("#" + accountId) : number;
    }

    private String token() {
        return ApplicationState.instance().token();
    }

    private static TableColumn<AdminTransaction, String> column(String title, java.util.function.Function<AdminTransaction, String> extract) {
        TableColumn<AdminTransaction, String> column = new TableColumn<>(title);
        column.setCellValueFactory(data -> new ReadOnlyStringWrapper(extract.apply(data.getValue())));
        return column;
    }

    private static final class AmountCell extends TableCell<AdminTransaction, String> {
        @Override
        protected void updateItem(String value, boolean empty) {
            super.updateItem(value, empty);
            if (empty || getTableRow() == null || getTableRow().getItem() == null) {
                setText(null);
                setGraphic(null);
                return;
            }
            AdminTransaction transaction = (AdminTransaction) getTableRow().getItem();
            Label label = new Label(value);
            label.getStyleClass().add("kb-money");
            label.getStyleClass().add(transaction.isCredit() ? "kb-money-credit" : "kb-money-debit");
            setGraphic(label);
            setText(null);
            setAlignment(Pos.CENTER_RIGHT);
        }
    }

    private final class ViewCell extends TableCell<AdminTransaction, AdminTransaction> {
        @Override
        protected void updateItem(AdminTransaction transaction, boolean empty) {
            super.updateItem(transaction, empty);
            if (empty || transaction == null) {
                setText(null);
                setGraphic(null);
                return;
            }
            Button view = KButton.primary("View");
            view.getStyleClass().add("kb-btn-small");
            view.setOnAction(e -> open(transaction));
            setText(null);
            setGraphic(view);
        }
    }

    private record PageData(TransactionPage page, Map<Long, String> accounts) {
    }

    public record TransactionSelection(AdminTransaction transaction, Map<Long, String> accounts) {
    }
}