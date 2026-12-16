package com.kbank.ui.screen;

import com.kbank.ui.ApplicationState;
import com.kbank.ui.MainApp;
import com.kbank.ui.api.ApiException;
import com.kbank.ui.components.Brand;
import com.kbank.ui.components.KButton;
import com.kbank.ui.components.PasswordFieldToggle;
import com.kbank.ui.model.RegistrationRequest;
import com.kbank.ui.util.Async;
import com.kbank.ui.util.RegistrationInput;
import com.kbank.ui.util.SubmissionGuard;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * Customer self-registration screen. It uses only the existing
 * {@code POST /api/auth/register} endpoint and returns to sign-in after a
 * successful creation; the registration token is never installed as a session.
 */
public final class RegistrationScreen extends BorderPane {

    private final TextField usernameField = new TextField();
    private final TextField emailField = new TextField();
    private final TextField firstNameField = new TextField();
    private final TextField middleNameField = new TextField();
    private final TextField lastNameField = new TextField();
    private final TextField phoneField = new TextField();
    private final TextField addressField = new TextField();
    private final PasswordFieldToggle passwordField = new PasswordFieldToggle("8 to 72 characters");
    private final PasswordFieldToggle confirmField = new PasswordFieldToggle("Confirm password");
    private final Button createButton = KButton.primary("Create Account");
    private final Hyperlink signInLink = new Hyperlink("Back to sign in");
    private final ProgressIndicator busy = new ProgressIndicator();
    private final Label statusLabel = new Label();
    private final SubmissionGuard guard = new SubmissionGuard();

    public RegistrationScreen() {
        getStyleClass().add("kb-login-scene");
        setCenter(card());
    }

    private VBox card() {
        VBox card = new VBox(10);
        card.getStyleClass().addAll("kb-login-panel", "kb-register-panel");
        card.setAlignment(Pos.TOP_LEFT);
        card.setFillWidth(true);

        Label title = new Label("Create a customer account");
        title.getStyleClass().add("kb-register-title");

        Label subtitle = new Label("Set up your " + Brand.NAME + " online banking credentials.");
        subtitle.getStyleClass().add("kb-login-prompt");
        subtitle.setWrapText(true);

        usernameField.setPromptText("Choose a username");
        emailField.setPromptText("name@example.com");
        firstNameField.setPromptText("First name");
        middleNameField.setPromptText("Middle name (optional)");
        lastNameField.setPromptText("Last name");
        phoneField.setPromptText("Phone (optional)");
        addressField.setPromptText("Address (optional)");

        List.of(usernameField, emailField, firstNameField, middleNameField,
                lastNameField, phoneField, addressField).forEach(field -> {
            field.getStyleClass().add("kb-field");
            field.setMaxWidth(Double.MAX_VALUE);
            field.setOnAction(e -> doRegister());
        });
        passwordField.setOnAction(e -> doRegister());
        confirmField.setOnAction(e -> doRegister());

        createButton.setMaxWidth(Double.MAX_VALUE);
        createButton.setPrefHeight(42);
        createButton.setDefaultButton(true);
        createButton.setOnAction(e -> doRegister());

        busy.setPrefSize(18, 18);
        busy.setVisible(false);
        busy.setManaged(false);
        busy.getStyleClass().add("kb-busy");

        statusLabel.getStyleClass().add("kb-login-status");
        statusLabel.setWrapText(true);
        statusLabel.setVisible(false);
        statusLabel.setManaged(false);

        signInLink.getStyleClass().add("kb-login-link");
        signInLink.setOnAction(e -> MainApp.showLogin());

        HBox links = new HBox(signInLink);
        links.setAlignment(Pos.CENTER);
        links.getStyleClass().add("kb-login-register-row");

        Label note = new Label("Your password is masked and is never displayed or stored by this application.");
        note.getStyleClass().add("kb-login-note");
        note.setWrapText(true);

        VBox statusArea = new VBox(4, statusLabel, createButton, busy);
        statusArea.setAlignment(Pos.CENTER);
        statusArea.setFillWidth(true);

        card.getChildren().addAll(
                title, subtitle,
                inputGroup("Username", usernameField),
                inputGroup("Email", emailField),
                inputGroup("First name", firstNameField),
                inputGroup("Middle name", middleNameField),
                inputGroup("Last name", lastNameField),
                inputGroup("Password", passwordField),
                inputGroup("Confirm password", confirmField),
                inputGroup("Phone", phoneField),
                inputGroup("Address", addressField),
                statusArea, links, note);
        return card;
    }

    private VBox inputGroup(String labelText, Node input) {
        Label label = new Label(labelText);
        label.getStyleClass().add("kb-form-label");
        VBox group = new VBox(5, label, input);
        group.setFillWidth(true);
        return group;
    }

    private void doRegister() {
        if (guard.isRunning()) {
            return;
        }

        RegistrationRequest request = new RegistrationRequest(
                trim(usernameField.getText()),
                trim(emailField.getText()),
                passwordField.getText(),
                trim(firstNameField.getText()),
                trim(middleNameField.getText()),
                trim(lastNameField.getText()),
                trim(phoneField.getText()),
                trim(addressField.getText()));

        String problem = RegistrationInput.validate(request, confirmField.getText());
        if (problem != null) {
            showStatus(problem, true);
            return;
        }

        guard.begin();
        clearInputErrors();
        setBusy(true);
        showStatus(null, false);

        Async.call(
                () -> ApplicationState.instance().api().register(request),
                ignored -> succeed(),
                this::deny);
    }

    private void succeed() {
        guard.finish();
        passwordField.clear();
        confirmField.clear();
        MainApp.showLogin("Customer account created. Sign in to continue.");
    }

    private void deny(ApiException error) {
        guard.finish();
        setBusy(false);
        String message = error.getMessage();
        showStatus(message == null || message.isBlank()
                ? "Unable to create the account. Please try again."
                : message, true);
    }

    private void setBusy(boolean busyNow) {
        busy.setVisible(busyNow);
        busy.setManaged(busyNow);
        createButton.setDisable(busyNow);
        signInLink.setDisable(busyNow);
        List.of(usernameField, emailField, firstNameField, middleNameField,
                lastNameField, phoneField, addressField, passwordField, confirmField)
                .forEach(field -> field.setDisable(busyNow));
    }

    private void clearInputErrors() {
        List.of(usernameField, emailField, firstNameField, middleNameField,
                lastNameField, phoneField, addressField)
                .forEach(field -> field.getStyleClass().remove("kb-field-error"));
        passwordField.setError(false);
        confirmField.setError(false);
    }

    private void showStatus(String message, boolean error) {
        if (message == null || message.isBlank()) {
            statusLabel.setVisible(false);
            statusLabel.setManaged(false);
            statusLabel.setText("");
            return;
        }
        statusLabel.getStyleClass().setAll("kb-login-status");
        statusLabel.getStyleClass().add(error ? "kb-login-status-error" : "kb-login-status-info");
        statusLabel.setText(message);
        statusLabel.setVisible(true);
        statusLabel.setManaged(true);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
