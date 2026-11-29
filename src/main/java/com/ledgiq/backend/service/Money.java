/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Money to paise (2 places, half up), quantities to 3 places, and amounts in words for invoices (Indian system). */
public final class Money {

    private Money() {
    }

    public static BigDecimal round(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal qty(BigDecimal v) {
        return v.setScale(3, RoundingMode.HALF_UP);
    }

    public static BigDecimal orZero(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    /** A number from a query result (BigDecimal, Long, Double or null). */
    public static BigDecimal n(Object v) {
        if (v == null) return BigDecimal.ZERO;
        if (v instanceof BigDecimal b) return b;
        if (v instanceof Number num) return new BigDecimal(num.toString());
        return new BigDecimal(v.toString());
    }

    private static final String[] ONES = {"", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten",
            "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen", "Seventeen", "Eighteen", "Nineteen"};
    private static final String[] TENS = {"", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety"};

    /** e.g. 12345.50 = "Rupees Twelve Thousand Three Hundred Forty Five and Fifty Paise Only". */
    public static String inWords(BigDecimal amount) {
        BigDecimal v = round(amount.abs());
        long rupees = v.longValue();
        int paise = v.remainder(BigDecimal.ONE).movePointRight(2).intValue();
        StringBuilder s = new StringBuilder("Rupees ").append(rupees == 0 ? "Zero" : words(rupees).trim());
        if (paise > 0) s.append(" and ").append(words(paise).trim()).append(" Paise");
        return s.append(" Only").toString();
    }

    private static String words(long n) {
        if (n == 0) return "";
        if (n < 20) return ONES[(int) n] + " ";
        if (n < 100) return TENS[(int) (n / 10)] + " " + (n % 10 == 0 ? "" : ONES[(int) (n % 10)] + " ");
        if (n < 1000) return ONES[(int) (n / 100)] + " Hundred " + words(n % 100);
        if (n < 100000) return words(n / 1000) + "Thousand " + words(n % 1000);
        if (n < 10000000) return words(n / 100000) + "Lakh " + words(n % 100000);
        return words(n / 10000000) + "Crore " + words(n % 10000000);
    }
}
