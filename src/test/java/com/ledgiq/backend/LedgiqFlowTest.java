/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend;

import com.ledgiq.backend.dto.MasterDtos.ItemRequest;
import com.ledgiq.backend.dto.MasterDtos.LedgerRequest;
import com.ledgiq.backend.dto.MasterDtos.LedgerView;
import com.ledgiq.backend.dto.ReportDtos.BalanceSheet;
import com.ledgiq.backend.dto.ReportDtos.GstSummary;
import com.ledgiq.backend.dto.ReportDtos.LedgerStatement;
import com.ledgiq.backend.dto.ReportDtos.Outstanding;
import com.ledgiq.backend.dto.ReportDtos.ProfitLoss;
import com.ledgiq.backend.dto.ReportDtos.StockSummary;
import com.ledgiq.backend.dto.ReportDtos.TrialBalance;
import com.ledgiq.backend.dto.VoucherDtos.LineRequest;
import com.ledgiq.backend.dto.VoucherDtos.VoucherRequest;
import com.ledgiq.backend.dto.VoucherDtos.VoucherView;
import com.ledgiq.backend.entity.AppUser;
import com.ledgiq.backend.entity.Brand;
import com.ledgiq.backend.entity.DrCr;
import com.ledgiq.backend.entity.Role;
import com.ledgiq.backend.entity.VoucherClass;
import com.ledgiq.backend.entity.VoucherStatus;
import com.ledgiq.backend.exception.ApiException;
import com.ledgiq.backend.repository.AppUserRepository;
import com.ledgiq.backend.repository.BrandRepository;
import com.ledgiq.backend.security.AuthUser;
import com.ledgiq.backend.service.AuthService;
import com.ledgiq.backend.service.MasterService;
import com.ledgiq.backend.service.MenuAccessService;
import com.ledgiq.backend.service.ReportService;
import com.ledgiq.backend.service.VoucherService;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The whole app on a real, throwaway PostgreSQL: Flyway makes the ledgiq schema from the scripts, Hibernate validates
 * the entities against it (the same start-up check as production), the bootstraps make the first company and owner,
 * and a month of business is posted and read back through every report. Never touches the live Supabase database.
 */
@SpringBootTest
@ActiveProfiles("test")
class LedgiqFlowTest {

    private static final EmbeddedPostgres PG;

    static {
        try {
            PG = EmbeddedPostgres.builder().start();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", () -> PG.getJdbcUrl("postgres", "postgres"));
        r.add("spring.datasource.username", () -> "postgres");
        r.add("spring.datasource.password", () -> "postgres");
    }

    @AfterAll
    static void stop() throws IOException {
        PG.close();
    }

    @Autowired BrandRepository brands;
    @Autowired AppUserRepository users;
    @Autowired AuthService auth;
    @Autowired MenuAccessService menuAccess;
    @Autowired MasterService masters;
    @Autowired VoucherService vouchers;
    @Autowired ReportService reports;
    @Autowired JdbcTemplate jdbc;

    private static BigDecimal d(String v) {
        return new BigDecimal(v);
    }

    @Test
    void schemaIsMadeByFlywayWithRowLevelSecurity() {
        Integer versions = jdbc.queryForObject("select count(*) from ledgiq.flyway_schema_history where success and version is not null", Integer.class);
        assertEquals(7, versions);
        Integer withoutRls = jdbc.queryForObject("""
                select count(*) from pg_class c join pg_namespace n on n.oid = c.relnamespace
                where n.nspname = 'ledgiq' and c.relkind = 'r' and not c.relrowsecurity""", Integer.class);
        assertEquals(0, withoutRls, "afterMigrate.sql switches RLS on for every table");
    }

    @Test
    void firstStartMakesTheOwnerWithATemporaryPin() {
        AppUser owner = users.findByUserIdIgnoreCase("owner").orElseThrow();
        assertEquals(Role.OWNER, owner.getRole());
        assertTrue(owner.isMustChangePin());
        assertThrows(ApiException.class, () -> auth.login("owner", "wrong"));
        assertNotNull(auth.login("owner", "Ldg@2026").token());
        assertTrue(menuAccess.hasAll(AuthUser.of(owner)));
        AuthUser billing = new AuthUser(999L, "billing-test", "Billing", Role.BILLING, null);
        assertTrue(menuAccess.can(billing, "VCH_SALES"));
        assertTrue(menuAccess.can(billing, "VCH_QUOTATION"));
        assertFalse(menuAccess.can(billing, "VCH_PURCHASE"));
        assertFalse(menuAccess.can(billing, "VCH_CANCEL"));
    }

    @Test
    void aMonthOfBusinessPostsAndEveryReportAgrees() {
        Brand brand = brands.findAll().getFirst();
        AuthUser me = AuthUser.of(users.findByUserIdIgnoreCase("owner").orElseThrow());
        Long debtors = group(brand, "Sundry Debtors");
        Long creditors = group(brand, "Sundry Creditors");
        Long banks = group(brand, "Bank Accounts");

        LedgerView local = masters.createLedger(me, brand, ledger("Kochi Traders", debtors, "32ABCDE1234F1Z5"));
        LedgerView outside = masters.createLedger(me, brand, ledger("Bengaluru Stores", debtors, "29ABCDE1234F1Z5"));
        LedgerView supplier = masters.createLedger(me, brand, ledger("Prime Supplies", creditors, null));
        LedgerView bank = masters.createLedger(me, brand, ledger("HDFC Bank", banks, null));
        assertEquals("PARTY", local.kind().name());
        assertEquals("BANK", bank.kind().name());
        Long unit = masters.units(brand).getFirst().getId();
        Long chair = masters.saveItem(me, brand, null, new ItemRequest("Office Chair", "CH-01", "9401", unit, d("18"),
                d("2500"), d("1500"), null, null, d("5"), false, null)).id();

        LocalDate day = LocalDate.of(2026, 5, 10);
        // nothing in stock yet: selling is refused
        ApiException noStock = assertThrows(ApiException.class, () -> vouchers.create(me, brand, sale(local.id(), chair, "2", "2500", day)));
        assertTrue(noStock.getMessage().contains("Not enough Office Chair"));

        // buy 10 at 1500 + 18% (same state)
        VoucherView purchase = vouchers.create(me, brand, new VoucherRequest(VoucherClass.PURCHASE, day.minusDays(5), supplier.id(), null,
                null, "INV-77", null, List.of(new LineRequest(chair, null, null, d("10"), d("1500"), null, null, null)), null));
        assertEquals(d("17700.00"), purchase.grandTotal());

        // sell 2 in Kerala (CGST + SGST) and 3 to Karnataka (IGST) with 10% off
        VoucherView s1 = vouchers.create(me, brand, sale(local.id(), chair, "2", "2500", day));
        assertEquals(d("450.00"), s1.cgstTotal());
        assertEquals(d("5900.00"), s1.grandTotal());
        // a rupee discount on the total, previewed (not saved): 5000 - 500 = 4500 taxable, GST on that
        VoucherView off = vouchers.preview(brand, new VoucherRequest(VoucherClass.SALES, day, local.id(), null, null, null, null,
                List.of(new LineRequest(chair, null, null, d("2"), d("2500"), null, null, null)), null, null, null, null, null, null,
                "AMT", d("500"), null));
        assertEquals(d("500.00"), off.billDiscount());
        assertEquals(d("4500.00"), off.taxableTotal());
        assertEquals(d("5310.00"), off.grandTotal());
        assertEquals(0, off.postings().stream().map(p -> p.debit() == null ? p.credit().negate() : p.debit())
                .reduce(BigDecimal.ZERO, BigDecimal::add).signum(), "the postings balance");
        assertEquals("SAL/1", s1.voucherNumber());
        VoucherView s2 = vouchers.create(me, brand, new VoucherRequest(VoucherClass.SALES, day, outside.id(), null, null, null, null,
                List.of(new LineRequest(chair, null, null, d("3"), d("2500"), d("10"), null, null)), null));
        assertTrue(s2.interState());
        assertEquals(d("1215.00"), s2.igstTotal());
        assertEquals(d("7965.00"), s2.grandTotal());
        assertEquals("SAL/2", s2.voucherNumber());

        // the Kerala customer pays 5900 into the bank
        vouchers.create(me, brand, new VoucherRequest(VoucherClass.RECEIPT, day.plusDays(2), null, null, null, "UTR123", null,
                List.of(new LineRequest(null, bank.id(), null, null, null, null, d("5900"), DrCr.DR),
                        new LineRequest(null, local.id(), null, null, null, null, d("5900"), DrCr.CR)), null));
        // unbalanced entries are refused
        assertThrows(ApiException.class, () -> vouchers.create(me, brand, new VoucherRequest(VoucherClass.JOURNAL, day, null, null, null,
                null, null, List.of(new LineRequest(null, bank.id(), null, null, null, null, d("10"), DrCr.DR),
                new LineRequest(null, local.id(), null, null, null, null, d("9"), DrCr.CR)), null)));

        // a quotation for more chairs than are in stock: worked out like an invoice, with its drawing and terms, but it
        // posts nothing and moves no stock (every report below is as if it were not there)
        String drawing = "{\"label\":\"W1\",\"productType\":\"WINDOW\",\"width\":1800,\"height\":1200}";
        VoucherView q = vouchers.create(me, brand, new VoucherRequest(VoucherClass.QUOTATION, day, local.id(), null, null, null, null,
                List.of(new LineRequest(chair, null, "Ergonomic", d("100"), d("2500"), null, null, null, drawing)), null,
                "Valid for 30 days"));
        assertEquals("QTN/1", q.voucherNumber());
        assertEquals(d("295000.00"), q.grandTotal());
        assertTrue(q.postings().isEmpty());
        assertEquals(drawing, q.lines().getFirst().design());
        assertEquals("Valid for 30 days", q.terms());

        // a quotation to someone who is not a customer yet, for an item that is not in the masters: kept as typed,
        // GST at the typed rate (Karnataka GSTIN, so IGST), still posting nothing
        VoucherView typed = vouchers.create(me, brand, new VoucherRequest(VoucherClass.QUOTATION, day, null, null, null, null, null,
                List.of(new LineRequest(null, null, null, d("2"), d("10000"), null, null, null, null, "Teak main door", "4418", "Nos", d("18"))),
                null, null, "Mr. Arun Kumar", "MG Road, Bengaluru", "29ABCDE1234F1Z5", "+91 90000 00000"));
        assertEquals("QTN/2", typed.voucherNumber());
        assertEquals("Mr. Arun Kumar", typed.partyName());
        assertEquals("+91 90000 00000", typed.partyPhone());
        assertTrue(typed.interState());
        assertEquals(d("3600.00"), typed.igstTotal());
        assertEquals(d("23600.00"), typed.grandTotal());
        assertEquals("Teak main door", typed.lines().getFirst().itemName());
        assertEquals("4418", typed.lines().getFirst().hsnSac());
        assertTrue(typed.postings().isEmpty());

        // a quotation line billed by area, with its own GST rate, its pieces and its costing
        String costing = "{\"rows\":[{\"item\":\"Frame\",\"qty\":6.6,\"unit\":\"m\",\"rate\":450}],\"marginPct\":25}";
        VoucherView byArea = vouchers.create(me, brand, new VoucherRequest(VoucherClass.QUOTATION, day, local.id(), null, null, null, null,
                List.of(new LineRequest(chair, null, null, d("46.5"), d("800"), d("10"), null, null, null, null, null, "Sqft", d("12"), d("2"), costing)),
                null));
        assertEquals("Sqft", byArea.lines().getFirst().unit());
        assertEquals(0, d("2").compareTo(byArea.lines().getFirst().pieces()));
        assertEquals(costing, byArea.lines().getFirst().costing());
        assertEquals(0, d("12").compareTo(byArea.lines().getFirst().gstRate()));
        assertEquals(d("33480.00"), byArea.taxableTotal());   // 46.5 x 800 less 10%
        assertEquals(d("4017.60"), byArea.taxTotal());        // 12%

        // one GST rate and a discount on the total for the whole quotation: 10% off 33480 + 2000, then 5% GST on every line
        VoucherView billed = vouchers.create(me, brand, new VoucherRequest(VoucherClass.QUOTATION, day, local.id(), null, null, null, null,
                List.of(new LineRequest(chair, null, null, d("46.5"), d("800"), d("10"), null, null, null, null, null, "Sqft", d("12"), d("2"), null),
                        new LineRequest(null, null, null, d("1"), d("2000"), null, null, null, null, "Fixing", null, "Lot", null)),
                null, null, null, null, null, null, "PCT", d("10"), d("5")));
        assertEquals(d("3548.00"), billed.billDiscount());
        assertEquals(d("31932.00"), billed.taxableTotal());
        assertEquals(d("1596.60"), billed.taxTotal());
        assertTrue(billed.lines().stream().allMatch(l -> l.gstRate().compareTo(d("5")) == 0));
        // an invoice still needs a customer ledger and items from the masters
        assertThrows(ApiException.class, () -> vouchers.create(me, brand, new VoucherRequest(VoucherClass.SALES, day, null, null, null, null, null,
                List.of(new LineRequest(chair, null, null, d("1"), d("2500"), null, null, null)), null, null, "Walk-in", null, null, null)));
        assertThrows(ApiException.class, () -> vouchers.create(me, brand, new VoucherRequest(VoucherClass.SALES, day, local.id(), null, null, null, null,
                List.of(new LineRequest(null, null, null, d("1"), d("100"), null, null, null, null, "Typed thing", null, null, d("18"))), null)));

        LocalDate end = LocalDate.of(2026, 5, 31);
        TrialBalance tb = reports.trialBalance(brand, end);
        assertEquals(0, tb.difference().signum(), "debits equal credits");

        ProfitLoss pl = reports.profitLoss(brand, LocalDate.of(2026, 4, 1), end);
        // sales 5000 + 6750 = 11750; purchases 15000; closing stock 5 x 1500 = 7500 -> profit 4250
        assertEquals(d("7500.00"), pl.closingStock());
        assertEquals(d("4250.00"), pl.netProfit());

        BalanceSheet bs = reports.balanceSheet(brand, end);
        assertEquals(0, bs.openingDifference().signum(), "assets equal liabilities");
        assertEquals(bs.totalAssets(), bs.totalLiabilities());

        StockSummary stock = reports.stockSummary(brand, LocalDate.of(2026, 4, 1), end);
        assertEquals(0, d("5").compareTo(stock.rows().getFirst().closingQty()));
        assertFalse(stock.rows().getFirst().belowReorder());

        Outstanding out = reports.outstanding(brand, end);
        assertEquals(d("7965.00"), out.totalReceivable());
        assertEquals(d("17700.00"), out.totalPayable());

        GstSummary gst = reports.gst(brand, LocalDate.of(2026, 5, 1), end);
        // output 450 + 450 + 1215 = 2115; input 1350 + 1350 = 2700 -> 585 carried as credit
        assertEquals(d("2115.00"), gst.outward().total());
        assertEquals(d("2700.00"), gst.inward().total());
        assertEquals(d("-585.00"), gst.payable().total());
        assertEquals("9401", gst.hsn().getFirst().hsnSac());

        LedgerStatement st = reports.ledgerStatement(brand, local.id(), LocalDate.of(2026, 4, 1), end);
        assertEquals(0, st.closing().signum(), "invoiced and paid");
        assertEquals("Sales and 2 more", st.rows().getFirst().particulars());

        // cancel the second sale: its postings and stock moves go, the number stays
        VoucherView cancelled = vouchers.cancel(me, brand, s2.id());
        assertEquals(VoucherStatus.CANCELLED, cancelled.status());
        assertEquals(0, reports.outstanding(brand, end).totalReceivable().signum());
        assertEquals(0, reports.trialBalance(brand, end).difference().signum());
        assertEquals(0, reports.balanceSheet(brand, end).openingDifference().signum());

        // a chair the customer returns comes back into stock at its cost (1500), not at the price it was sold for
        vouchers.create(me, brand, new VoucherRequest(VoucherClass.CREDIT_NOTE, day.plusDays(3), local.id(), null, null, null, null,
                List.of(new LineRequest(chair, null, null, d("1"), d("2500"), null, null, null)), null));
        StockSummary afterReturn = reports.stockSummary(brand, LocalDate.of(2026, 4, 1), end);
        assertEquals(0, d("9").compareTo(afterReturn.rows().getFirst().closingQty()));
        assertEquals(d("13500.00"), afterReturn.closingValue());
        assertEquals(0, reports.balanceSheet(brand, end).openingDifference().signum());
    }

    private Long group(Brand brand, String name) {
        return masters.groups(brand).stream().filter(g -> g.name().equals(name)).findFirst().orElseThrow().id();
    }

    private static LedgerRequest ledger(String name, Long group, String gstin) {
        return new LedgerRequest(name, null, group, null, null, null, gstin, null, null, null, null, null, null, null, null);
    }

    private static VoucherRequest sale(Long party, Long item, String qty, String rate, LocalDate day) {
        return new VoucherRequest(VoucherClass.SALES, day, party, null, null, null, null,
                List.of(new LineRequest(item, null, null, d(qty), d(rate), null, null, null)), null);
    }
}
