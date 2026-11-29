/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GstCalculatorTest {

    private static BigDecimal d(String v) {
        return new BigDecimal(v);
    }

    @Test
    void sameStateSplitsIntoCgstAndSgst() {
        // 3 x 1000 less 10% = 2700 taxable; 18% = 486 -> 243 + 243
        GstCalculator.Totals t = GstCalculator.totals(
                List.of(new GstCalculator.LineIn(d("3"), d("1000"), d("10"), d("18"))), false, true, true);
        assertEquals(d("2700.00"), t.taxable());
        assertEquals(d("243.00"), t.cgst());
        assertEquals(d("243.00"), t.sgst());
        assertEquals(d("0.00"), t.igst());
        assertEquals(d("3186.00"), t.grandTotal());
        assertEquals(d("0.00"), t.roundOff());
    }

    @Test
    void otherStateIsIgstAndRoundsToTheRupee() {
        // 1 x 99.99 at 12% = 11.9988 -> 12.00 IGST; 111.99 rounds to 112, round-off +0.01
        GstCalculator.Totals t = GstCalculator.totals(
                List.of(new GstCalculator.LineIn(d("1"), d("99.99"), null, d("12"))), true, true, true);
        assertEquals(d("12.00"), t.igst());
        assertEquals(d("0.00"), t.cgst());
        assertEquals(d("112.00"), t.grandTotal());
        assertEquals(d("0.01"), t.roundOff());
    }

    @Test
    void noGstWhenTheCompanyIsNotRegistered() {
        GstCalculator.Totals t = GstCalculator.totals(
                List.of(new GstCalculator.LineIn(d("2"), d("50.25"), null, d("18"))), false, false, false);
        assertEquals(d("100.50"), t.grandTotal());
        assertEquals(d("0.00"), t.tax());
    }

    @Test
    void amountInWordsUsesLakhsAndCrores() {
        assertEquals("Rupees One Lakh Twenty Three Thousand Four Hundred Fifty Six and Fifty Paise Only",
                Money.inWords(d("123456.50")));
        assertEquals("Rupees Forty Thousand Only", Money.inWords(d("40000")));
        assertEquals("Rupees Two Crore Only", Money.inWords(d("20000000")));
    }
}
