package com.kbank.ui.components;

import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;

/**
 * Consistent 24px outlined vector icon set for MERIDIAN.
 * <p>
 * Paths are original/simple geometric icon definitions rendered with JavaFX
 * {@link SVGPath}; no emoji, Unicode glyphs, remote assets or icon dependency.
 * Every icon uses the same 1.75 stroke weight and round joins.
 */
public enum Icon {
    DASHBOARD(
            "M4 13h6V4H4v9zm0 7h6v-4H4v4zm10 0h6v-9h-6v9zm0-16v4h6V4h-6z"),
    ACCOUNTS(
            "M3 7.5A2.5 2.5 0 0 1 5.5 5h13A2.5 2.5 0 0 1 21 7.5v9a2.5 2.5 0 0 1-2.5 2.5h-13A2.5 2.5 0 0 1 3 16.5v-9z",
            "M3 9h18M16 14h2"),
    TRANSACTIONS(
            "M6 3h12v18l-3-2-3 2-3-2-3 2V3z",
            "M9 8h6M9 12h6M9 16h4"),
    TRANSFER(
            "M4 8h14M14 4l4 4-4 4M20 16H6M10 12l-4 4 4 4"),
    PROFILE(
            "M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8z",
            "M4 21a8 8 0 0 1 16 0"),
    SETTINGS(
            "M12 15.5a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7z",
            "M19.4 15a1.7 1.7 0 0 0 .34 1.88l.06.06-2.83 2.83-.06-.06a1.7 1.7 0 0 0-1.88-.34 1.7 1.7 0 0 0-1.03 1.56V21h-4v-.08A1.7 1.7 0 0 0 8.94 19.4a1.7 1.7 0 0 0-1.88.34l-.06.06-2.83-2.83.06-.06A1.7 1.7 0 0 0 4.57 15 1.7 1.7 0 0 0 3 14H3v-4h.08A1.7 1.7 0 0 0 4.6 8.94a1.7 1.7 0 0 0-.34-1.88L4.2 7l2.83-2.83.06.06A1.7 1.7 0 0 0 9 4.57 1.7 1.7 0 0 0 10 3V3h4v.08a1.7 1.7 0 0 0 1.06 1.52 1.7 1.7 0 0 0 1.88-.34L17 4.2 19.8 7l-.06.06a1.7 1.7 0 0 0-.34 1.88A1.7 1.7 0 0 0 21 10h.08v4H21a1.7 1.7 0 0 0-1.6 1z"),
    SECURITY(
            "M12 3 4.5 6v5.5c0 4.7 3.2 8.1 7.5 9.5 4.3-1.4 7.5-4.8 7.5-9.5V6L12 3z",
            "m8.5 12 2.2 2.2 4.8-5"),
    LOGOUT(
            "M10 4H5a2 2 0 0 0-2 2v12a2 2 0 0 0 2 2h5",
            "M14 8l4 4-4 4M8 12h10"),
    NOTIFICATIONS(
            "M18 9a6 6 0 0 0-12 0c0 7-3 7-3 8.5h18C21 16 18 16 18 9z",
            "M10 21h4"),
    SEARCH(
            "M11 18a7 7 0 1 0 0-14 7 7 0 0 0 0 14z",
            "m16 16 5 5"),
    REFRESH(
            "M20 7v5h-5",
            "M19 12a7 7 0 1 0-2 5"),
    CHEVRON_LEFT("m15 18-6-6 6-6"),
    CHEVRON_RIGHT("m9 18 6-6-6-6"),
    ARROW_RIGHT("M5 12h14M14 7l5 5-5 5"),
    PLUS("M12 5v14M5 12h14"),
    WALLET(
            "M4 6.5A2.5 2.5 0 0 1 6.5 4H18v16H6a2 2 0 0 1-2-2V6.5z",
            "M4 8h14M15 12h6v5h-6a2.5 2.5 0 0 1 0-5z"),
    CARD(
            "M3 6a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6z",
            "M3 10h18M7 15h4"),
    INFO(
            "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18z",
            "M12 11v6M12 7.5v.5"),
    CHECK(
            "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18z",
            "m8 12 2.5 2.5L16 9"),
    LOCK(
            "M6 10V8a6 6 0 0 1 12 0v2",
            "M5 10h14v11H5V10zM12 14v4");

    private static final Color DEFAULT_COLOR = Color.web("#64748B");

    private final String[] paths;

    Icon(String... paths) {
        this.paths = paths;
    }

    /** Creates a scalable 18px icon for navigation and buttons. */
    public Node node() {
        return node(18, DEFAULT_COLOR);
    }

    /** Creates an icon with a fixed visual size and color. */
    public Node node(double size, Color color) {
        Group group = new Group();
        for (String path : paths) {
            SVGPath shape = new SVGPath();
            shape.setContent(path);
            shape.setFill(Color.TRANSPARENT);
            shape.setStroke(color == null ? DEFAULT_COLOR : color);
            shape.setStrokeWidth(1.75);
            shape.setStrokeLineCap(StrokeLineCap.ROUND);
            shape.setStrokeLineJoin(StrokeLineJoin.ROUND);
            group.getChildren().add(shape);
        }
        double scale = size / 24.0;
        group.setScaleX(scale);
        group.setScaleY(scale);
        group.getStyleClass().add("meridian-icon");
        group.setAccessibleText(name().toLowerCase().replace('_', ' '));
        return group;
    }
}
