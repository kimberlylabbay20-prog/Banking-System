package com.kbank.ui.screen;

import com.kbank.ui.ApplicationState;
import com.kbank.ui.MainApp;
import com.kbank.ui.components.Dialogs;
import com.kbank.ui.components.Sidebar;
import com.kbank.ui.model.CustomerAccount;
import com.kbank.ui.model.UserSession;
import javafx.scene.Node;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;

import java.util.List;

/**
 * Customer shell: the same dark sidebar and light content area used by the
 * admin layout, with customer navigation. Logout clears the in-memory session
 * and returns to the login screen.
 * <p>
 * Every customer navigation item is implemented against the customer's own
 * endpoints: dashboard, accounts, transfer, transactions and profile. The
 * backend remains authoritative for ownership, balances and permissions.
 */
public final class CustomerLayout extends BorderPane {

    private final StackPane content = new StackPane();

    public CustomerLayout() {
        getStyleClass().add("kb-admin-layout");

        content.getStyleClass().add("kb-content");

        ApplicationState state = ApplicationState.instance();
        UserSession user = state.user();
        String username = user == null ? "" : user.getUsername();

        Sidebar sidebar = new Sidebar(
                "ONLINE BANKING",
                "CUSTOMER",
                "Customer",
                username,
                List.of(
                        new Sidebar.NavItem("Dashboard", this::showDashboard),
                        new Sidebar.NavItem("My Accounts", this::showAccounts),
                        new Sidebar.NavItem("Transfer", this::showTransfer),
                        new Sidebar.NavItem("Transactions", this::showTransactions),
                        new Sidebar.NavItem("Profile", this::showProfile)),
                this::logout);

        setLeft(sidebar);
        setCenter(content);
        showDashboard();
    }

    private void showDashboard() {
        setContent(new CustomerDashboardScreen(
                this::showAccounts,
                this::showTransfer,
                this::showTransactions,
                this::showProfile));
    }

    private void showAccounts() {
        setContent(new CustomerAccountsScreen(this::showAccountDetails));
    }

    private void showAccountDetails(CustomerAccount account) {
        if (account == null || account.getId() == null) {
            showAccounts();
            return;
        }
        setContent(new CustomerAccountDetailsScreen(account, this::showAccounts));
    }

    private void showTransfer() {
        setContent(new CustomerTransferScreen());
    }

    private void showTransactions() {
        setContent(new CustomerTransactionsScreen(this::showTransactionDetails));
    }

    private void showTransactionDetails(CustomerTransactionsScreen.TransactionSelection selection) {
        setContent(new CustomerTransactionDetailsScreen(
                selection.transactionId(), selection.accountNumbers(), this::showTransactions));
    }

    private void showProfile() {
        setContent(new CustomerProfileScreen());
    }

    private void logout() {
        if (!Dialogs.confirm("Log Out", "Sign out of MERIDIAN online banking?")) {
            return;
        }
        ApplicationState.instance().clear();
        MainApp.showLogin();
    }

    private void setContent(Node node) {
        content.getChildren().setAll(node);
    }
}
