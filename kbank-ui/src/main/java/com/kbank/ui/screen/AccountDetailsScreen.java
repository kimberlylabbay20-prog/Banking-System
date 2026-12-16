package com.kbank.ui.screen;

import com.kbank.ui.ApplicationState;
import com.kbank.ui.api.ApiException;
import com.kbank.ui.components.Dialogs;
import com.kbank.ui.components.KButton;
import com.kbank.ui.components.PageHeader;
import com.kbank.ui.components.StatusBadge;
import com.kbank.ui.model.AdminAccount;
import com.kbank.ui.util.Async;
import com.kbank.ui.util.Formatters;
import com.kbank.ui.util.UiErrors;
import com.kbank.ui.MainApp;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.function.Supplier;

/**
 * Read-only account details loaded from GET /api/admin/accounts/{accountId}.
 * The balance is shown prominently. Status management uses the existing
 * freeze / unfreeze / close endpoints with per-status rules and explicit
 * confirmation dialogs. No balance or ownership editing is exposed.
 */
public final class AccountDetailsScreen extends VBox {

    private final long accountId;
    private final Runnable onBack;

    private final Label statusLabel = new Label();
    private final ProgressIndicator spinner = new ProgressIndicator();

    private final VBox balanceSection = new VBox();
    private final VBox detailsSection = new VBox();
    private final VBox actionsSection = new VBox();

    public AccountDetailsScreen(AdminAccount summary, Runnable onBack) {
        this.accountId = summary.getId();
        this.onBack = onBack;
        getStyleClass().add("kb-page");

        HBox header = new HBox(16);
        header.setAlignment(Pos.CENTER_LEFT);
        Button back = KButton.outline("‹  Back to Accounts");
        back.setOnAction(e -> onBack.run());

        VBox pageHeader = PageHeader.create("Account Details", summary.ownerName());
        HBox.setHgrow(pageHeader, Priority.ALWAYS);
        header.getChildren().addAll(back, pageHeader);

        spinner.setPrefSize(16, 16);
        spinner.getStyleClass().add("kb-busy");

        HBox loading = new HBox(10);
        loading.setAlignment(Pos.CENTER_LEFT);
        statusLabel.getStyleClass().add("kb-page-status");
        statusLabel.getStyleClass().add("kb-status-muted");
        loading.getChildren().addAll(spinner, statusLabel);

        VBox content = new VBox(20);
        content.getChildren().addAll(balanceSection, detailsSection, actionsSection, loading);

        getChildren().addAll(header, content);
        load();
    }

    private void load() {
        spinner.setVisible(true);
        spinner.setManaged(true);
        statusLabel.setText("Loading account details…");
        statusLabel.getStyleClass().remove("kb-status-error");
        statusLabel.getStyleClass().add("kb-status-muted");
        balanceSection.getChildren().clear();
        detailsSection.getChildren().clear();
        actionsSection.getChildren().clear();

        Async.call(
                () -> ApplicationState.instance().api().adminAccount(token(), accountId),
                this::showAccount,
                this::showError);
    }

    private void showAccount(AdminAccount account) {
        spinner.setVisible(false);
        spinner.setManaged(false);
        statusLabel.setText("Account details are up to date.");
        render(account);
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
        statusLabel.setText(error.statusCode() == 404
                ? "The requested account was not found."
                : UiErrors.message(error));
    }

    private void render(AdminAccount account) {
        renderBalance(account);
        renderDetails(account);
        renderActions(account);
    }

    private void renderBalance(AdminAccount account) {
        VBox card = new VBox(6);
        card.getStyleClass().add("kb-balance-card");

        Label caption = new Label("Current Balance");
        caption.getStyleClass().add("kb-balance-caption");

        Label amount = new Label("PHP " + Formatters.money(account.getBalance()));
        amount.getStyleClass().add("kb-balance-amount");

        Label sub = new Label("Refreshed from the MERIDIAN ledger.");
        sub.getStyleClass().add("kb-balance-sub");

        card.getChildren().addAll(caption, amount, sub);
        balanceSection.getChildren().setAll(card);
    }

    private void renderDetails(AdminAccount account) {
        VBox section = section("Account Information");

        GridPane grid = new GridPane();
        grid.setHgap(64);
        grid.setVgap(12);
        grid.add(detail("Owner", account.ownerName()), 0, 0);
        grid.add(detail("Account Number", account.getAccountNumber()), 0, 1);
        grid.add(detail("Account Type", account.getAccountType()), 1, 0);
        grid.add(detail("Status", StatusBadge.of(account.getStatus(), account.getStatus())), 1, 1);
        grid.add(detail("Created Date", "Not available"), 2, 0);

        section.getChildren().add(grid);
        detailsSection.getChildren().setAll(section);
    }

    private void renderActions(AdminAccount account) {
        if (account.isClosed()) {
            VBox section = section("Status Actions");
            Label note = new Label("This account is closed. No status actions are available.");
            note.getStyleClass().add("kb-muted");
            note.setWrapText(true);
            section.getChildren().add(note);
            actionsSection.getChildren().setAll(section);
            return;
        }

        VBox section = section("Status Actions");

        Label hint = new Label("Manage the account status. The account balance and transaction history are never modified here.");
        hint.getStyleClass().add("kb-muted");
        hint.setWrapText(true);
        section.getChildren().add(hint);

        HBox buttons = new HBox(10);

        if (account.isActive()) {
            Button freeze = KButton.outline("Freeze");
            freeze.getStyleClass().add("kb-btn-small");
            freeze.setTooltip(new Tooltip("Freeze " + account.getAccountNumber()));
            freeze.setOnAction(e -> confirmAndRun(account, "freeze",
                    () -> ApplicationState.instance().api().adminFreeze(token(), accountId)));

            Button close = KButton.danger("Close");
            close.getStyleClass().add("kb-btn-small");
            close.setTooltip(new Tooltip("Close " + account.getAccountNumber()));
            close.setOnAction(e -> confirmAndRun(account, "close",
                    () -> ApplicationState.instance().api().adminClose(token(), accountId)));

            buttons.getChildren().addAll(freeze, close);
        } else if (account.isFrozen()) {
            Button unfreeze = KButton.gold("Unfreeze");
            unfreeze.getStyleClass().add("kb-btn-small");
            unfreeze.setTooltip(new Tooltip("Unfreeze " + account.getAccountNumber()));
            unfreeze.setOnAction(e -> confirmAndRun(account, "unfreeze",
                    () -> ApplicationState.instance().api().adminUnfreeze(token(), accountId)));

            Button close = KButton.danger("Close");
            close.getStyleClass().add("kb-btn-small");
            close.setTooltip(new Tooltip("Close " + account.getAccountNumber()));
            close.setOnAction(e -> confirmAndRun(account, "close",
                    () -> ApplicationState.instance().api().adminClose(token(), accountId)));

            buttons.getChildren().addAll(unfreeze, close);
        }

        section.getChildren().add(buttons);
        actionsSection.getChildren().setAll(section);
    }

    private void confirmAndRun(AdminAccount account, String action, Supplier<AdminAccount> call) {
        String header = action(account, action);
        String question = confirmQuestion(action);
        if (!Dialogs.confirm(header, question)) {
            return;
        }
        runAction(account, action, call);
    }

    private static String action(AdminAccount account, String action) {
        return Character.toUpperCase(action.charAt(0)) + action.substring(1)
                + " Account " + account.getAccountNumber();
    }

    private static String confirmQuestion(String action) {
        return switch (action) {
            case "freeze" -> "Are you sure you want to freeze this account?";
            case "unfreeze" -> "Are you sure you want to unfreeze this account?";
            case "close" -> "Are you sure you want to close this account? "
                    + "The account remains in the system and its transaction history is preserved.";
            default -> "Proceed with this action?";
        };
    }

    private void runAction(AdminAccount account, String action, Supplier<AdminAccount> call) {
        statusLabel.setText("Applying " + action + " to account " + account.getAccountNumber() + "…");
        statusLabel.getStyleClass().remove("kb-status-error");
        statusLabel.getStyleClass().add("kb-status-muted");
        spinner.setVisible(true);
        spinner.setManaged(true);

        Async.call(call,
                updated -> {
                    spinner.setVisible(false);
                    spinner.setManaged(false);
                    Dialogs.info(account.getAccountNumber() + " " + action.toUpperCase(),
                            "The account is now " + display(updated.getStatus()) + ".");
                    load();
                },
                error -> {
                    spinner.setVisible(false);
                    spinner.setManaged(false);
                    if (UiErrors.isSessionExpired(error)) {
                        MainApp.handleSessionExpired();
                        return;
                    }
                    String message = UiErrors.message(error);
                    statusLabel.getStyleClass().remove("kb-status-muted");
                    statusLabel.getStyleClass().add("kb-status-error");
                    statusLabel.setText(message);
                    Dialogs.error("Action Failed", message);
                });
    }

    private static String display(String status) {
        return status == null ? "updated" : status.toLowerCase().replace('_', ' ');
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

    private HBox detail(String label, javafx.scene.Node value) {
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
        return detail(label, (javafx.scene.Node) current);
    }
}