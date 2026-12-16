package com.kbank.ui.screen;

import com.kbank.ui.ApplicationState;
import com.kbank.ui.api.ApiException;
import com.kbank.ui.components.KButton;
import com.kbank.ui.components.PageHeader;
import com.kbank.ui.components.StatusBadge;
import com.kbank.ui.model.AdminAccount;
import com.kbank.ui.model.AdminCustomer;
import com.kbank.ui.util.Async;
import com.kbank.ui.util.Formatters;
import com.kbank.ui.util.UiErrors;
import com.kbank.ui.MainApp;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.util.List;
import java.util.function.Function;

/**
 * Read-only customer details. Identity comes from the record already loaded on
 * the Customers screen; the accounts section loads from the existing
 * GET /api/admin/accounts endpoint and filters by {@code customerId} in the UI.
 * No extra backend endpoint is required.
 */
public final class CustomerDetailsScreen extends VBox {

    private final AdminCustomer customer;
    private final Runnable onBack;

    private final TableView<AdminAccount> accountsTable = new TableView<>();
    private final Label statusLabel = new Label();
    private final ProgressIndicator spinner = new ProgressIndicator();

    public CustomerDetailsScreen(AdminCustomer customer, Runnable onBack) {
        this.customer = customer;
        this.onBack = onBack;
        getStyleClass().add("kb-page");

        HBox header = new HBox(16);
        header.setAlignment(Pos.CENTER_LEFT);

        Button back = KButton.outline("‹  Back to Customers");
        back.setOnAction(e -> onBack.run());

        VBox pageHeader = PageHeader.create("Customer Details", customer.displayName());
        HBox.setHgrow(pageHeader, Priority.ALWAYS);
        header.getChildren().addAll(back, pageHeader);

        GridPane identity = new GridPane();
        identity.setHgap(48);
        identity.setVgap(12);
        identity.add(detail("Customer ID", String.valueOf(customer.getId())), 0, 0);
        identity.add(detail("First Name", Formatters.nullable(customer.getFirstName())), 0, 1);
        identity.add(detail("Middle Name", Formatters.nullable(customer.getMiddleName())), 0, 2);
        identity.add(detail("Last Name", Formatters.nullable(customer.getLastName())), 1, 0);
        identity.add(detail("Username", Formatters.nullable(customer.getUsername())), 1, 1);
        identity.add(detail("Status", StatusBadge.of(customer.getStatus(), customer.getStatus())), 1, 2);

        VBox identitySection = Section.create("Identity");
        identitySection.getChildren().add(identity);

        GridPane contact = new GridPane();
        contact.setHgap(48);
        contact.setVgap(12);
        contact.add(detail("Email", Formatters.nullable(customer.getEmail())), 0, 0);
        contact.add(detail("Phone", Formatters.nullable(customer.getPhone())), 0, 1);
        contact.add(detail("Address", Formatters.nullable(customer.getAddress())), 1, 0);

        VBox contactSection = Section.create("Contact");
        contactSection.getChildren().add(contact);

        VBox accountsSection = Section.create("Accounts");
        accountsSection.getChildren().add(buildAccountsTable());

        spinner.setPrefSize(16, 16);
        spinner.getStyleClass().add("kb-busy");
        statusLabel.getStyleClass().add("kb-page-status");
        statusLabel.getStyleClass().add("kb-status-muted");
        HBox loading = new HBox(10);
        loading.setAlignment(Pos.CENTER_LEFT);
        loading.getChildren().addAll(spinner, statusLabel);

        VBox content = new VBox(16);
        content.setPadding(new Insets(4, 4, 32, 4));
        content.getChildren().addAll(identitySection, contactSection, accountsSection, loading);

        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color: transparent;");

        getChildren().addAll(header, scroll);
        loadAccounts();
    }

    private HBox detail(String label, String value) {
        Label current = new Label(value == null || value.isBlank() ? "—" : value);
        current.getStyleClass().add("kb-detail-value");
        return detail(label, (Node) current);
    }

    private HBox detail(String label, Node value) {
        Label key = new Label(label);
        key.getStyleClass().add("kb-detail-label");
        HBox box = new HBox(12);
        box.setAlignment(Pos.CENTER_LEFT);
        box.getChildren().addAll(key, value);
        return box;
    }

    private TableView<AdminAccount> buildAccountsTable() {
        TableColumn<AdminAccount, String> numberCol = column("Account Number", AdminAccount::getAccountNumber);
        numberCol.setPrefWidth(200);

        TableColumn<AdminAccount, String> typeCol = column("Type", AdminAccount::getAccountType);
        typeCol.setPrefWidth(150);

        TableColumn<AdminAccount, BigDecimal> balanceCol = new TableColumn<>("Balance");
        balanceCol.setPrefWidth(160);
        balanceCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getBalance()));
        balanceCol.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(BigDecimal balance, boolean empty) {
                super.updateItem(balance, empty);
                if (empty || balance == null) {
                    setGraphic(null);
                    setText(null);
                    return;
                }
                Label money = new Label("PHP " + Formatters.money(balance));
                money.getStyleClass().add("kb-detail-money");
                setGraphic(money);
                setText(null);
            }
        });

        TableColumn<AdminAccount, String> statusCol = new TableColumn<>("Status");
        statusCol.setPrefWidth(130);
        statusCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getStatus()));
        statusCol.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String status, boolean empty) {
                super.updateItem(status, empty);
                if (empty || getTableRow() == null || getTableRow().getItem() == null) {
                    setGraphic(null);
                    setText(null);
                    return;
                }
                setGraphic(StatusBadge.of(status, status));
                setText(null);
            }
        });

        accountsTable.getColumns().addAll(numberCol, typeCol, balanceCol, statusCol);
        accountsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        accountsTable.setPlaceholder(new Label("No accounts found for this customer."));
        return accountsTable;
    }

    private void loadAccounts() {
        spinner.setVisible(true);
        spinner.setManaged(true);
        statusLabel.setText("Loading accounts…");
        statusLabel.getStyleClass().remove("kb-status-error");
        statusLabel.getStyleClass().add("kb-status-muted");

        Async.call(
                () -> {
                    List<AdminAccount> all = ApplicationState.instance().api()
                            .adminAccounts(ApplicationState.instance().token());
                    Long id = customer.getId();
                    return all.stream()
                            .filter(a -> id != null && id.equals(a.getCustomerId()))
                            .toList();
                },
                this::showAccounts,
                this::showError);
    }

    private void showAccounts(List<AdminAccount> accounts) {
        spinner.setVisible(false);
        spinner.setManaged(false);
        accountsTable.getItems().setAll(accounts);
        statusLabel.setText("Showing " + accounts.size() + " account(s) for this customer.");
    }

    private void showError(ApiException error) {

        if (UiErrors.isSessionExpired(error)) {
            MainApp.handleSessionExpired();
            return;
        }
        spinner.setVisible(false);
        spinner.setManaged(false);
        accountsTable.getItems().clear();
        statusLabel.getStyleClass().remove("kb-status-muted");
        statusLabel.getStyleClass().add("kb-status-error");
        statusLabel.setText(error.statusCode() == 404
                ? UiErrors.customerNotFound()
                : UiErrors.message(error));
    }

    private static TableColumn<AdminAccount, String> column(String title,
                                                            Function<AdminAccount, String> extract) {
        TableColumn<AdminAccount, String> column = new TableColumn<>(title);
        column.setCellValueFactory(data -> new ReadOnlyStringWrapper(extract.apply(data.getValue())));
        return column;
    }

    /** Simple titled section container. */
    private static final class Section extends VBox {
        private Section(String title) {
            getStyleClass().add("kb-section");
            Label heading = new Label(title);
            heading.getStyleClass().add("kb-section-title");
            getChildren().add(heading);
        }

        static VBox create(String title) {
            return new Section(title);
        }
    }
}