package com.kbank.ui.components;

import javafx.scene.Node;

/**
 * Backward-compatible factory for the MERIDIAN logo used by existing screens.
 * <p>
 * The emblem is rendered as local JavaFX vector geometry, so it stays crisp at
 * all sizes and never depends on an external image or URL. The legacy raster
 * resource is intentionally left untouched in the backup/resource tree.
 */
public final class Logo {

    private Logo() {
    }

    public static Node login() {
        return new MeridianMark(104);
    }

    public static Node sidebar() {
        return new MeridianMark(54);
    }

    public static Node windowIcon() {
        return new MeridianMark(32);
    }
}
