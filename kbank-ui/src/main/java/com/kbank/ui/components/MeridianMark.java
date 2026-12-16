package com.kbank.ui.components;

import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Polyline;
import javafx.scene.shape.SVGPath;

/**
 * Original MERIDIAN emblem: a symmetrical M within a directional compass
 * hexagon. Drawn in a 96-unit design space and scaled as a single vector, so
 * it remains crisp at sidebar, login and application-icon sizes.
 */
public final class MeridianMark extends StackPane {

    private static final Color BURGUNDY = Color.web("#641821");
    private static final Color GOLD = Color.web("#D89B32");
    private static final Color RED = Color.web("#A61B24");
    private static final Color IVORY = Color.web("#FFF9EF");

    public MeridianMark(double size) {
        double safeSize = Math.max(16, size);
        Region canvas = new Region();
        canvas.setMinSize(safeSize, safeSize);
        canvas.setPrefSize(safeSize, safeSize);
        canvas.setMaxSize(safeSize, safeSize);

        Group artwork = artwork();
        double scale = safeSize / 96.0;
        artwork.setScaleX(scale);
        artwork.setScaleY(scale);

        StackPane.setAlignment(artwork, Pos.CENTER);
        getChildren().addAll(canvas, artwork);
        getStyleClass().add("meridian-mark");
        setAccessibleText("MERIDIAN emblem");
    }

    private static Group artwork() {
        Polygon shield = new Polygon(
                48, 4, 84, 25, 84, 71, 48, 92, 12, 71, 12, 25);
        shield.setFill(BURGUNDY);
        shield.setStroke(GOLD);
        shield.setStrokeWidth(2);

        Polygon inner = new Polygon(
                48, 10, 78, 28, 78, 68, 48, 86, 18, 68, 18, 28);
        inner.setFill(Color.TRANSPARENT);
        inner.setStroke(RED);
        inner.setStrokeWidth(1.5);

        Line meridian = new Line(48, 14, 48, 82);
        meridian.setStroke(GOLD);
        meridian.setStrokeWidth(1.5);
        meridian.setOpacity(0.8);

        SVGPath north = new SVGPath();
        north.setContent("M48 9 53 17 48 25 43 17Z");
        north.setFill(GOLD);

        Polyline m = new Polyline(28, 67, 28, 32, 48, 53, 68, 32, 68, 67);
        m.setFill(Color.TRANSPARENT);
        m.setStroke(IVORY);
        m.setStrokeWidth(6);
        m.setStrokeLineCap(javafx.scene.shape.StrokeLineCap.SQUARE);
        m.setStrokeLineJoin(javafx.scene.shape.StrokeLineJoin.MITER);

        Circle south = new Circle(48, 82, 2.5, GOLD);
        return new Group(shield, inner, meridian, north, m, south);
    }
}
