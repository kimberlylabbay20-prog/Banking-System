package com.kbank.ui.screen;

import com.kbank.ui.ApplicationState;
import com.kbank.ui.MainApp;
import com.kbank.ui.api.ApiException;
import com.kbank.ui.components.Dialogs;
import com.kbank.ui.components.KButton;
import com.kbank.ui.components.PageHeader;
import com.kbank.ui.model.CustomerAccount;
import com.kbank.ui.model.CustomerAccountTypes;
import com.kbank.ui.model.TransferResult;
import com.kbank.ui.util.Async;
import com.kbank.ui.util.Formatters;
import com.kbank.ui.util.SubmissionGuard;
import com.kbank.ui.util.UiErrors;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.util.List;

/**
 * Customer transfer form backed by POST /api/transfers.
 * <p>
 * Only the authenticated customer's ACTIVE accounts are offered as sources.
 * The backend still validates ownership, both account statuses, the same-account
 * rule, and available funds inside its transaction. This screen never deducts a
 * balance locally and only shows a completed result after the backend responds.
 */
public final class CustomerTransferScreen extends ScrollPane {

    private final VBox page = new VBox(20);
    private final ComboBox<CustomerAccount> sourceBox = new ComboBox<>();
    private final TextField destinationField = new TextField();
    private final TextField amountField = new TextField();
    private final TextField descriptionField = new TextField();
    private final Button transferButton = KButton.primary("Transfer");
    private final Button refreshButton = KButton.outline("Refresh");
    private final Button retryButton = KButton.primary("Retry");

    private final Label formStatus = new Label();
    private final Label statusLabel = new Label();
    private final ProgressIndicator spinner = new ProgressIndicator();
    private final VBox resultSection = new VBox();

    private final SubmissionGuard guard = new SubmissionGuard();
    private List<CustomerAccount> eligibleAccounts = List.of();
    private boolean loading;
    private boolean submitting;

    public CustomerTransferScreen() {
        setFitToWidth(true);
        setHbarPolicy(ScrollBarPolicy.NEVER);
        setVbarPolicy(ScrollBarPolicy.AS_NEEDED);
        getStyleClass().add("kb-page-scroll");

        page.getStyleClass().add("kb-page");
        setContent(page);

        configureSourceBox();
        resultSection.setVisible(false);
        resultSection.setManaged(false);

        page.getChildren().addAll(header(), transferSection(), resultSection, statusRow());
        load();
    }

    private HBox header() {
        refreshButton.setOnAction(e -> load());

        VBox pageHeader = PageHeader.create(
                "Transfer",
                "Move funds from one of your active MERIDIAN accounts to another MERIDIAN account.");
        HBox.setHgrow(pageHeader, Priority.ALWAYS);

        HBox header = new HBox(16);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getChildren().addAll(pageHeader, refreshButton);
        return header;
    }

    private VBox transferSection() {
        VBox section = new VBox(14);
        section.getStyleClass().add("kb-section");

        Label heading = new Label("Transfer funds");
        heading.getStyleClass().add("kb-section-title");

        Label hint = new Label(
                "Only active accounts can be used as a source. "
                        + "MERIDIAN validates the destination account and available balance when you submit.");
        hint.getStyleClass().add("kb-muted");
        hint.setWrapText(true);

        GridPane grid = new GridPane();
        grid.setHgap(16);
        grid.setVgap(12);

        ColumnConstraints labelColumn = new ColumnConstraints();
        labelColumn.setMinWidth(150);
        ColumnConstraints fieldColumn = new ColumnConstraints();
        fieldColumn.setHgrow(Priority.ALWAYS);
        fieldColumn.setFillWidth(true);
        grid.getColumnConstraints().addAll(labelColumn, fieldColumn);

        sourceBox.setMaxWidth(Double.MAX_VALUE);
        sourceBox.getStyleClass().add("kb-field");
        sourceBox.setPromptText("Select an active account");

        destinationField.setPromptText("KB000000000000");
        destinationField.getStyleClass().add("kb-field");
        destinationField.setMaxWidth(Double.MAX_VALUE);

        amountField.setPromptText("0.00");
        amountField.getStyleClass().add("kb-field");
        amountField.setMaxWidth(Double.MAX_VALUE);

        descriptionField.setPromptText("Optional note for your records");
        descriptionField.getStyleClass().add("kb-field");
        descriptionField.setMaxWidth(Double.MAX_VALUE);

        grid.add(fieldLabel("From account"), 0, 0);
        grid.add(sourceBox, 1, 0);
        grid.add(fieldLabel("To account number"), 0, 1);
        grid.add(destinationField, 1, 1);
        grid.add(fieldLabel("Amount (PHP)"), 0, 2);
        grid.add(amountField, 1, 2);
        grid.add(fieldLabel("Description (optional)"), 0, 3);
        grid.add(descriptionField, 1, 3);

        formStatus.getStyleClass().addAll("kb-page-status", "kb-status-muted");
        formStatus.setWrapText(true);

        transferButton.setOnAction(e -> submitTransfer());

        HBox actions = new HBox(10);
        actions.setAlignment(Pos.CENTER_RIGHT);
        actions.getChildren().add(transferButton);

        section.getChildren().addAll(heading, hint, grid, formStatus, actions);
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

    private void configureSourceBox() {
        sourceBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(CustomerAccount account) {
                return account == null ? "" : sourceLabel(account);
            }

            @Override
            public CustomerAccount fromString(String value) {
                return null;
            }
        });
    }

    private void load() {
        loading = true;
        updateFormState();
        refreshButton.setDisable(true);
        retryButton.setVisible(false);
        retryButton.setManaged(false);
        spinner.setVisible(true);
        spinner.setManaged(true);
        setFormStatus("Loading your eligible source accounts…", false);
        setStatus("Loading your eligible source accounts…", false);

        Async.call(
                () -> ApplicationState.instance().api().getMyAccounts(token()),
                this::showAccounts,
                this::showError);
    }

    private void showAccounts(List<CustomerAccount> accounts) {
        Long selectedId = selectedSourceId();

        loading = false;
        spinner.setVisible(false);
        spinner.setManaged(false);
        retryButton.setVisible(false);
        retryButton.setManaged(false);
        refreshButton.setDisable(false);

        eligibleAccounts = CustomerAccountOperations.eligibleSources(accounts);
        sourceBox.getItems().setAll(eligibleAccounts);
        CustomerAccount selected = findById(selectedId);
        if (selected == null) {
            sourceBox.getSelectionModel().clearSelection();
        } else {
            sourceBox.getSelectionModel().select(selected);
        }

        if (eligibleAccounts.isEmpty()) {
            setFormStatus("You need at least one active MERIDIAN account to make a transfer.", false);
            setStatus("No active source accounts are available.", false);
        } else {
            setFormStatus("Select a source account and enter the transfer details.", false);
            setStatus("Showing " + accountCount(eligibleAccounts.size())
                    + " eligible for transfers.", false);
        }
        updateFormState();
    }

    private void showError(ApiException error) {
        if (UiErrors.isSessionExpired(error)) {
            MainApp.handleSessionExpired();
            return;
        }

        loading = false;
        eligibleAccounts = List.of();
        sourceBox.getItems().clear();
        sourceBox.setValue(null);
        spinner.setVisible(false);
        spinner.setManaged(false);
        refreshButton.setDisable(false);
        retryButton.setVisible(true);
        retryButton.setManaged(true);

        String message = UiErrors.message(error);
        setFormStatus(message, true);
        setStatus(message, true);
        updateFormState();
    }

    private void submitTransfer() {
        clearResult();

        TransferInput input;
        try {
            input = TransferInput.validate(
                    sourceBox.getValue(),
                    destinationField.getText(),
                    amountField.getText(),
                    descriptionField.getText());
        } catch (IllegalArgumentException e) {
            setFormStatus(e.getMessage(), true);
            return;
        }

        if (!guard.begin()) {
            return;
        }
        if (!Dialogs.confirm("Confirm Transfer", confirmation(input))) {
            guard.finish();
            return;
        }

        submitting = true;
        spinner.setVisible(true);
        spinner.setManaged(true);
        setFormStatus("Waiting for MERIDIAN confirmation…", false);
        setStatus("Submitting your transfer…", false);
        updateFormState();

        Async.call(
                () -> ApplicationState.instance().api().transfer(
                        token(),
                        input.source().getAccountNumber(),
                        input.destinationAccountNumber(),
                        input.amount(),
                        input.description()),
                this::showSuccess,
                this::showFailure);
    }

    private void showSuccess(TransferResult result) {
        submitting = false;
        guard.finish();
        spinner.setVisible(false);
        spinner.setManaged(false);
        refreshButton.setDisable(false);
        updateFormState();

        if (result == null) {
            showFailure(new ApiException(500, "The server returned an empty transfer response."));
            return;
        }

        renderResult(result);
        destinationField.clear();
        amountField.clear();
        descriptionField.clear();
        setFormStatus("Transfer completed. You can start another transfer.", false);
        setStatus("Transfer completed. Refreshing your account balances…", false);
        load();
    }

    private void showFailure(ApiException error) {
        submitting = false;
        guard.finish();
        spinner.setVisible(false);
        spinner.setManaged(false);
        refreshButton.setDisable(false);

        if (UiErrors.isSessionExpired(error)) {
            MainApp.handleSessionExpired();
            return;
        }

        String message = UiErrors.transferMessage(error);
        setFormStatus(message, true);
        setStatus(message, true);
        updateFormState();
        Dialogs.error("Transfer Failed", message);
    }

    private void renderResult(TransferResult result) {
        VBox section = section("Transfer Result");

        Label confirmed = new Label("MERIDIAN confirmed the transfer.");
        confirmed.getStyleClass().add("kb-status-success");
        confirmed.setWrapText(true);

        VBox details = new VBox(8);
        details.getChildren().addAll(
                detail("Amount", moneyOrDash(result.getAmount())),
                detail("From account", safe(result.getSourceAccountNumber())),
                detail("To account", safe(result.getDestinationAccountNumber())),
                detail("Description", safe(result.getDescription())),
                detail("Source balance before", moneyOrDash(result.getSourceBalanceBefore())),
                detail("Source balance after", moneyOrDash(result.getSourceBalanceAfter())),
                detail("Destination balance before",
                        moneyOrDash(result.getDestinationBalanceBefore())),
                detail("Destination balance after",
                        moneyOrDash(result.getDestinationBalanceAfter())),
                detail("Source reference", safe(result.getSourceReferenceNumber())),
                detail("Destination reference",
                        safe(result.getDestinationReferenceNumber())));

        section.getChildren().addAll(confirmed, details);
        resultSection.getChildren().setAll(section);
        resultSection.setVisible(true);
        resultSection.setManaged(true);
    }

    private void clearResult() {
        resultSection.getChildren().clear();
        resultSection.setVisible(false);
        resultSection.setManaged(false);
    }

    private void updateFormState() {
        boolean disabled = loading || submitting || eligibleAccounts.isEmpty();
        sourceBox.setDisable(disabled);
        destinationField.setDisable(disabled);
        amountField.setDisable(disabled);
        descriptionField.setDisable(disabled);
        transferButton.setDisable(disabled);
        refreshButton.setDisable(loading || submitting);
    }

    private Long selectedSourceId() {
        CustomerAccount selected = sourceBox.getValue();
        return selected == null ? null : selected.getId();
    }

    private CustomerAccount findById(Long id) {
        if (id == null) {
            return eligibleAccounts.isEmpty() ? null : eligibleAccounts.get(0);
        }
        for (CustomerAccount account : eligibleAccounts) {
            if (id.equals(account.getId())) {
                return account;
            }
        }
        return eligibleAccounts.isEmpty() ? null : eligibleAccounts.get(0);
    }

    private static String confirmation(TransferInput input) {
        String balance = input.source().getBalance() == null
                ? "Not available"
                : "PHP " + Formatters.money(input.source().getBalance());
        String description = input.description() == null
                ? ""
                : "\nDescription: " + input.description();

        return "From: " + safe(input.source().getAccountNumber())
                + "\nTo: " + input.destinationAccountNumber()
                + "\nAmount: PHP " + Formatters.money(input.amount())
                + "\nCurrent source balance: " + balance
                + description
                + "\n\nMERIDIAN will validate ownership, account status and available funds before moving money.";
    }

    private void setFormStatus(String message, boolean error) {
        formStatus.getStyleClass().removeAll("kb-status-muted", "kb-status-error");
        formStatus.getStyleClass().add(error ? "kb-status-error" : "kb-status-muted");
        formStatus.setText(message);
    }

    private void setStatus(String message, boolean error) {
        statusLabel.getStyleClass().removeAll("kb-status-muted", "kb-status-error");
        statusLabel.getStyleClass().add(error ? "kb-status-error" : "kb-status-muted");
        statusLabel.setText(message);
    }

    private static String sourceLabel(CustomerAccount account) {
        String number = safe(account.getAccountNumber());
        String type = CustomerAccountTypes.display(account.getAccountType());
        String balance = account.getBalance() == null
                ? "Balance not available"
                : "PHP " + Formatters.money(account.getBalance());
        return number + " · " + type + " · " + balance;
    }

    private static String accountCount(int count) {
        return count + (count == 1 ? " account" : " accounts");
    }

    private static String safe(String value) {
        return value == null || value.isBlank() ? "—" : value;
    }

    private static String moneyOrDash(BigDecimal value) {
        return value == null ? "—" : "PHP " + Formatters.money(value);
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

    private Label fieldLabel(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("kb-form-label");
        return label;
    }

    private HBox detail(String label, Node value) {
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
        current.setWrapText(true);
        current.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(current, Priority.ALWAYS);
        return detail(label, (Node) current);
    }
}
