package com.kbank.ui.screen;

import com.kbank.ui.ApplicationState;
import com.kbank.ui.api.ApiException;
import com.kbank.ui.components.KButton;
import com.kbank.ui.components.PageHeader;
import com.kbank.ui.components.StatusBadge;
import com.kbank.ui.model.AdminCustomer;
import com.kbank.ui.util.Async;
import com.kbank.ui.util.Formatters;
import com.kbank.ui.util.UiErrors;
import com.kbank.ui.MainApp;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.property.ReadOnlyObjectWrapper;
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
 * Admin customer list backed by GET /api/admin/customers. A View action opens
 * the read-only {@link CustomerDetailsScreen}.
 */
public final class CustomersScreen extends VBox {

    private final TableView<AdminCustomer> table = new TableView<>();
    private final Label statusLabel = new Label();
    private final ProgressIndicator spinner = new ProgressIndicator();
    private final Consumer<AdminCustomer> onView;

    public CustomersScreen(Consumer<AdminCustomer> onView) {
        this.onView = onView;
        getStyleClass().add("kb-page");

        HBox header = new HBox(16);
        Button refresh = KButton.outline("Refresh");
        refresh.setOnAction(e -> load());
        VBox pageHeader = PageHeader.create("Customers", "Manage MERIDIAN customer accounts.");
        HBox.setHgrow(pageHeader, Priority.ALWAYS);
        header.getChildren().addAll(pageHeader, refresh);

        buildTable();
        table.setPlaceholder(new Label("No customers found."));

        spinner.setPrefSize(16, 16);
        spinner.getStyleClass().add("kb-busy");

        HBox loading = new HBox(10);
        statusLabel.getStyleClass().add("kb-page-status");
        statusLabel.getStyleClass().add("kb-status-muted");
        loading.getChildren().addAll(spinner, statusLabel);

        getChildren().addAll(header, table, loading);
        load();
    }

    private void buildTable() {
        TableColumn<AdminCustomer, String> customerCol =
                column("Customer", AdminCustomer::displayName);
        customerCol.setPrefWidth(200);

        TableColumn<AdminCustomer, String> usernameCol =
                column("Username", AdminCustomer::getUsername);
        usernameCol.setPrefWidth(140);

        TableColumn<AdminCustomer, String> emailCol =
                column("Email", AdminCustomer::getEmail);
        emailCol.setPrefWidth(240);

        TableColumn<AdminCustomer, String> phoneCol =
                column("Phone", c -> Formatters.nullable(c.getPhone()));
        phoneCol.setPrefWidth(140);

        TableColumn<AdminCustomer, String> statusCol = new TableColumn<>("Status");
        statusCol.setPrefWidth(110);
        statusCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getStatus()));
        statusCol.setCellFactory(col -> new StatusCell());

        Button view = KButton.outline("View");
        view.getStyleClass().add("kb-btn-small");
        TableColumn<AdminCustomer, AdminCustomer> viewCol = new TableColumn<>("View");
        viewCol.setPrefWidth(90);
        viewCol.setSortable(false);
        viewCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        viewCol.setCellFactory(col -> new ViewCell());

        table.getColumns().addAll(customerCol, usernameCol, emailCol, phoneCol, statusCol, viewCol);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
    }

    private void load() {
        spinner.setVisible(true);
        spinner.setManaged(true);
        statusLabel.setText("Loading customers…");
        statusLabel.getStyleClass().remove("kb-status-error");
        statusLabel.getStyleClass().add("kb-status-muted");

        Async.call(
                () -> ApplicationState.instance().api().adminCustomers(ApplicationState.instance().token()),
                this::showCustomers,
                this::showError);
    }

    private void showCustomers(List<AdminCustomer> customers) {
        spinner.setVisible(false);
        spinner.setManaged(false);
        table.getItems().setAll(customers);
        statusLabel.setText("Showing " + customers.size() + " customers.");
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

    private void open(AdminCustomer customer) {
        if (customer != null && onView != null) {
            onView.accept(customer);
        }
    }

    private static TableColumn<AdminCustomer, String> column(String title, java.util.function.Function<AdminCustomer, String> extract) {
        TableColumn<AdminCustomer, String> column = new TableColumn<>(title);
        column.setCellValueFactory(data -> new ReadOnlyStringWrapper(extract.apply(data.getValue())));
        return column;
    }

    private static final class StatusCell extends TableCell<AdminCustomer, String> {
        @Override
        protected void updateItem(String status, boolean empty) {
            super.updateItem(status, empty);
            if (empty || getTableRow() == null || getTableRow().getItem() == null) {
                setText(null);
                setGraphic(null);
                return;
            }
            AdminCustomer customer = (AdminCustomer) getTableRow().getItem();
            setText(null);
            setGraphic(StatusBadge.of(customer.getStatus(), status));
        }
    }

    private final class ViewCell extends TableCell<AdminCustomer, AdminCustomer> {
        @Override
        protected void updateItem(AdminCustomer customer, boolean empty) {
            super.updateItem(customer, empty);
            if (empty || customer == null) {
                setText(null);
                setGraphic(null);
                return;
            }
            Button view = KButton.primary("View");
            view.getStyleClass().add("kb-btn-small");
            view.setOnAction(e -> open(customer));
            setText(null);
            setGraphic(view);
        }
    }
}