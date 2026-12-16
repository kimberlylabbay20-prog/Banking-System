package com.kbank.ui.screen;

import com.kbank.ui.components.Styles;
import com.kbank.ui.model.CustomerAccount;
import com.kbank.ui.util.Formatters;
import com.kbank.ui.util.MoneyOperationInput;
import javafx.event.ActionEvent;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * Input dialog for a deposit or withdrawal. Validation is performed before the
 * dialog can close; confirmation and the actual API call happen in the details
 * screen after this returns.
 */
final class MoneyOperationDialog {

    private MoneyOperationDialog() {
    }

    static Optional<MoneyOperationInput> show(String action, CustomerAccount account) {
        Dialog<MoneyOperationInput> dialog = new Dialog<>();
        dialog.setTitle("MERIDIAN");
        dialog.setHeaderText(action + " funds");

        DialogPane pane = dialog.getDialogPane();
        pane.getStyleClass().add("kb-dialog");
        pane.getStylesheets().add(Styles.stylesheet());

        Label accountLabel = new Label("Account " + safe(account == null ? null : account.getAccountNumber()));
        accountLabel.getStyleClass().add("kb-detail-value");

        BigDecimal balance = account == null ? null : account.getBalance();
        Label balanceLabel = new Label(balance == null
                ? "Current balance: not available"
                : "Current balance: PHP " + Formatters.money(balance));
        balanceLabel.getStyleClass().add("kb-muted");

        Label amountLabel = new Label("Amount (PHP)");
        amountLabel.getStyleClass().add("kb-form-label");

        TextField amountField = new TextField();
        amountField.setPromptText("0.00");
        amountField.getStyleClass().add("kb-field");

        Label descriptionLabel = new Label("Description (optional)");
        descriptionLabel.getStyleClass().add("kb-form-label");

        TextField descriptionField = new TextField();
        descriptionField.setPromptText("Optional note for your records");
        descriptionField.getStyleClass().add("kb-field");

        Label errorLabel = new Label();
        errorLabel.getStyleClass().addAll("kb-page-status", "kb-status-error");
        errorLabel.setWrapText(true);

        VBox form = new VBox(8);
        form.setPrefWidth(380);
        form.getChildren().addAll(
                accountLabel, balanceLabel, amountLabel, amountField,
                descriptionLabel, descriptionField, errorLabel);
        pane.setContent(form);

        ButtonType submitType = new ButtonType(action, ButtonBar.ButtonData.OK_DONE);
        pane.getButtonTypes().addAll(ButtonType.CANCEL, submitType);

        Button submit = (Button) pane.lookupButton(submitType);
        submit.getStyleClass().addAll("kb-btn", "kb-btn-primary");

        Button cancel = (Button) pane.lookupButton(ButtonType.CANCEL);
        cancel.getStyleClass().addAll("kb-btn", "kb-btn-outline");

        MoneyOperationInput[] parsed = new MoneyOperationInput[1];
        submit.addEventFilter(ActionEvent.ACTION, event -> {
            try {
                parsed[0] = MoneyOperationInput.parse(amountField.getText(), descriptionField.getText());
                errorLabel.setText("");
            } catch (IllegalArgumentException e) {
                parsed[0] = null;
                errorLabel.setText(e.getMessage());
                event.consume();
            }
        });

        dialog.setResultConverter(button -> button == submitType ? parsed[0] : null);
        return dialog.showAndWait();
    }

    private static String safe(String value) {
        return value == null || value.isBlank() ? "—" : value;
    }
}
