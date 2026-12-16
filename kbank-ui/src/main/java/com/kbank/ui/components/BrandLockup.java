package com.kbank.ui.components;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * Reusable MERIDIAN logo + wordmark combination. Keeps brand presentation
 * consistent across login and application shells without duplicating layout.
 */
public final class BrandLockup extends HBox {

    public BrandLockup(Node mark, String title, String subtitle, boolean dark) {
        getStyleClass().add(dark ? "meridian-lockup-dark" : "meridian-lockup-light");
        setAlignment(Pos.CENTER_LEFT);
        setSpacing(12);

        Label titleLabel = new Label(title);
        titleLabel.getStyleClass().add("meridian-lockup-title");

        Label subtitleLabel = new Label(subtitle);
        subtitleLabel.getStyleClass().add("meridian-lockup-subtitle");
        subtitleLabel.setWrapText(true);

        VBox text = new VBox(2, titleLabel, subtitleLabel);
        text.setAlignment(Pos.CENTER_LEFT);

        getChildren().addAll(mark, text);
    }
}
