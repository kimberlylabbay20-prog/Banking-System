package com.kbank.ui.screen;

import com.kbank.ui.ApplicationState;
import com.kbank.ui.api.ApiException;
import com.kbank.ui.components.KButton;
import com.kbank.ui.components.PageHeader;
import com.kbank.ui.components.StatusBadge;
import com.kbank.ui.model.AdminAccount;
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

import java.util.List;
import java.util.function.Consumer;

/**
 * Admin account list backed by GET /api/admin/accounts. A View action opens
 * the read-only {@link AccountDetailsScreen} where status management lives.
 */
public final class AccountsScreen extends VBox {

    private final TableView<AdminAccount> table = new TableView<>();
    private final Label statusLabel = new Label();
    private final ProgressIndicator spinner = new ProgressIndicator();
    private final Consumer<AdminAccount> onView;

    public AccountsScreen(Consumer<AdminAccount> onView) {
        this.onView = onView;
        getStyleClass().add("kb-page");

        HBox header = new HBox(16);
        header.setAlignment(Pos.CENTER_LEFT);
        Button refresh = KButton.outline("Refresh");
        refresh.setOnAction(e -> load());
        VBox pageHeader = PageHeader.create("Accounts", "Review account balances and status across MERIDIAN.");
        HBox.setHgrow(pageHeader, Priority.ALWAYS);
        header.getChildren().addAll(pageHeader, refresh);

        buildTable();
        table.setPlaceholder(new Label("No accounts found."));

        spinner.setPrefSize(16, 16);
        spinner.getStyleClass().add("kb-busy");

        HBox loading = new HBox(10);
        loading.setAlignment(Pos.CENTER_LEFT);
        statusLabel.getStyleClass().add("kb-page-status");
        statusLabel.getStyleClass().add("kb-status-muted");
        loading.getChildren().addAll(spinner, statusLabel);

        getChildren().addAll(header, table, loading);
        load();
    }

    private void buildTable() {
        TableColumn<AdminAccount, String> numberCol = column("Account Number", AdminAccount::getAccountNumber);
        numberCol.setPrefWidth(170);

        TableColumn<AdminAccount, String> ownerCol = column("Owner", AdminAccount::ownerName);
        ownerCol.setPrefWidth(180);

        TableColumn<AdminAccount, String> typeCol = column("Account Type", AdminAccount::getAccountType);
        typeCol.setPrefWidth(120);

        TableColumn<AdminAccount, String> balanceCol = new TableColumn<>("Balance");
        balanceCol.setPrefWidth(140);
        balanceCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(Formatters.money(c.getValue().getBalance())));
        balanceCol.setCellFactory(col -> new MoneyCell());

        TableColumn<AdminAccount, String> statusCol = new TableColumn<>("Status");
        statusCol.setPrefWidth(120);
        statusCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getStatus()));
        statusCol.setCellFactory(col -> new StatusCell());

        Button view = KButton.primary("View");
        view.getStyleClass().add("kb-btn-small");
        TableColumn<AdminAccount, AdminAccount> viewCol = new TableColumn<>("View");
        viewCol.setPrefWidth(90);
        viewCol.setSortable(false);
        viewCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        viewCol.setCellFactory(col -> new ViewCell());

        table.getColumns().addAll(numberCol, ownerCol, typeCol, balanceCol, statusCol, viewCol);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
    }

    private void load() {
        spinner.setVisible(true);
        spinner.setManaged(true);
        statusLabel.setText("Loading accounts…");
        statusLabel.getStyleClass().remove("kb-status-error");
        statusLabel.getStyleClass().add("kb-status-muted");

        Async.call(
                () -> ApplicationState.instance().api().adminAccounts(ApplicationState.instance().token()),
                this::showAccounts,
                this::showError);
    }

    private void showAccounts(List<AdminAccount> accounts) {
        spinner.setVisible(false);
        spinner.setManaged(false);
        table.getItems().setAll(accounts);
        statusLabel.setText("Showing " + accounts.size() + " accounts.");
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

    private void open(AdminAccount account) {
        if (account != null && onView != null) {
            onView.accept(account);
        }
    }

    private static TableColumn<AdminAccount, String> column(String title, java.util.function.Function<AdminAccount, String> extract) {
        TableColumn<AdminAccount, String> column = new TableColumn<>(title);
        column.setCellValueFactory(data -> new ReadOnlyStringWrapper(extract.apply(data.getValue())));
        return column;
    }

    private static final class StatusCell extends TableCell<AdminAccount, String> {
        @Override
        protected void updateItem(String status, boolean empty) {
            super.updateItem(status, empty);
            AdminAccount account = getTableView() == null ? null
                    : (getTableRow() == null ? null : getTableRow().getItem());
            if (empty || account == null) {
                setText(null);
                setGraphic(null);
                return;
            }
            setText(null);
            setGraphic(StatusBadge.of(account.getStatus(), status));
            setAlignment(Pos.CENTER_LEFT);
        }
    }

    private static final class MoneyCell extends TableCell<AdminAccount, String> {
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

    private final class ViewCell extends TableCell<AdminAccount, AdminAccount> {
        @Override
        protected void updateItem(AdminAccount account, boolean empty) {
            super.updateItem(account, empty);
            if (empty || account == null) {
                setText(null);
                setGraphic(null);
                return;
            }
            Button view = KButton.primary("View");
            view.getStyleClass().add("kb-btn-small");
            view.setOnAction(e -> open(account));
            setText(null);
            setGraphic(view);
        }
    }
}