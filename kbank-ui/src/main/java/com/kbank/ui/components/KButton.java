package com.kbank.ui.components;

import javafx.scene.control.Button;

/**
 * Factory for consistently styled buttons. Avoids scattering style-class
 * strings across screens.
 */
public final class KButton {

    private KButton() {
    }

    public static Button primary(String text) {
        return styled(text, "kb-btn", "kb-btn-primary");
    }

    public static Button gold(String text) {
        return styled(text, "kb-btn", "kb-btn-gold");
    }

    public static Button outline(String text) {
        return styled(text, "kb-btn", "kb-btn-outline");
    }

    public static Button danger(String text) {
        return styled(text, "kb-btn", "kb-btn-danger");
    }

    public static Button small(Button button) {
        button.getStyleClass().add("kb-btn-small");
        return button;
    }

    private static Button styled(String text, String... classes) {
        Button button = new Button(text);
        button.getStyleClass().addAll(classes);
        button.setMinHeight(36);
        return button;
    }
}
