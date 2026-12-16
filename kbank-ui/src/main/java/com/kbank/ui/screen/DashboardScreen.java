package com.kbank.ui.screen;

import com.kbank.ui.ApplicationState;
import com.kbank.ui.api.ApiException;
import com.kbank.ui.components.KButton;
import com.kbank.ui.components.PageHeader;
import com.kbank.ui.components.SummaryCard;
import com.kbank.ui.model.AdminAccount;
import com.kbank.ui.util.Async;
import com.kbank.ui.util.UiErrors;
import com.kbank.ui.MainApp;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * Admin dashboard: summary cards built from the existing admin endpoints.
 * Totals are computed in the UI from the real customer and account data the
 * backend already returns; no backend changes are made for the dashboard.
 */
public final class DashboardScreen extends VBox {

    private final Label totalCustomers = new Label("—");
    private final Label totalAccounts = new Label("—");
    private final Label activeAccounts = new Label("—");
    private final Label frozenAccounts = new Label("—");
    private final Label closedAccounts = new Label("—");
    private final Label statusLabel = new Label();
    private final ProgressIndicator spinner = new ProgressIndicator();

    public DashboardScreen() {
        getStyleClass().add("kb-page");

        HBox header = new HBox(16);
        header.setAlignment(Pos.CENTER_LEFT);
        Button refresh = KButton.outline("Refresh");
        refresh.setOnAction(e -> load());

        VBox pageHeader = PageHeader.create("MERIDIAN ADMIN", "Welcome back, Administrator.");
        HBox.setHgrow(pageHeader, Priority.ALWAYS);
        header.getChildren().addAll(pageHeader, refresh);

        HBox cards = new HBox(16);
        cards.setAlignment(Pos.CENTER_LEFT);
        cards.getChildren().addAll(
                SummaryCard.create("Total Customers", totalCustomers),
                SummaryCard.create("Total Accounts", totalAccounts),
                SummaryCard.create("Active Accounts", activeAccounts),
                SummaryCard.create("Frozen Accounts", frozenAccounts),
                SummaryCard.create("Closed Accounts", closedAccounts));

        spinner.setPrefSize(16, 16);
        spinner.getStyleClass().add("kb-busy");

        HBox loading = new HBox(10);
        loading.setAlignment(Pos.CENTER_LEFT);
        statusLabel.getStyleClass().add("kb-page-status");
        statusLabel.getStyleClass().add("kb-status-muted");
        loading.getChildren().addAll(spinner, statusLabel);

        getChildren().addAll(header, cards, loading);
        load();
    }

    private void load() {
        spinner.setVisible(true);
        spinner.setManaged(true);
        statusLabel.setText("Loading dashboard…");
        statusLabel.getStyleClass().remove("kb-status-error");
        statusLabel.getStyleClass().add("kb-status-muted");

        Async.call(
                () -> {
                    String token = ApplicationState.instance().token();
                    List<AdminAccount> accounts = ApplicationState.instance().api().adminAccounts(token);
                    long active = accounts.stream().filter(AdminAccount::isActive).count();
                    long frozen = accounts.stream().filter(AdminAccount::isFrozen).count();
                    long closed = accounts.stream().filter(AdminAccount::isClosed).count();
                    return new SummaryData(
                            ApplicationState.instance().api().adminCustomers(token).size(),
                            accounts.size(),
                            active,
                            frozen,
                            closed);
                },
                this::showData,
                this::showError);
    }

    private void showData(SummaryData data) {
        spinner.setVisible(false);
        spinner.setManaged(false);
        totalCustomers.setText(String.valueOf(data.customers()));
        totalAccounts.setText(String.valueOf(data.accounts()));
        activeAccounts.setText(String.valueOf(data.active()));
        frozenAccounts.setText(String.valueOf(data.frozen()));
        closedAccounts.setText(String.valueOf(data.closed()));
        statusLabel.setText("Dashboard is up to date.");
    }

    private void showError(ApiException error) {

        if (UiErrors.isSessionExpired(error)) {
            MainApp.handleSessionExpired();
            return;
        }
        spinner.setVisible(false);
        spinner.setManaged(false);
        statusLabel.getStyleClass().remove("kb-status-muted");
        statusLabel.getStyleClass().add("kb-status-error");
        statusLabel.setText(UiErrors.message(error));
    }

    private record SummaryData(int customers, int accounts, long active, long frozen, long closed) {
    }
}