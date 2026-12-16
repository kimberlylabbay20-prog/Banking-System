package com.kbank.ui.components;

import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Titled number card used on the admin dashboard.
 */
public final class SummaryCard {

    private SummaryCard() {
    }

    public static VBox create(String label, String value) {
        return create(label, new Label(value));
    }

    /**
     * Variant that accepts an existing value label so screens can update the
     * displayed value later.
     */
    public static VBox create(String label, Label valueLabel) {
        Region accent = new Region();
        accent.getStyleClass().add("kb-summary-accent");
        accent.getStyleClass().add(accentClass(label));

        Label labelNode = new Label(label);
        labelNode.getStyleClass().add("kb-summary-label");

        valueLabel.getStyleClass().add("kb-summary-value");

        VBox card = new VBox(8);
        card.getStyleClass().add("kb-summary-card");
        card.getChildren().addAll(accent, labelNode, valueLabel);
        return card;
    }

    static String accentClass(String label) {
        String text = label == null ? "" : label.toLowerCase();
        if (text.contains("active")) {
            return "kb-acc-success";
        }
        if (text.contains("frozen")) {
            return "kb-acc-gold";
        }
        if (text.contains("closed")) {
            return "kb-acc-danger";
        }
        return "kb-acc-navy";
    }
}