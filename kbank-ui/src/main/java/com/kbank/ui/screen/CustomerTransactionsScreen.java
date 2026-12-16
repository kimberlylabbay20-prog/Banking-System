package com.kbank.ui.screen;

import com.kbank.ui.ApplicationState;
import com.kbank.ui.MainApp;
import com.kbank.ui.api.ApiException;
import com.kbank.ui.components.KButton;
import com.kbank.ui.components.PageHeader;
import com.kbank.ui.model.AdminTransaction;
import com.kbank.ui.model.CustomerAccount;
import com.kbank.ui.model.CustomerAccountTypes;
import com.kbank.ui.model.TransactionPage;
import com.kbank.ui.util.Async;
import com.kbank.ui.util.Formatters;
import com.kbank.ui.util.TransactionDisplay;
import com.kbank.ui.util.UiErrors;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Customer transaction history backed by the customer's own account endpoints.
 * <p>
 * The account list comes from GET /api/accounts and each page of history from
 * GET /api/accounts/{accountId}/transactions. The backend enforces ownership,
 * ordering and paging; this screen displays exactly what it returns and never
 * fabricates a status, type or balance. History is strictly read-only.
 */
public final class CustomerTransactionsScreen extends ScrollPane {

    private static final int PAGE_SIZE = 20;

    private final Consumer<TransactionSelection> onView;
    private final CustomerTransactionsModel model = new CustomerTransactionsModel();

    private final VBox page = new VBox(20);
    private final ComboBox<CustomerAccount> accountBox = new ComboBox<>();
    private final TableView<AdminTransaction> table = new TableView<>();
    private final Label tablePlaceholder = new Label("Loading transactions…");

    private final Label pageLabel = new Label("Page 1 of 1");
    private final Label captionLabel = new Label();
    private final Button previousButton = KButton.outline("‹  Previous");
    private final Button nextButton = KButton.outline("Next  ›");
    private final Button refreshButton = KButton.outline("Refresh");

    private final Label statusLabel = new Label();
    private final ProgressIndicator spinner = new ProgressIndicator();
    private final Button retryButton = KButton.primary("Retry");

    private List<CustomerAccount> accounts = List.of();
    private Long selectedAccountId;
    private int requestedPage;
    private long sequence;
    private boolean loading;
    private boolean suppressSelection;

    public CustomerTransactionsScreen(Consumer<TransactionSelection> onView) {
        this.onView = onView;

        setFitToWidth(true);
        setHbarPolicy(ScrollBarPolicy.NEVER);
        setVbarPolicy(ScrollBarPolicy.AS_NEEDED);
        getStyleClass().add("kb-page-scroll");

        page.getStyleClass().add("kb-page");
        setContent(page);

        configureAccountBox();
        buildTable();

        page.getChildren().addAll(
                header(),
                accountSection(),
                historySection(),
                statusRow());

        reloadAccounts(true);
    }

    private HBox header() {
        refreshButton.setOnAction(e -> reloadAccounts(false));

        VBox pageHeader = PageHeader.create(
                "Transactions",
                "Review the read-only history of your MERIDIAN accounts.");
        HBox.setHgrow(pageHeader, Priority.ALWAYS);

        HBox header = new HBox(16);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getChildren().addAll(pageHeader, refreshButton);
        return header;
    }

    private VBox accountSection() {
        VBox section = new VBox(12);
        section.getStyleClass().add("kb-section");

        Label heading = new Label("Choose an account");
        heading.getStyleClass().add("kb-section-title");

        Label hint = new Label(
                "History is shown for one account at a time. "
                        + "MERIDIAN only returns transactions that belong to your accessible accounts.");
        hint.getStyleClass().add("kb-muted");
        hint.setWrapText(true);

        Label fieldLabel = new Label("Account");
        fieldLabel.getStyleClass().add("kb-form-label");

        accountBox.setMaxWidth(Double.MAX_VALUE);
        accountBox.getStyleClass().add("kb-field");
        accountBox.setPromptText("Select an account");

        HBox row = new HBox(12);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getChildren().addAll(fieldLabel, accountBox);
        HBox.setHgrow(accountBox, Priority.ALWAYS);

        section.getChildren().addAll(heading, hint, row);
        return section;
    }

    private VBox historySection() {
        VBox section = new VBox(12);
        section.getStyleClass().add("kb-section");

        Label heading = new Label("Transaction history");
        heading.getStyleClass().add("kb-section-title");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        captionLabel.getStyleClass().add("kb-muted");

        HBox titleRow = new HBox(12);
        titleRow.setAlignment(Pos.CENTER_LEFT);
        titleRow.getChildren().addAll(heading, spacer, captionLabel);

        table.setPlaceholder(tablePlaceholder);
        table.setPrefHeight(360);
        table.setMinHeight(220);

        pageLabel.getStyleClass().add("kb-page-label");
        previousButton.setOnAction(e -> goTo(model.page() - 1));
        nextButton.setOnAction(e -> goTo(model.page() + 1));
        previousButton.setDisable(true);
        nextButton.setDisable(true);

        HBox paging = new HBox(12);
        paging.setAlignment(Pos.CENTER_LEFT);
        paging.getChildren().addAll(previousButton, pageLabel, nextButton);

        section.getChildren().addAll(titleRow, table, paging);
        return section;
    }

    private HBox statusRow() {
        spinner.setPrefSize(16, 16);
        spinner.getStyleClass().add("kb-busy");
        spinner.setVisible(true);
        spinner.setManaged(true);

        statusLabel.getStyleClass().addAll("kb-page-status", "kb-status-muted");
        statusLabel.setWrapText(true);

        retryButton.getStyleClass().add("kb-btn-small");
        retryButton.setVisible(false);
        retryButton.setManaged(false);
        retryButton.setOnAction(e -> reloadAccounts(true));

        HBox row = new HBox(10);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getChildren().addAll(spinner, statusLabel, retryButton);
        return row;
    }

    private void configureAccountBox() {
        accountBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(CustomerAccount account) {
                return account == null ? "" : accountLabel(account);
            }

            @Override
            public CustomerAccount fromString(String value) {
                return null;
            }
        });
        accountBox.valueProperty().addListener((observable, oldValue, newValue) -> {
            if (suppressSelection) {
                return;
            }
            selectedAccountId = newValue == null ? null : newValue.getId();
            loadPage(0);
        });
    }

    private void buildTable() {
        TableColumn<AdminTransaction, String> dateCol =
                column("Date/Time", transaction -> Formatters.date(transaction.getCreatedAt()));
        dateCol.setPrefWidth(150);

        TableColumn<AdminTransaction, String> typeCol =
                column("Type", transaction -> TransactionDisplay.typeLabel(
                        transaction.getTransactionType()));
        typeCol.setPrefWidth(130);

        TableColumn<AdminTransaction, String> amountCol = new TableColumn<>("Amount");
        amountCol.setPrefWidth(150);
        amountCol.setCellValueFactory(c ->
                new ReadOnlyStringWrapper(TransactionDisplay.amountText(c.getValue())));
        amountCol.setCellFactory(col -> new AmountCell());

        TableColumn<AdminTransaction, String> descriptionCol =
                column("Description", transaction -> TransactionDisplay.descriptionText(transaction));
        descriptionCol.setPrefWidth(260);

        TableColumn<AdminTransaction, AdminTransaction> viewCol = new TableColumn<>("Details");
        viewCol.setPrefWidth(100);
        viewCol.setSortable(false);
        viewCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        viewCol.setCellFactory(col -> new ViewCell());

        table.getColumns().addAll(dateCol, typeCol, amountCol, descriptionCol, viewCol);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setRowFactory(tv -> {
            TableRow<AdminTransaction> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) {
                    open(row.getItem());
                }
            });
            return row;
        });
    }

    /**
     * Reloads the customer's account list. {@code resetPage} is used for the
     * initial load and retry; a plain refresh preserves the current page.
     */
    private void reloadAccounts(boolean resetPage) {
        long request = ++sequence;
        requestedPage = resetPage ? 0 : Math.max(0, requestedPage);
        setLoading(true);
        table.getItems().clear();
        tablePlaceholder.setText("Loading transactions…");
        setStatus("Loading your accounts…", false);

        Async.call(
                () -> ApplicationState.instance().api().getMyAccounts(token()),
                loaded -> {
                    if (request != sequence) {
                        return;
                    }
                    showAccounts(loaded);
                },
                error -> {
                    if (request != sequence) {
                        return;
                    }
                    showError(error);
                });
    }

    private void showAccounts(List<CustomerAccount> loaded) {
        List<CustomerAccount> safe = new ArrayList<>();
        if (loaded != null) {
            for (CustomerAccount account : loaded) {
                if (account != null) {
                    safe.add(account);
                }
            }
        }

        accounts = List.copyOf(safe);

        Long previousId = selectedAccountId;
        suppressSelection = true;
        accountBox.getItems().setAll(accounts);
        CustomerAccount selected = findAccount(previousId);
        if (selected == null) {
            selected = accounts.isEmpty() ? null : accounts.get(0);
            requestedPage = 0;
        }
        accountBox.setValue(selected);
        selectedAccountId = selected == null ? null : selected.getId();
        suppressSelection = false;

        if (accounts.isEmpty()) {
            showNoAccounts();
            return;
        }
        loadPage(requestedPage);
    }

    private void loadPage(int pageNumber) {
        Long accountId = selectedAccountId;
        if (accountId == null) {
            showNoAccounts();
            return;
        }

        long request = ++sequence;
        requestedPage = Math.max(0, pageNumber);
        setLoading(true);
        table.getItems().clear();
        tablePlaceholder.setText("Loading transactions…");
        captionLabel.setText("");
        setStatus("Loading transactions…", false);

        Async.call(
                () -> ApplicationState.instance().api().getAccountTransactions(
                        token(), accountId, requestedPage, PAGE_SIZE),
                data -> {
                    if (request != sequence) {
                        return;
                    }
                    showPage(data);
                },
                error -> {
                    if (request != sequence) {
                        return;
                    }
                    showError(error);
                });
    }

    private void showPage(TransactionPage data) {
        setLoading(false);
        model.loaded(data);
        table.getItems().setAll(model.transactions());
        pageLabel.setText("Page " + model.displayPage() + " of " + model.displayTotalPages());
        captionLabel.setText(model.totalElements() == 1
                ? "1 transaction in total."
                : model.totalElements() + " transactions in total.");
        updatePaging();

        if (model.state() == CustomerTransactionsModel.State.EMPTY) {
            tablePlaceholder.setText("No transactions for this account yet.");
            setStatus("There are no transactions to show for this account.", false);
        } else {
            tablePlaceholder.setText("No transactions to show.");
            setStatus("Showing " + model.transactions().size() + " transactions.", false);
        }
    }

    private void showNoAccounts() {
        setLoading(false);
        model.loaded(null);
        table.getItems().clear();
        pageLabel.setText("Page 1 of 1");
        captionLabel.setText("");
        updatePaging();
        tablePlaceholder.setText("No accounts are linked to your profile.");
        setStatus("You need at least one MERIDIAN account to view transactions.", false);
    }

    private void showError(ApiException error) {
        if (UiErrors.isSessionExpired(error)) {
            MainApp.handleSessionExpired();
            return;
        }

        setLoading(false);
        String message = UiErrors.message(error);
        model.failed(message);
        table.getItems().clear();
        tablePlaceholder.setText("Transactions could not be loaded.");
        pageLabel.setText("Page 1 of 1");
        captionLabel.setText("");
        updatePaging();
        setStatus(message, true);
        retryButton.setVisible(true);
        retryButton.setManaged(true);
    }

    private void goTo(int pageNumber) {
        if (loading) {
            return;
        }
        loadPage(Math.max(0, pageNumber));
    }

    private void setLoading(boolean busy) {
        loading = busy;
        accountBox.setDisable(busy);
        refreshButton.setDisable(busy);
        spinner.setVisible(busy);
        spinner.setManaged(busy);
        retryButton.setVisible(false);
        retryButton.setManaged(false);
        if (busy) {
            previousButton.setDisable(true);
            nextButton.setDisable(true);
        }
    }

    private void updatePaging() {
        previousButton.setDisable(loading || !model.hasPrevious());
        nextButton.setDisable(loading || !model.hasNext());
    }

    private void setStatus(String message, boolean error) {
        statusLabel.getStyleClass().removeAll("kb-status-muted", "kb-status-error");
        statusLabel.getStyleClass().add(error ? "kb-status-error" : "kb-status-muted");
        statusLabel.setText(message);
    }

    private CustomerAccount findAccount(Long id) {
        if (id == null) {
            return null;
        }
        for (CustomerAccount account : accounts) {
            if (id.equals(account.getId())) {
                return account;
            }
        }
        return null;
    }

    private void open(AdminTransaction transaction) {
        if (transaction == null || transaction.getId() == null || onView == null) {
            return;
        }
        onView.accept(new TransactionSelection(transaction.getId(), accountNumbers()));
    }

    private Map<Long, String> accountNumbers() {
        Map<Long, String> numbers = new LinkedHashMap<>();
        for (CustomerAccount account : accounts) {
            if (account.getId() != null) {
                numbers.put(account.getId(), account.getAccountNumber());
            }
        }
        return numbers;
    }

    private static String accountLabel(CustomerAccount account) {
        String number = Formatters.nullable(account.getAccountNumber());
        String type = CustomerAccountTypes.display(account.getAccountType());
        String status = Formatters.nullable(account.getStatus());
        return number + " · " + type + " · " + status;
    }

    private String token() {
        return ApplicationState.instance().token();
    }

    private static <T> TableColumn<T, String> column(String title,
                                                     java.util.function.Function<T, String> extract) {
        TableColumn<T, String> column = new TableColumn<>(title);
        column.setCellValueFactory(data -> new ReadOnlyStringWrapper(extract.apply(data.getValue())));
        return column;
    }

    private static final class AmountCell extends TableCell<AdminTransaction, String> {
        @Override
        protected void updateItem(String value, boolean empty) {
            super.updateItem(value, empty);
            AdminTransaction transaction = getTableRow() == null ? null : getTableRow().getItem();
            if (empty || transaction == null) {
                setText(null);
                setGraphic(null);
                return;
            }
            Label label = new Label(value);
            label.getStyleClass().add("kb-money");
            if (transaction.getAmount() != null) {
                String type = transaction.getTransactionType();
                if (TransactionDisplay.isCredit(type)) {
                    label.getStyleClass().add("kb-money-credit");
                } else if (TransactionDisplay.isDebit(type)) {
                    label.getStyleClass().add("kb-money-debit");
                }
            }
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
            Button view = KButton.outline("View");
            view.getStyleClass().add("kb-btn-small");
            view.setOnAction(e -> open(transaction));
            setText(null);
            setGraphic(view);
        }
    }

    /**
     * Carries the ledger id to load authoritatively, plus the account numbers
     * already known to the UI so the details view can label account ids.
     */
    public record TransactionSelection(Long transactionId, Map<Long, String> accountNumbers) {
    }
}
