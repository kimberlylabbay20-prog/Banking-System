package com.kbank.ui.components;

import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Ellipse;
import javafx.scene.shape.Line;
import javafx.scene.control.TextInputControl;

/**
 * Password field with a show/hide eye toggle. While hidden a
 * {@link PasswordField} renders bullets; clicking the eye reveals the same
 * text in a {@link TextField}. The password only exists in the control's text
 * property (never logged, never persisted). The toggle occupies its own
 * reserved space, so text cannot run underneath the icon.
 */
public final class PasswordFieldToggle extends HBox {

    private static final Color NAVY = Color.rgb(18, 52, 91);
    private static final Color MUTED = Color.rgb(91, 107, 127);
    private static final Color ACCENT = Color.rgb(58, 124, 165);

    private final PasswordField masked = new PasswordField();
    private final TextField revealed = new TextField();
    private final StackPane stack = new StackPane();
    private final Button toggle = new Button();
    private boolean showing;

    public PasswordFieldToggle(String promptText) {
        getStyleClass().add("kb-passwordbox");
        setAlignment(Pos.CENTER_LEFT);

        masked.getStyleClass().add("kb-passwordbox-field");
        revealed.getStyleClass().add("kb-passwordbox-field");
        masked.setPromptText(promptText);
        revealed.setPromptText(promptText);
        masked.setAccessibleText("Password");
        revealed.setAccessibleText("Password");

        masked.setMaxWidth(Double.MAX_VALUE);
        revealed.setMaxWidth(Double.MAX_VALUE);

        revealed.setVisible(false);
        revealed.setManaged(false);
        stack.getChildren().addAll(revealed, masked);

        HBox.setHgrow(stack, Priority.ALWAYS);
        stack.setAlignment(Pos.CENTER_LEFT);

        toggle.getStyleClass().add("kb-passwordbox-toggle");
        toggle.setMinWidth(38);
        toggle.setPrefWidth(38);
        toggle.setMaxWidth(38);
        toggle.setGraphic(eye(false));
        toggle.setTooltip(new Tooltip("Show password"));
        toggle.setAccessibleText("Show password");
        toggle.setAccessibleHelp("Reveal or hide the password");
        toggle.setFocusTraversable(true);
        toggle.setOnAction(e -> toggleVisibility());

        masked.focusedProperty().addListener((obs, was, is) -> refreshFocusStyle());
        revealed.focusedProperty().addListener((obs, was, is) -> refreshFocusStyle());
        toggle.focusedProperty().addListener((obs, was, is) -> refreshFocusStyle());

        getChildren().addAll(stack, toggle);
    }

    public String getText() {
        return showing ? revealed.getText() : masked.getText();
    }

    public void clear() {
        masked.clear();
        revealed.clear();
    }

    public void setOnAction(EventHandler<ActionEvent> handler) {
        masked.setOnAction(handler);
        revealed.setOnAction(handler);
    }

    public void requestFieldFocus() {
        (showing ? revealed : masked).requestFocus();
    }

    /** Highlights the whole field after a validation failure. */
    public void setError(boolean error) {
        if (error) {
            if (!getStyleClass().contains("kb-passwordbox-error")) {
                getStyleClass().add("kb-passwordbox-error");
            }
        } else {
            getStyleClass().remove("kb-passwordbox-error");
        }
    }

    private void toggleVisibility() {
        String current = getText();
        showing = !showing;

        masked.setText(current);
        revealed.setText(current);
        masked.setVisible(!showing);
        masked.setManaged(!showing);
        revealed.setVisible(showing);
        revealed.setManaged(showing);
        masked.positionCaret(current.length());
        revealed.positionCaret(current.length());

        toggle.setGraphic(eye(showing));
        String hint = showing ? "Hide password" : "Show password";
        toggle.setTooltip(new Tooltip(hint));
        toggle.setAccessibleText(hint);
    }

    private void refreshFocusStyle() {
        boolean focused = masked.isFocused() || revealed.isFocused() || toggle.isFocused();
        if (focused) {
            if (!getStyleClass().contains("kb-passwordbox-focus")) {
                getStyleClass().add("kb-passwordbox-focus");
            }
        } else {
            getStyleClass().remove("kb-passwordbox-focus");
        }
    }

    private static Node eye(boolean slashed) {
        Ellipse rim = new Ellipse(8.5, 6.0);
        rim.setStroke(MUTED);
        rim.setStrokeWidth(1.6);
        rim.setFill(null);

        Circle pupil = new Circle(3.0);
        pupil.setFill(NAVY);

        Group eye = new Group(rim, pupil);
        if (slashed) {
            Line cross = new Line(-7.5, 7.5, 7.5, -7.5);
            cross.setStroke(ACCENT);
            cross.setStrokeWidth(1.8);
            eye.getChildren().add(cross);
        }
        return eye;
    }

    /** Package-private access for tests that inspect the underlying controls. */
    TextInputControl field() {
        return showing ? revealed : masked;
    }
}
