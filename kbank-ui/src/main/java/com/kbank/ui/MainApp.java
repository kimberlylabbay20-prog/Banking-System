package com.kbank.ui;

import com.kbank.ui.components.Brand;
import com.kbank.ui.components.MeridianMark;
import com.kbank.ui.components.Styles;
import com.kbank.ui.screen.AdminLayout;
import com.kbank.ui.screen.CustomerLayout;
import com.kbank.ui.screen.LoginScreen;
import com.kbank.ui.screen.RegistrationScreen;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.stage.Stage;

/**
 * JavaFX application shell. Owns the primary stage and toggles between the
 * login screen, the admin layout and the customer layout. Holds no credentials
 * or tokens itself - that state lives in {@link ApplicationState}.
 */
public final class MainApp extends Application {

    private static MainApp instance;

    private final StackPane root = new StackPane();
    private Stage stage;
    private Scene scene;

    @Override
    public void start(Stage stage) {
        instance = this;
        this.stage = stage;

        root.getStyleClass().add("kb-root");
        scene = new Scene(root, 1280, 800);
        scene.getStylesheets().add(Styles.stylesheet());

        stage.setMinWidth(1080);
        stage.setMinHeight(700);
        stage.setScene(scene);
        stage.getIcons().add(renderWindowIcon());

        showLogin();
        stage.show();
    }

    private static WritableImage renderWindowIcon() {
        MeridianMark mark = new MeridianMark(64);
        javafx.scene.SnapshotParameters parameters = new javafx.scene.SnapshotParameters();
        parameters.setFill(Color.TRANSPARENT);
        return mark.snapshot(parameters, null);
    }

    public static void showLogin() {
        showLogin(null);
    }

    public static void showLogin(String message) {
        MainApp app = requireStarted();
        app.stage.setTitle(Brand.LOGIN_TITLE);
        app.root.getChildren().setAll(
                message == null || message.isBlank() ? new LoginScreen() : new LoginScreen(message));
    }

    public static void showRegister() {
        MainApp app = requireStarted();
        app.stage.setTitle(Brand.REGISTER_TITLE);
        app.root.getChildren().setAll(new RegistrationScreen());
    }

    public static void showAdmin() {
        MainApp app = requireStarted();
        app.stage.setTitle(Brand.ADMIN_TITLE);
        app.root.getChildren().setAll(new AdminLayout());
    }

    public static void showCustomer() {
        MainApp app = requireStarted();
        app.stage.setTitle(Brand.CUSTOMER_TITLE);
        app.root.getChildren().setAll(new CustomerLayout());
    }

    public static void handleSessionExpired() {
        ApplicationState state = ApplicationState.instance();
        if (!state.hasSession()) {
            showLogin();
            return;
        }
        state.clear();
        showLogin("Your session expired. Please sign in again.");
    }

    /**
     * Opens the backend-provided hosted verification URL in the user's default
     * browser. The URL is not a secret; Didit credentials never reach the UI.
     */
    public static void openExternal(String url) {
        MainApp app = requireStarted();
        if (url == null || url.isBlank()) {
            throw new IllegalArgumentException("Verification URL is empty.");
        }
        app.getHostServices().showDocument(url);
    }

    private static MainApp requireStarted() {
        if (instance == null) {
            throw new IllegalStateException(Brand.NAME + " is not running.");
        }
        return instance;
    }
}
