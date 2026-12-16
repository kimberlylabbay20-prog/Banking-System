package com.kbank.ui.screen;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import com.kbank.ui.ApplicationState;
import com.kbank.ui.MainApp;
import com.kbank.ui.api.ApiClient;
import com.kbank.ui.api.ApiException;
import com.kbank.ui.components.Brand;
import com.kbank.ui.components.Icon;
import com.kbank.ui.components.KButton;
import com.kbank.ui.components.PageHeader;
import com.kbank.ui.components.StatusBadge;
import com.kbank.ui.components.SummaryCard;
import com.kbank.ui.model.AdminTransaction;
import com.kbank.ui.model.CustomerAccount;
import com.kbank.ui.model.CustomerAccountTypes;
import com.kbank.ui.model.CustomerProfile;
import com.kbank.ui.model.TransactionPage;
import com.kbank.ui.model.UserSession;
import com.kbank.ui.util.Async;
import com.kbank.ui.util.Formatters;
import com.kbank.ui.util.TransactionDisplay;
import com.kbank.ui.util.UiErrors;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

/**
 * Customer dashboard backed by the authenticated customer's own endpoints.
 * <p>
 * Identity comes from GET /api/customers/me, the account snapshot from
 * GET /api/accounts (which already carries each balance), and recent activity
 * from the per-account GET /api/accounts/{accountId}/transactions endpoint.
 * No dashboard figure is invented.
 * <p>
 * Each section loads independently: a failed profile or transaction request
 * does not hide accounts that loaded successfully, and a failed account
 * request does not hide transactions that are still available. A monotonically
 * increasing request sequence prevents a slow, superseded response from
 * overwriting newer dashboard state.
 */
public final class CustomerDashboardScreen extends ScrollPane {

    // Fetching the dashboard limit from every account guarantees the merged
    // list is genuinely the newest N across all accounts: a lower-ranked
    // transaction in one account cannot outrank N newer transactions in that
    // same account.
    private static final int RECENT_PER_ACCOUNT = CustomerDashboardModel.MAX_RECENT_TRANSACTIONS;

    private final CustomerDashboardModel model = new CustomerDashboardModel();
    private final VBox page = new VBox(20);

    private final Label totalBalanceValue = new Label("-");
    private final Label accountsValue = new Label("-");
    private final Label activeAccountsValue = new Label("-");
    private final Label welcomeName = new Label("Welcome");

    private final TableView<CustomerAccount> accountsTable = new TableView<>();
    private final TableView<AdminTransaction> transactionsTable = new TableView<>();
    private final Label accountsPlaceholder = new Label("Loading accounts...");
    private final Label transactionsPlaceholder = new Label("Loading recent activity...");
    private final Map<Long, String> accountNumbers = new HashMap<>();

    private final Label statusLabel = new Label();
    private final Label transactionsNote = new Label();
    private final ProgressIndicator spinner = new ProgressIndicator();
    private final Button refreshButton = KButton.outline("Refresh");
    private final Button retryButton = KButton.primary("Retry");

    private final Runnable onAccounts;
    private final Runnable onTransfer;
    private final Runnable onTransactions;
    private final Runnable onProfile;

    private long sequence;

    public CustomerDashboardScreen(Runnable onAccounts,
                                   Runnable onTransfer,
                                   Runnable onTransactions,
                                   Runnable onProfile) {
        this.onAccounts = onAccounts;
        this.onTransfer = onTransfer;
        this.onTransactions = onTransactions;
        this.onProfile = onProfile;

        setFitToWidth(true);
        setHbarPolicy(ScrollBarPolicy.NEVER);
        setVbarPolicy(ScrollBarPolicy.AS_NEEDED);
        getStyleClass().add("kb-page-scroll");

        page.getStyleClass().add("kb-page");
        setContent(page);

        buildAccountTable();
        buildTransactionTable();

        page.getChildren().addAll(
                header(),
                welcomeSection(),
                quickActions(),
                kycSection(),
                summaryCards(),
                accountsSection(),
                transactionsSection(),
                statusRow());

        load();
    }

    private HBox header() {
        refreshButton.setOnAction(e -> load());
        refreshButton.setGraphic(Icon.REFRESH.node(16, Color.web("#641821")));

        VBox pageHeader = PageHeader.create(
                "Dashboard",
                Brand.NAME + " " + Brand.CUSTOMER_PORTAL.toLowerCase()
                        + " - Your accounts, balances and recent activity.");
        HBox.setHgrow(pageHeader, Priority.ALWAYS);

        HBox header = new HBox(16);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getChildren().addAll(pageHeader, refreshButton);
        return header;
    }

    private VBox welcomeSection() {
        VBox section = new VBox(7);
        section.getStyleClass().add("meridian-hero");

        Label kicker = new Label("YOUR FINANCIAL DIRECTION");
        kicker.getStyleClass().add("meridian-hero-kicker");

        welcomeName.getStyleClass().add("meridian-hero-title");
        welcomeName.setWrapText(true);

        Label detail = new Label(
                "Welcome to " + Brand.NAME + " online banking. Manage your accounts, "
                        + "transfer funds, review transactions or update your profile.");
        detail.getStyleClass().add("meridian-hero-text");
        detail.setWrapText(true);

        section.getChildren().addAll(kicker, welcomeName, detail);
        return section;
    }

    private VBox kycSection() {
        return new KycSection();
    }

    private HBox quickActions() {
        Label label = new Label("Quick actions");
        label.getStyleClass().add("kb-page-label");

        HBox actions = new HBox(10);
        actions.setAlignment(Pos.CENTER_LEFT);
        actions.getStyleClass().add("meridian-quick-actions");
        actions.getChildren().addAll(
                label,
                actionButton("My Accounts", Icon.WALLET, onAccounts),
                actionButton("Fund Transfer", Icon.TRANSFER, onTransfer),
                actionButton("Transactions", Icon.TRANSACTIONS, onTransactions),
                actionButton("My Profile", Icon.PROFILE, onProfile));
        return actions;
    }

    private HBox summaryCards() {
        HBox cards = new HBox(16);
        cards.setAlignment(Pos.CENTER_LEFT);
        cards.getChildren().addAll(
                SummaryCard.create("Available Balance", totalBalanceValue),
                SummaryCard.create("Accounts", accountsValue),
                SummaryCard.create("Active Accounts", activeAccountsValue));
        return cards;
    }

    private VBox accountsSection() {
        VBox section = new VBox(12);
        section.getStyleClass().add("kb-section");

        accountsTable.setPlaceholder(accountsPlaceholder);
        accountsTable.setPrefHeight(210);
        accountsTable.setMinHeight(120);

        section.getChildren().addAll(
                sectionHeading("Your accounts", "My Accounts", onAccounts),
                accountsTable);
        return section;
    }

    private VBox transactionsSection() {
        VBox section = new VBox(12);
        section.getStyleClass().add("kb-section");

        transactionsTable.setPlaceholder(transactionsPlaceholder);
        transactionsTable.setPrefHeight(230);
        transactionsTable.setMinHeight(140);

        transactionsNote.getStyleClass().add("kb-muted");
        transactionsNote.setWrapText(true);
        transactionsNote.setVisible(false);
        transactionsNote.setManaged(false);

        section.getChildren().addAll(
                sectionHeading("Recent transactions", "Transactions", onTransactions),
                transactionsNote,
                transactionsTable);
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

    private HBox sectionHeading(String title, String actionLabel, Runnable action) {
        Label heading = new Label(title);
        heading.getStyleClass().add("kb-section-title");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button actionButton = KButton.outline(actionLabel);
        actionButton.getStyleClass().add("kb-btn-small");
        actionButton.setOnAction(e -> run(action));

        HBox row = new HBox(12);
        row.getStyleClass().add("meridian-section-header");
        row.setAlignment(Pos.CENTER_LEFT);
        row.getChildren().addAll(heading, spacer, actionButton);
        return row;
    }

    private Button actionButton(String text, Icon icon, Runnable action) {
        Button button = KButton.outline(text);
        button.setGraphic(icon.node(16, Color.web("#641821")));
        button.setOnAction(e -> run(action));
        return button;
    }

    private void run(Runnable action) {
        if (action != null) {
            action.run();
        }
    }

    // ------------------------------------------------------------------
    // Loading
    // ------------------------------------------------------------------

    private void load() {
        long request = ++sequence;
        model.loading();

        refreshButton.setDisable(true);
        retryButton.setVisible(false);
        retryButton.setManaged(false);
        spinner.setVisible(true);
        spinner.setManaged(true);

        welcomeName.setText("Welcome");
        totalBalanceValue.setText("-");
        accountsValue.setText("-");
        activeAccountsValue.setText("-");
        accountsTable.getItems().clear();
        transactionsTable.getItems().clear();
        accountNumbers.clear();
        accountsPlaceholder.setText("Loading accounts...");
        transactionsPlaceholder.setText("Loading recent activity...");
        transactionsNote.setVisible(false);
        transactionsNote.setManaged(false);
        setStatus("Loading your dashboard...", false);

        Async.call(this::fetchDashboard,
                snapshot -> showDashboard(request, snapshot),
                error -> showError(request, error));
    }

    /**
     * Runs on a worker thread. Every call uses the authenticated session; the
     * backend remains responsible for ownership and authorization. Section
     * failures are captured so one failing request cannot hide the others.
     */
    private DashboardSnapshot fetchDashboard() {
        ApiClient api = ApplicationState.instance().api();
        String token = token();

        CustomerProfile profile = null;
        ApiException profileError = null;
        try {
            profile = api.getMyProfile(token);
        } catch (ApiException error) {
            profileError = error;
        }

        List<CustomerAccount> accounts = List.of();
        ApiException accountsError = null;
        try {
            accounts = api.getMyAccounts(token);
        } catch (ApiException error) {
            accountsError = error;
        }

        List<AdminTransaction> transactions = new ArrayList<>();
        List<String> failedTransactionAccounts = new ArrayList<>();
        int accountsWithTransactions = 0;
        if (accountsError == null) {
            for (CustomerAccount account : accounts) {
                if (account == null || account.getId() == null) {
                    continue;
                }
                try {
                    TransactionPage page = api.getAccountTransactions(
                            token, account.getId(), 0, RECENT_PER_ACCOUNT);
                    transactions.addAll(page.getTransactions());
                    accountsWithTransactions++;
                } catch (ApiException error) {
                    if (isSessionExpired(error)) {
                        throw error;
                    }
                    failedTransactionAccounts.add(displayAccountNumber(account));
                }
            }
        }

        return new DashboardSnapshot(profile, profileError, accounts, accountsError,
                transactions, failedTransactionAccounts, accountsWithTransactions);
    }

    private void showDashboard(long request, DashboardSnapshot snapshot) {
        if (request != sequence) {
            return;
        }

        if (isSessionExpired(snapshot.accountsError())
                || isSessionExpired(snapshot.profileError())) {
            MainApp.handleSessionExpired();
            return;
        }

        spinner.setVisible(false);
        spinner.setManaged(false);
        refreshButton.setDisable(false);

        boolean accountsFailed = snapshot.accountsError() != null;
        model.loaded(snapshot.profile(), snapshot.accounts(), snapshot.transactions());
        renderProfile(snapshot.profile());

        if (accountsFailed) {
            renderAccountsUnavailable();
        } else {
            renderAccounts();
        }

        renderTransactions(snapshot, accountsFailed);
        renderStatus(snapshot, accountsFailed);
    }

    private void showError(long request, ApiException error) {
        if (request != sequence) {
            return;
        }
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

        welcomeName.setText("Welcome");
        accountsTable.getItems().clear();
        transactionsTable.getItems().clear();
        accountNumbers.clear();
        totalBalanceValue.setText("-");
        accountsValue.setText("-");
        activeAccountsValue.setText("-");
        accountsPlaceholder.setText("Accounts could not be loaded.");
        transactionsPlaceholder.setText("Recent activity could not be loaded.");
        transactionsNote.setVisible(false);
        transactionsNote.setManaged(false);
        setStatus(message, true);
    }

    private void renderProfile(CustomerProfile profile) {
        if (profile == null) {
            // Never substitute a fabricated name. Fall back to the real
            // username only when the profile could not be loaded.
            UserSession user = ApplicationState.instance().user();
            String username = user == null ? "" : user.getUsername();
            welcomeName.setText(username == null || username.isBlank()
                    ? "Welcome to " + Brand.NAME
                    : "Welcome, " + username);
            return;
        }

        String name = CustomerDashboardModel.displayNameOf(profile);
        welcomeName.setText(name == null || name.isBlank()
                ? "Welcome to " + Brand.NAME
                : "Welcome, " + name);
    }

    private void renderAccounts() {
        indexAccounts();
        accountsTable.getItems().setAll(model.accounts());

        if (model.state() == CustomerDashboardModel.State.EMPTY) {
            totalBalanceValue.setText("-");
            accountsValue.setText("0");
            activeAccountsValue.setText("0");
            accountsPlaceholder.setText("No accounts are linked to your profile.");
        } else {
            totalBalanceValue.setText(model.totalBalance().map(Formatters::money).orElse("-"));
            accountsValue.setText(String.valueOf(model.accounts().size()));
            activeAccountsValue.setText(String.valueOf(model.activeAccounts()));
            accountsPlaceholder.setText("No accounts to show.");
        }
    }

    private void renderAccountsUnavailable() {
        accountNumbers.clear();
        accountsTable.getItems().clear();
        totalBalanceValue.setText("-");
        accountsValue.setText("-");
        activeAccountsValue.setText("-");
        accountsPlaceholder.setText("Accounts could not be loaded.");
    }

    private void renderTransactions(DashboardSnapshot snapshot, boolean accountsFailed) {
        transactionsTable.getItems().clear();
        transactionsNote.setVisible(false);
        transactionsNote.setManaged(false);

        if (accountsFailed) {
            transactionsPlaceholder.setText("Recent activity requires your account list.");
            return;
        }

        if (model.accounts().isEmpty()) {
            transactionsPlaceholder.setText("No accounts are linked to your profile.");
            return;
        }

        boolean anyFailure = !snapshot.failedTransactionAccounts().isEmpty();
        boolean anySuccess = snapshot.accountsWithTransactions() > 0;
        List<AdminTransaction> recent = model.recentTransactions();

        if (!recent.isEmpty()) {
            transactionsTable.getItems().setAll(recent);
            transactionsPlaceholder.setText("No recent transactions to show.");
        } else if (anyFailure && !anySuccess) {
            transactionsPlaceholder.setText("Recent activity could not be loaded.");
        } else {
            transactionsPlaceholder.setText("No recent transactions to show.");
        }

        if (anyFailure) {
            String failed = String.join(", ", snapshot.failedTransactionAccounts());
            String message = recent.isEmpty()
                    ? "Recent activity is unavailable for: " + failed + "."
                    : "Recent activity could not be loaded for: " + failed
                            + ". Showing the latest activity that is available.";
            transactionsNote.setText(message);
            transactionsNote.setVisible(true);
            transactionsNote.setManaged(true);
        }
    }

    private void renderStatus(DashboardSnapshot snapshot, boolean accountsFailed) {
        List<String> problems = new ArrayList<>();
        if (snapshot.profileError() != null) {
            problems.add("your profile name could not be loaded");
        }
        if (accountsFailed) {
            problems.add("your accounts could not be loaded");
        }
        if (!accountsFailed && !snapshot.failedTransactionAccounts().isEmpty()) {
            problems.add("some recent activity could not be loaded");
        }

        if (problems.isEmpty()) {
            retryButton.setVisible(false);
            retryButton.setManaged(false);
            if (model.state() == CustomerDashboardModel.State.EMPTY) {
                setStatus("No accounts are linked to your profile yet.", false);
            } else {
                setStatus("Dashboard is up to date.", false);
            }
            return;
        }

        retryButton.setVisible(true);
        retryButton.setManaged(true);
        setStatus("Part of your dashboard could not be refreshed: "
                + String.join("; ", problems) + ". Please retry.", true);
    }

    private static boolean isSessionExpired(ApiException error) {
        return error != null && UiErrors.isSessionExpired(error);
    }

    private void setStatus(String message, boolean error) {
        statusLabel.getStyleClass().removeAll("kb-status-muted", "kb-status-error");
        statusLabel.getStyleClass().add(error ? "kb-status-error" : "kb-status-muted");
        statusLabel.setText(message);
    }

    private void indexAccounts() {
        accountNumbers.clear();
        for (CustomerAccount account : model.accounts()) {
            if (account.getId() != null) {
                accountNumbers.put(account.getId(), account.getAccountNumber());
            }
        }
    }

    private static String displayAccountNumber(CustomerAccount account) {
        return account == null ? "an account"
                : Formatters.nullable(account.getAccountNumber());
    }

    // ------------------------------------------------------------------
    // Tables
    // ------------------------------------------------------------------

    private void buildAccountTable() {
        TableColumn<CustomerAccount, String> numberCol =
                column("Account Number", account -> Formatters.nullable(account.getAccountNumber()));
        numberCol.setPrefWidth(180);

        TableColumn<CustomerAccount, String> typeCol = column("Account Type",
                account -> CustomerAccountTypes.display(account.getAccountType()));
        typeCol.setPrefWidth(130);

        TableColumn<CustomerAccount, String> balanceCol = new TableColumn<>("Balance");
        balanceCol.setPrefWidth(150);
        balanceCol.setCellValueFactory(c ->
                new ReadOnlyStringWrapper(displayMoney(c.getValue().getBalance())));
        balanceCol.setCellFactory(col -> new AccountBalanceCell());

        TableColumn<CustomerAccount, String> statusCol = new TableColumn<>("Status");
        statusCol.setPrefWidth(120);
        statusCol.setCellValueFactory(c ->
                new ReadOnlyStringWrapper(Formatters.nullable(c.getValue().getStatus())));
        statusCol.setCellFactory(col -> new AccountStatusCell());

        accountsTable.getColumns().addAll(numberCol, typeCol, balanceCol, statusCol);
        accountsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
    }

    private void buildTransactionTable() {
        TableColumn<AdminTransaction, String> dateCol =
                column("Date/Time", transaction -> Formatters.date(transaction.getCreatedAt()));
        dateCol.setPrefWidth(140);

        TableColumn<AdminTransaction, String> accountCol =
                column("Account", transaction -> accountNumber(transaction.getAccountId()));
        accountCol.setPrefWidth(160);

        TableColumn<AdminTransaction, String> typeCol = column("Type",
                transaction -> TransactionDisplay.typeLabel(transaction.getTransactionType()));
        typeCol.setPrefWidth(120);

        TableColumn<AdminTransaction, String> amountCol = new TableColumn<>("Amount");
        amountCol.setPrefWidth(140);
        amountCol.setCellValueFactory(c ->
                new ReadOnlyStringWrapper(TransactionDisplay.amountText(c.getValue())));
        amountCol.setCellFactory(col -> new TransactionAmountCell());

        TableColumn<AdminTransaction, String> descriptionCol = column("Description",
                transaction -> TransactionDisplay.descriptionText(transaction));
        descriptionCol.setPrefWidth(220);

        transactionsTable.getColumns().addAll(
                dateCol, accountCol, typeCol, amountCol, descriptionCol);
        transactionsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
    }

    private String accountNumber(Long accountId) {
        if (accountId == null) {
            return "-";
        }
        String number = accountNumbers.get(accountId);
        return number == null || number.isBlank() ? "-" : number;
    }

    private static String displayMoney(BigDecimal value) {
        return value == null ? "-" : Formatters.money(value);
    }

    private String token() {
        return ApplicationState.instance().token();
    }

    private static <T> TableColumn<T, String> column(String title, Function<T, String> extract) {
        TableColumn<T, String> column = new TableColumn<>(title);
        column.setCellValueFactory(data -> new ReadOnlyStringWrapper(extract.apply(data.getValue())));
        return column;
    }

    /**
     * Immutable per-load snapshot. Errors are data so each section can render
     * its own unavailable state without hiding successful sections.
     */
    private record DashboardSnapshot(CustomerProfile profile,
                                     ApiException profileError,
                                     List<CustomerAccount> accounts,
                                     ApiException accountsError,
                                     List<AdminTransaction> transactions,
                                     List<String> failedTransactionAccounts,
                                     int accountsWithTransactions) {
    }

    private static final class AccountBalanceCell extends TableCell<CustomerAccount, String> {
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

    private static final class AccountStatusCell extends TableCell<CustomerAccount, String> {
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
            setGraphic(StatusBadge.of(account.getStatus(), "-"));
            setAlignment(Pos.CENTER_LEFT);
        }
    }

    private static final class TransactionAmountCell extends TableCell<AdminTransaction, String> {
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
                if (TransactionDisplay.isCredit(transaction.getTransactionType())) {
                    label.getStyleClass().add("kb-money-credit");
                } else if (TransactionDisplay.isDebit(transaction.getTransactionType())) {
                    label.getStyleClass().add("kb-money-debit");
                }
            }
            setGraphic(label);
            setText(null);
            setAlignment(Pos.CENTER_RIGHT);
        }
    }
}
