package com.kbank.ui.screen;

import com.kbank.ui.ApplicationState;
import com.kbank.ui.MainApp;
import com.kbank.ui.api.ApiException;
import com.kbank.ui.components.Brand;
import com.kbank.ui.components.Icon;
import com.kbank.ui.components.KButton;
import com.kbank.ui.components.Logo;
import com.kbank.ui.components.PasswordFieldToggle;
import com.kbank.ui.model.UserSession;
import com.kbank.ui.util.Async;
import com.kbank.ui.util.SessionRole;
import com.kbank.ui.util.SubmissionGuard;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

/**
 * Shared MERIDIAN login. Authenticates against the backend
 * (POST /api/auth/login, then GET /api/me), then routes ADMIN users to the
 * admin layout and CUSTOMER users to the customer layout. Null, unknown or
 * unsupported roles are denied with a safe message and kept on this screen.
 * The JWT itself never leaves application memory and is never shown.
 */
public final class LoginScreen extends BorderPane {

    private static final String USERNAME_PROMPT = "e.g. Kimberly Labbay";

    private final TextField usernameField = new TextField();
    private final PasswordFieldToggle passwordField = new PasswordFieldToggle("Password");
    private final Button loginButton = KButton.primary("Sign In");
    private final Hyperlink registerLink = new Hyperlink("Create a customer account");
    private final ProgressIndicator busy = new ProgressIndicator();
    private final Label statusLabel = new Label();
    private final SubmissionGuard guard = new SubmissionGuard();

    public LoginScreen() {
        this(null);
    }

    public LoginScreen(String initialMessage) {
        getStyleClass().add("kb-login-scene");
        setCenter(splitLayout());
        showStatus(initialMessage, false);

        usernameField.textProperty().addListener((obs, old, value) -> {
            usernameField.getStyleClass().remove("kb-field-error");
            showStatus(null);
        });
    }

    private Parent splitLayout() {
        HBox split = new HBox(0);
        split.getStyleClass().add("kb-login-split");
        split.setAlignment(Pos.CENTER);
        split.setFillHeight(true);

        VBox form = formPanel();
        HBox.setHgrow(form, Priority.NEVER);

        StackPane brand = brandPanel();
        HBox.setHgrow(brand, Priority.ALWAYS);

        split.getChildren().addAll(form, brand);
        return split;
    }

    private VBox formPanel() {
        VBox form = new VBox(12);
        form.getStyleClass().addAll("kb-login-panel", "kb-login-form");
        form.setAlignment(Pos.TOP_LEFT);
        form.setFillWidth(true);

        Label prompt = new Label("Sign in to your " + Brand.NAME + " account.");
        prompt.getStyleClass().add("kb-login-prompt");
        prompt.setWrapText(true);

        Label usernameLabel = new Label("Username");
        usernameField.setPromptText(USERNAME_PROMPT);
        usernameField.setAccessibleText("Username");
        usernameField.getStyleClass().add("kb-field");
        usernameField.setOnAction(e -> doLogin());
        VBox usernameGroup = inputGroup(usernameLabel, usernameField);

        Label passwordLabel = new Label("Password");
        passwordField.setOnAction(e -> doLogin());
        VBox passwordGroup = inputGroup(passwordLabel, passwordField);

        loginButton.setMaxWidth(Double.MAX_VALUE);
        loginButton.setPrefHeight(44);
        loginButton.setDefaultButton(true);
        loginButton.setOnAction(e -> doLogin());

        busy.setPrefSize(18, 18);
        busy.setVisible(false);
        busy.setManaged(false);
        busy.getStyleClass().add("kb-busy");

        statusLabel.getStyleClass().add("kb-login-status");
        statusLabel.setWrapText(true);
        statusLabel.setVisible(false);
        statusLabel.setManaged(false);

        Label registerPrompt = new Label("New to " + Brand.NAME + "?");
        registerPrompt.getStyleClass().add("kb-login-inline");
        registerLink.getStyleClass().add("kb-login-link");
        registerLink.setOnAction(e -> MainApp.showRegister());
        HBox registerRow = new HBox(5, registerPrompt, registerLink);
        registerRow.setAlignment(Pos.CENTER);
        registerRow.getStyleClass().add("kb-login-register-row");

        Label note = new Label("Authorized access only. Your session is protected and never stored on this device.");
        note.getStyleClass().add("kb-login-note");
        note.setWrapText(true);

        Label security = new Label("Secure banking access - " + Brand.NAME);
        security.getStyleClass().add("kb-login-security");
        security.setGraphic(Icon.SECURITY.node(15, Color.web("#64748B")));
        security.setGraphicTextGap(8);

        form.getChildren().addAll(prompt, usernameGroup, passwordGroup,
                statusLabel, loginButton, busy, registerRow, note, security);
        return form;
    }

    private StackPane brandPanel() {
        StackPane brand = new StackPane();
        brand.getStyleClass().add("kb-login-brand-panel");

        VBox content = new VBox(14);
        content.setAlignment(Pos.CENTER_LEFT);
        content.setFillWidth(true);
        content.setMaxWidth(520);

        Node mark = Logo.login();
        mark.getStyleClass().add("kb-login-mark");

        Label title = new Label(Brand.NAME);
        title.getStyleClass().add("kb-login-heading");

        Label subtitle = new Label(Brand.SUBTITLE.toUpperCase());
        subtitle.getStyleClass().add("kb-login-subtitle");

        HBox ornament = new HBox(10);
        ornament.getStyleClass().add("kb-login-decor");
        Region goldRule = new Region();
        goldRule.getStyleClass().add("kb-login-rule-gold");
        Region jewel = new Region();
        jewel.getStyleClass().add("kb-login-jewel");
        Region burgundyRule = new Region();
        burgundyRule.getStyleClass().add("kb-login-rule-burgundy");
        ornament.getChildren().addAll(goldRule, jewel, burgundyRule);

        Label message = new Label(Brand.TAGLINE);
        message.getStyleClass().add("kb-login-message");
        message.setWrapText(true);

        Label assurance = new Label("A steady standard for accounts, transactions and administration.");
        assurance.getStyleClass().add("kb-login-assurance");
        assurance.setWrapText(true);

        content.getChildren().addAll(mark, title, subtitle, ornament, message, assurance);
        brand.getChildren().add(content);
        return brand;
    }

    private VBox inputGroup(Label label, Node input) {
        VBox group = new VBox(6);
        label.getStyleClass().add("kb-form-label");
        group.getChildren().addAll(label, input);
        return group;
    }

    private void doLogin() {
        if (guard.isRunning()) {
            return;
        }

        String username = usernameField.getText() == null ? "" : usernameField.getText().trim();
        String password = passwordField.getText() == null ? "" : passwordField.getText();
        clearInputErrors();

        if (username.isBlank() || password.isEmpty()) {
            if (username.isBlank()) {
                usernameField.getStyleClass().add("kb-field-error");
            }
            if (password.isEmpty()) {
                passwordField.setError(true);
            }
            showStatus("Please enter your username and password.", true);
            return;
        }

        guard.begin();
        setBusy(true);
        showStatus(null);

        Async.call(
                () -> doAuthenticate(username, password),
                this::admit,
                this::deny);
    }

    /**
     * Runs on a worker thread: login, then fetch identity and decide which
     * portal the backend-declared role may enter.
     */
    private AuthenticatedUser doAuthenticate(String username, String password) {
        String token = ApplicationState.instance().api().login(username, password).getToken();
        ApplicationState.instance().setToken(token);
        UserSession identity = ApplicationState.instance().api().me(token);
        SessionRole.Destination destination = SessionRole.destinationFor(identity.getRole());
        if (destination == SessionRole.Destination.DENIED) {
            ApplicationState.instance().clear();
            throw new ApiException(403, "This account role is not supported by this application.");
        }
        return new AuthenticatedUser(identity, destination);
    }

    private void admit(AuthenticatedUser authenticated) {
        guard.finish();
        ApplicationState.instance().signIn(ApplicationState.instance().token(), authenticated.identity());
        setBusy(false);
        clearInputErrors();
        usernameField.clear();
        passwordField.clear();

        switch (authenticated.destination()) {
            case ADMIN -> MainApp.showAdmin();
            case CUSTOMER -> MainApp.showCustomer();
            case DENIED -> {
                ApplicationState.instance().clear();
                MainApp.showLogin("This account role is not supported by this application.");
            }
        }
    }

    private void deny(ApiException error) {
        ApplicationState.instance().clear();
        guard.finish();
        setBusy(false);
        String message = error.getMessage();
        showStatus(message == null || message.isBlank()
                ? "Sign in failed. Please try again."
                : message, true);
    }

    private void setBusy(boolean busyNow) {
        busy.setVisible(busyNow);
        busy.setManaged(busyNow);
        loginButton.setDisable(busyNow);
        registerLink.setDisable(busyNow);
        usernameField.setDisable(busyNow);
        passwordField.setDisable(busyNow);
    }

    private void clearInputErrors() {
        usernameField.getStyleClass().remove("kb-field-error");
        passwordField.setError(false);
    }

    private void showStatus(String message) {
        showStatus(message, true);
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

    private record AuthenticatedUser(UserSession identity, SessionRole.Destination destination) {
    }
}
