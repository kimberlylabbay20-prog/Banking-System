package com.kbank.ui.components;

/**
 * Central user-facing MERIDIAN brand identity.
 * <p>
 * Internal package, class, artifact, endpoint and account-number formats remain
 * unchanged. This class only prevents brand text from being scattered through
 * the presentation layer.
 */
public final class Brand {

    public static final String NAME = "MERIDIAN";
    public static final String SUBTITLE = "Banking Management System";
    public static final String CUSTOMER_PORTAL = "ONLINE BANKING";
    public static final String ADMIN_PORTAL = "ADMINISTRATION";
    public static final String TAGLINE = "Your financial direction, clearly managed.";

    public static final String LOGIN_TITLE = NAME + " - Sign In";
    public static final String REGISTER_TITLE = NAME + " - Create Account";
    public static final String CUSTOMER_TITLE = NAME + " - Online Banking";
    public static final String ADMIN_TITLE = NAME + " - Administration";

    private Brand() {
    }
}
