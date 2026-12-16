package com.kbank.ui.components;

import java.net.URL;

/**
 * Locates the shared stylesheet so every scene, dialog and control uses one
 * consistent look.
 */
public final class Styles {

    public static final String RESOURCE_PATH = "/styles/kbank.css";

    private Styles() {
    }

    public static String stylesheet() {
        URL url = Styles.class.getResource(RESOURCE_PATH);
        if (url == null) {
            throw new IllegalStateException("Missing stylesheet resource " + RESOURCE_PATH);
        }
        return url.toExternalForm();
    }
}