package com.kbank.ui.components;

import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

/**
 * Title + subtitle block used at the top of every admin page.
 */
public final class PageHeader {

    private PageHeader() {
    }

    public static VBox create(String title, String subtitle) {
        Label titleLabel = new Label(title);
        titleLabel.getStyleClass().add("kb-page-title");
        titleLabel.setWrapText(true);

        Label subtitleLabel = new Label(subtitle);
        subtitleLabel.getStyleClass().add("kb-page-subtitle");
        subtitleLabel.setWrapText(true);

        VBox box = new VBox(4);
        box.getStyleClass().add("kb-page-header");
        box.getChildren().addAll(titleLabel, subtitleLabel);
        return box;
    }
}
