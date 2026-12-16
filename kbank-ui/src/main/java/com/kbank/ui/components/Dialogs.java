package com.kbank.ui.components;

import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DialogPane;

/**
 * Shared confirmation/info/error dialogs styled with the app stylesheet.
 */
public final class Dialogs {

    private Dialogs() {
    }

    public static void info(String header, String content) {
        show(Alert.AlertType.INFORMATION, header, content);
    }

    public static void warn(String header, String content) {
        show(Alert.AlertType.WARNING, header, content);
    }

    public static void error(String header, String content) {
        show(Alert.AlertType.ERROR, header, content);
    }

    public static boolean confirm(String header, String content) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        style(alert);
        alert.setTitle("MERIDIAN");
        alert.setHeaderText(header);
        alert.setContentText(content);

        Button ok = (Button) alert.getDialogPane().lookupButton(ButtonType.OK);
        ok.getStyleClass().addAll("kb-btn", "kb-btn-primary");
        Button cancel = (Button) alert.getDialogPane().lookupButton(ButtonType.CANCEL);
        cancel.getStyleClass().addAll("kb-btn", "kb-btn-outline");

        return alert.showAndWait().map(ButtonType.OK::equals).orElse(false);
    }

    private static void show(Alert.AlertType type, String header, String content) {
        Alert alert = new Alert(type);
        style(alert);
        alert.setTitle("MERIDIAN");
        alert.setHeaderText(header);
        alert.setContentText(content);
        alert.showAndWait();
    }

    private static void style(Alert alert) {
        DialogPane pane = alert.getDialogPane();
        pane.getStyleClass().add("kb-dialog");
        pane.getStylesheets().add(Styles.stylesheet());
    }
}