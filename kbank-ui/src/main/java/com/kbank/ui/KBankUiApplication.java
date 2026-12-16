package com.kbank.ui;

import javafx.application.Application;

/**
 * Entry point for the MERIDIAN Admin Portal.
 * <p>
 * The JavaFX Application class is {@link MainApp}; this launcher only exists so
 * the application can be started with {@code java -cp ... com.kbank.ui.KBankUiApplication}
 * and via the javafx-maven-plugin without being the Application class itself.
 */
public final class KBankUiApplication {

    private KBankUiApplication() {
    }

    public static void main(String[] args) {
        Application.launch(MainApp.class, args);
    }
}