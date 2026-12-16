package com.kbank.ui.screen;

import com.kbank.ui.ApplicationState;
import com.kbank.ui.MainApp;
import com.kbank.ui.api.ApiException;
import com.kbank.ui.components.Dialogs;
import com.kbank.ui.components.KButton;
import com.kbank.ui.components.PageHeader;
import com.kbank.ui.components.StatusBadge;
import com.kbank.ui.model.CustomerAccount;
import com.kbank.ui.model.CustomerAccountTypes;
import com.kbank.ui.util.Async;
import com.kbank.ui.util.Formatters;
import com.kbank.ui.util.SubmissionGuard;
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

import java.math.BigDecimal;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Customer-facing account list backed by GET /api/accounts. Opening an account
 * uses POST /api/accounts and accepts the backend's 201 response. Only the
 * backend account types are offered; balances and statuses are displayed
 * exactly as returned and are never changed locally.
 */
public final class CustomerAccountsScreen extends ScrollPane {

    private final Consumer<CustomerAccount> onView;
    private final CustomerAccountsModel model = new CustomerAccountsModel();
    private final SubmissionGuard createGuard = new SubmissionGuard();

    private final VBox page = new VBox(20);
    private final TableView<CustomerAccount> table = new TableView<>();
    private final Label tablePlaceholder = new Label("Loading accounts…");

    private final ComboBox<String> typeBox = new ComboBox<>();
    private final Button createButton = KButton.primary("Open Account");
    private final Label createStatus = new Label();

    private final Label statusLabel = new Label();
    private final ProgressIndicator spinner = new ProgressIndicator();
    private final Button refreshButton = KButton.outline("Refresh");
    private final Button retryButton = KButton.primary("Retry");

    public CustomerAccountsScreen(Consumer<CustomerAccount> onView) {
        this.onView = onView;

        setFitToWidth(true);
        setHbarPolicy(ScrollBarPolicy.NEVER);
        setVbarPolicy(ScrollBarPolicy.AS_NEEDED);
        getStyleClass().add("kb-page-scroll");

        page.getStyleClass().add("kb-page");
        setContent(page);

        buildTable();

        page.getChildren().addAll(
                header(),
                openAccountSection(),
                accountsSection(),
                statusRow());

        load();
    }

    private HBox header() {
        refreshButton.setOnAction(e -> load());

        VBox pageHeader = PageHeader.create(
                "My Accounts",
                "Review your MERIDIAN accounts, balances and account status.");
        HBox.setHgrow(pageHeader, Priority.ALWAYS);

        HBox header = new HBox(16);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getChildren().addAll(pageHeader, refreshButton);
        return header;
    }

    private VBox openAccountSection() {
        VBox section = new VBox(12);
        section.getStyleClass().add("kb-section");

        Label heading = new Label("Open a new account");
        heading.getStyleClass().add("kb-section-title");

        Label hint = new Label(
                "Choose one of the account types offered by MERIDIAN. "
                        + "The bank generates the account number and sets the starting balance.");
        hint.getStyleClass().add("kb-muted");
        hint.setWrapText(true);

        Label typeLabel = new Label("Account type");
        typeLabel.getStyleClass().add("kb-form-label");

        typeBox.getItems().setAll(CustomerAccountTypes.SUPPORTED);
        typeBox.setPromptText("Select account type");
        typeBox.getStyleClass().add("kb-field");
        typeBox.setPrefWidth(190);
        typeBox.setMaxWidth(190);
        typeBox.setOnAction(e -> setCreateStatus(
                "Choose an account type to open a new account.", false));

        createButton.setOnAction(e -> createAccount());

        HBox form = new HBox(12);
        form.setAlignment(Pos.CENTER_LEFT);
        form.getChildren().addAll(typeLabel, typeBox, createButton);

        createStatus.getStyleClass().addAll("kb-page-status", "kb-status-muted");
        createStatus.setWrapText(true);

        section.getChildren().addAll(heading, hint, form, createStatus);
        return section;
    }

    private VBox accountsSection() {
        VBox section = new VBox(12);
        section.getStyleClass().add("kb-section");

        Label heading = new Label("Your accounts");
        heading.getStyleClass().add("kb-section-title");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label note = new Label("Balances are read from the MERIDIAN ledger.");
        note.getStyleClass().add("kb-muted");

        HBox titleRow = new HBox(12);
        titleRow.setAlignment(Pos.CENTER_LEFT);
        titleRow.getChildren().addAll(heading, spacer, note);

        table.setPlaceholder(tablePlaceholder);
        table.setPrefHeight(320);
        table.setMinHeight(200);

        section.getChildren().addAll(titleRow, table);
        return section;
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
        model.loading();
        refreshButton.setDisable(true);
        retryButton.setVisible(false);
        retryButton.setManaged(false);
        spinner.setVisible(true);
        spinner.setManaged(true);
        table.getItems().clear();
        tablePlaceholder.setText("Loading accounts…");
        setStatus("Loading your accounts…", false);

        Async.call(
                () -> ApplicationState.instance().api().getMyAccounts(token()),
                this::showAccounts,
                this::showError);
    }

    private void showAccounts(List<CustomerAccount> accounts) {
        spinner.setVisible(false);
        spinner.setManaged(false);
        refreshButton.setDisable(false);

        model.loaded(accounts);
        table.getItems().setAll(model.accounts());

        if (model.state() == CustomerAccountsModel.State.EMPTY) {
            tablePlaceholder.setText("You do not have any accounts yet. Open one above.");
            setStatus("No accounts are linked to your profile yet.", false);
        } else {
            tablePlaceholder.setText("No accounts to show.");
            setStatus("Showing " + accountCount(model.accounts().size())
                    + " · " + model.activeCount() + " active.", false);
        }
    }

    private void showError(ApiException error) {
        if (UiErrors.isSessionExpired(error)) {
            MainApp.handleSessionExpired();
            return;
        }

        spinner.setVisible(false);
        spinner.setManaged(false);
        refreshButton.setDisable(false);
        retryButton.setVisible(true);
        retryButton.setManaged(true);

        String message = UiErrors.message(error);
        model.failed(message);
        table.getItems().clear();
        tablePlaceholder.setText("Accounts could not be loaded.");
        setStatus(message, true);
    }

    private void createAccount() {
        String type = CustomerAccountTypes.normalize(typeBox.getValue());
        if (type == null) {
            setCreateStatus("Select an account type before opening an account.", true);
            return;
        }
        if (!createGuard.begin()) {
            return;
        }
        String displayType = CustomerAccountTypes.display(type);
        if (!Dialogs.confirm("Open a " + displayType + " Account",
                "Open a new " + displayType + " account? "
                        + "MERIDIAN will generate the account number and set the starting balance.")) {
            createGuard.finish();
            return;
        }

        setCreating(true);
        Async.call(
                () -> ApplicationState.instance().api().createAccount(token(), type),
                account -> {
                    createGuard.finish();
                    setCreating(false);
                    String number = account == null
                            ? "—"
                            : Formatters.nullable(account.getAccountNumber());
                    setCreateStatus("Account opened. It is listed below.", false);
                    Dialogs.info("Account Opened",
                            "Your new " + displayType + " account " + number + " is ready.");
                    load();
                },
                error -> {
                    createGuard.finish();
                    setCreating(false);
                    if (UiErrors.isSessionExpired(error)) {
                        MainApp.handleSessionExpired();
                        return;
                    }
                    String message = UiErrors.message(error);
                    setCreateStatus(message, true);
                    setStatus(message, true);
                    Dialogs.error("Account Could Not Be Opened", message);
                });
    }

    private void setCreating(boolean creating) {
        createButton.setDisable(creating);
        typeBox.setDisable(creating);
        refreshButton.setDisable(creating);
        spinner.setVisible(creating);
        spinner.setManaged(creating);
        if (creating) {
            setStatus("Opening your new account…", false);
        }
    }

    private void setStatus(String message, boolean error) {
        statusLabel.getStyleClass().removeAll("kb-status-muted", "kb-status-error");
        statusLabel.getStyleClass().add(error ? "kb-status-error" : "kb-status-muted");
        statusLabel.setText(message);
    }

    private void setCreateStatus(String message, boolean error) {
        createStatus.getStyleClass().removeAll("kb-status-muted", "kb-status-error");
        createStatus.getStyleClass().add(error ? "kb-status-error" : "kb-status-muted");
        createStatus.setText(message);
    }

    private void buildTable() {
        TableColumn<CustomerAccount, String> numberCol =
                column("Account Number", account -> Formatters.nullable(account.getAccountNumber()));
        numberCol.setPrefWidth(180);

        TableColumn<CustomerAccount, String> typeCol =
                column("Account Type", account -> CustomerAccountTypes.display(account.getAccountType()));
        typeCol.setPrefWidth(130);

        TableColumn<CustomerAccount, String> balanceCol = new TableColumn<>("Balance");
        balanceCol.setPrefWidth(150);
        balanceCol.setCellValueFactory(c ->
                new ReadOnlyStringWrapper(displayMoney(c.getValue().getBalance())));
        balanceCol.setCellFactory(col -> new MoneyCell());

        TableColumn<CustomerAccount, String> statusCol = new TableColumn<>("Status");
        statusCol.setPrefWidth(120);
        statusCol.setCellValueFactory(c ->
                new ReadOnlyStringWrapper(Formatters.nullable(c.getValue().getStatus())));
        statusCol.setCellFactory(col -> new StatusCell());

        TableColumn<CustomerAccount, CustomerAccount> viewCol = new TableColumn<>("Details");
        viewCol.setPrefWidth(100);
        viewCol.setSortable(false);
        viewCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        viewCol.setCellFactory(col -> new ViewCell());

        table.getColumns().addAll(numberCol, typeCol, balanceCol, statusCol, viewCol);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setRowFactory(tv -> {
            TableRow<CustomerAccount> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) {
                    open(row.getItem());
                }
            });
            return row;
        });
    }

    private static <T> TableColumn<T, String> column(String title, Function<T, String> extract) {
        TableColumn<T, String> column = new TableColumn<>(title);
        column.setCellValueFactory(data -> new ReadOnlyStringWrapper(extract.apply(data.getValue())));
        return column;
    }

    private static String displayMoney(BigDecimal value) {
        return value == null ? "—" : Formatters.money(value);
    }

    private static String accountCount(int count) {
        return count + (count == 1 ? " account" : " accounts");
    }

    private void open(CustomerAccount account) {
        if (account != null && onView != null) {
            onView.accept(account);
        }
    }

    private String token() {
        return ApplicationState.instance().token();
    }

    private static final class MoneyCell extends TableCell<CustomerAccount, String> {
        @Override
        protected void updateItem(String value, boolean empty) {
            super.updateItem(value, empty);
            if (empty) {
                setText(null);
                setGraphic(null);
                return;
            }
            Label label = new Label(value);
            label.getStyleClass().add("kb-money");
            setGraphic(label);
            setText(null);
            setAlignment(Pos.CENTER_RIGHT);
        }
    }

    private static final class StatusCell extends TableCell<CustomerAccount, String> {
        @Override
        protected void updateItem(String status, boolean empty) {
            super.updateItem(status, empty);
            CustomerAccount account = getTableRow() == null ? null : getTableRow().getItem();
            if (empty || account == null) {
                setText(null);
                setGraphic(null);
                return;
            }
            setText(null);
            setGraphic(StatusBadge.of(account.getStatus(), "—"));
            setAlignment(Pos.CENTER_LEFT);
        }
    }

    private final class ViewCell extends TableCell<CustomerAccount, CustomerAccount> {
        @Override
        protected void updateItem(CustomerAccount account, boolean empty) {
            super.updateItem(account, empty);
            if (empty || account == null) {
                setText(null);
                setGraphic(null);
                return;
            }
            Button view = KButton.outline("View");
            view.getStyleClass().add("kb-btn-small");
            view.setOnAction(e -> open(account));
            setText(null);
            setGraphic(view);
        }
    }
}
