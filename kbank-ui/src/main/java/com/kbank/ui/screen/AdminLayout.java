package com.kbank.ui.screen;

import com.kbank.ui.ApplicationState;
import com.kbank.ui.MainApp;
import com.kbank.ui.components.Dialogs;
import com.kbank.ui.components.Sidebar;
import com.kbank.ui.model.AdminAccount;
import com.kbank.ui.model.AdminCustomer;
import javafx.scene.Node;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;

import java.util.List;

/**
 * Admin shell: dark sidebar on the left, light content area on the right.
 * Sidebar navigation swaps the content view; Logout clears the in-memory
 * session and returns to the login screen.
 */
public final class AdminLayout extends BorderPane {

    private final StackPane content = new StackPane();

    public AdminLayout() {
        getStyleClass().add("kb-admin-layout");

        content.getStyleClass().add("kb-content");

        ApplicationState state = ApplicationState.instance();
        String username = state.user() == null ? "" : state.user().getUsername();

        Sidebar sidebar = new Sidebar(
                "ADMIN PORTAL",
                "ADMINISTRATOR",
                "Administrator",
                username,
                List.of(
                        new Sidebar.NavItem("Dashboard", this::showDashboard),
                        new Sidebar.NavItem("Customers", this::showCustomers),
                        new Sidebar.NavItem("Accounts", this::showAccounts),
                        new Sidebar.NavItem("Transactions", this::showTransactions)),
                this::logout);

        setLeft(sidebar);
        setCenter(content);
        showDashboard();
    }

    private void showDashboard() {
        setContent(new DashboardScreen());
    }

    private void showCustomers() {
        setContent(new CustomersScreen(this::showCustomerDetails));
    }

    private void showCustomerDetails(AdminCustomer customer) {
        setContent(new CustomerDetailsScreen(customer, this::showCustomers));
    }

    private void showAccounts() {
        setContent(new AccountsScreen(this::showAccountDetails));
    }

    private void showAccountDetails(AdminAccount account) {
        setContent(new AccountDetailsScreen(account, this::showAccounts));
    }

    private void showTransactions() {
        setContent(new TransactionsScreen(this::showTransactionDetails));
    }

    private void showTransactionDetails(TransactionsScreen.TransactionSelection selection) {
        setContent(new TransactionDetailsScreen(
                selection.transaction(), selection.accounts(), this::showTransactions));
    }

    private void logout() {
        if (!Dialogs.confirm("Log Out", "Sign out of the MERIDIAN admin portal?")) {
            return;
        }
        ApplicationState.instance().clear();
        MainApp.showLogin();
    }

    private void setContent(Node node) {
        content.getChildren().setAll(node);
    }
}