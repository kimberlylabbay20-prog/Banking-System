package com.kbank.ui.util;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Display formatting helpers. Kept free of JavaFX so it stays trivially
 * testable.
 */
public final class Formatters {

    private static final DecimalFormat MONEY = new DecimalFormat("#,##0.00");
    private static final DecimalFormat MONEY_SIGNED = new DecimalFormat("+#,##0.00;-#,##0.00");
    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private Formatters() {
    }

    public static String money(BigDecimal value) {
        return MONEY.format(value == null ? BigDecimal.ZERO : value);
    }

    public static String signedMoney(BigDecimal value) {
        return MONEY_SIGNED.format(value == null ? BigDecimal.ZERO : value);
    }

    public static String date(OffsetDateTime value) {
        if (value == null) {
            return "—";
        }
        return DATE_TIME.format(value.atZoneSameInstant(ZoneId.systemDefault()));
    }

    public static String nullable(String value) {
        return value == null || value.isBlank() ? "—" : value;
    }
}