/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * The invoice arithmetic, in one place: line value after discount, GST split by place of supply, totals and round-off.
 * Same state as the company = CGST and SGST at half the rate each; another state = IGST at the full rate. Each tax is
 * worked out per line and rounded to paise.
 */
public final class GstCalculator {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal TWO_HUNDRED = BigDecimal.valueOf(200);

    private GstCalculator() {
    }

    public record LineIn(BigDecimal qty, BigDecimal rate, BigDecimal discountPct, BigDecimal gstRate) {
    }

    public record LineOut(BigDecimal taxable, BigDecimal cgst, BigDecimal sgst, BigDecimal igst) {

        public BigDecimal tax() {
            return cgst.add(sgst).add(igst);
        }
    }

    public record Totals(List<LineOut> lines, BigDecimal taxable, BigDecimal cgst, BigDecimal sgst, BigDecimal igst,
                         BigDecimal tax, BigDecimal roundOff, BigDecimal grandTotal) {
    }

    public static LineOut line(LineIn in, boolean interState, boolean gstOn) {
        return taxed(beforeBillDiscount(in), in.gstRate(), interState, gstOn);
    }

    /** A line's taxable value after its own discount. */
    public static BigDecimal beforeBillDiscount(LineIn in) {
        BigDecimal gross = Money.orZero(in.qty()).multiply(Money.orZero(in.rate()));
        BigDecimal disc = Money.orZero(in.discountPct());
        return Money.round(gross.subtract(gross.multiply(disc).divide(HUNDRED, 6, RoundingMode.HALF_UP)));
    }

    /** The GST on a taxable value. */
    private static LineOut taxed(BigDecimal taxable, BigDecimal gstRate, boolean interState, boolean gstOn) {
        BigDecimal rate = gstOn ? Money.orZero(gstRate) : BigDecimal.ZERO;
        if (interState) {
            return new LineOut(taxable, BigDecimal.ZERO.setScale(2), BigDecimal.ZERO.setScale(2),
                    Money.round(taxable.multiply(rate).divide(HUNDRED, 6, RoundingMode.HALF_UP)));
        }
        BigDecimal half = Money.round(taxable.multiply(rate).divide(TWO_HUNDRED, 6, RoundingMode.HALF_UP));
        return new LineOut(taxable, half, half, BigDecimal.ZERO.setScale(2));
    }

    public static Totals totals(List<LineIn> lines, boolean interState, boolean gstOn, boolean roundOff) {
        return totals(lines, BigDecimal.ZERO, interState, gstOn, roundOff);
    }

    /**
     * The totals with a discount on the whole bill (in rupees, at most the lines' value): it is shared over the lines in
     * proportion to their taxable value, the last line taking the paise left over, and each line's GST is on what is left.
     */
    public static Totals totals(List<LineIn> lines, BigDecimal billDiscount, boolean interState, boolean gstOn, boolean roundOff) {
        List<BigDecimal> base = lines.stream().map(GstCalculator::beforeBillDiscount).toList();
        BigDecimal all = sum(base);
        BigDecimal discount = Money.round(Money.orZero(billDiscount).max(BigDecimal.ZERO).min(all.max(BigDecimal.ZERO)));
        List<LineOut> out = new java.util.ArrayList<>();
        BigDecimal left = discount;
        for (int i = 0; i < lines.size(); i++) {
            BigDecimal share = i == lines.size() - 1 || all.signum() == 0 ? left
                    : Money.round(discount.multiply(base.get(i)).divide(all, 6, RoundingMode.HALF_UP)).min(left);
            left = left.subtract(share);
            out.add(taxed(base.get(i).subtract(share), lines.get(i).gstRate(), interState, gstOn));
        }
        BigDecimal taxable = sum(out.stream().map(LineOut::taxable).toList());
        BigDecimal cgst = sum(out.stream().map(LineOut::cgst).toList());
        BigDecimal sgst = sum(out.stream().map(LineOut::sgst).toList());
        BigDecimal igst = sum(out.stream().map(LineOut::igst).toList());
        BigDecimal tax = cgst.add(sgst).add(igst);
        BigDecimal gross = taxable.add(tax);
        BigDecimal grand = roundOff ? gross.setScale(0, RoundingMode.HALF_UP).setScale(2) : gross;
        return new Totals(out, taxable, cgst, sgst, igst, tax, grand.subtract(gross), grand);
    }

    private static BigDecimal sum(List<BigDecimal> values) {
        return values.stream().reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
    }
}
