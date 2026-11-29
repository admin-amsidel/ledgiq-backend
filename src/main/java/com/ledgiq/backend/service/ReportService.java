/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.service;

import com.ledgiq.backend.dto.ReportDtos.AmountLine;
import com.ledgiq.backend.dto.ReportDtos.BalanceSheet;
import com.ledgiq.backend.dto.ReportDtos.Dashboard;
import com.ledgiq.backend.dto.ReportDtos.GstHead;
import com.ledgiq.backend.dto.ReportDtos.GstSummary;
import com.ledgiq.backend.dto.ReportDtos.HsnRow;
import com.ledgiq.backend.dto.ReportDtos.LedgerStatement;
import com.ledgiq.backend.dto.ReportDtos.MonthAmount;
import com.ledgiq.backend.dto.ReportDtos.Outstanding;
import com.ledgiq.backend.dto.ReportDtos.PartyBalance;
import com.ledgiq.backend.dto.ReportDtos.ProfitLoss;
import com.ledgiq.backend.dto.ReportDtos.Section;
import com.ledgiq.backend.dto.ReportDtos.StatementRow;
import com.ledgiq.backend.dto.ReportDtos.StockRow;
import com.ledgiq.backend.dto.ReportDtos.StockSummary;
import com.ledgiq.backend.dto.ReportDtos.TbRow;
import com.ledgiq.backend.dto.ReportDtos.TopItem;
import com.ledgiq.backend.dto.ReportDtos.TrialBalance;
import com.ledgiq.backend.dto.VoucherDtos.VoucherSummary;
import com.ledgiq.backend.entity.AccountGroup;
import com.ledgiq.backend.entity.Brand;
import com.ledgiq.backend.entity.GroupNature;
import com.ledgiq.backend.entity.Ledger;
import com.ledgiq.backend.entity.LedgerKind;
import com.ledgiq.backend.entity.Posting;
import com.ledgiq.backend.entity.StockItem;
import com.ledgiq.backend.entity.Unit;
import com.ledgiq.backend.entity.Voucher;
import com.ledgiq.backend.entity.VoucherClass;
import com.ledgiq.backend.entity.VoucherStatus;
import com.ledgiq.backend.repository.LedgerRepository;
import com.ledgiq.backend.repository.PostingRepository;
import com.ledgiq.backend.repository.StockItemRepository;
import com.ledgiq.backend.repository.StockMoveRepository;
import com.ledgiq.backend.repository.UnitRepository;
import com.ledgiq.backend.repository.VoucherLineRepository;
import com.ledgiq.backend.repository.VoucherRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Every report, read from the postings and stock moves the posting engine made. Stock is valued at weighted average
 * cost. Opening balances of income and expense ledgers count in a period that starts on or before the books-from date.
 */
@Service
@RequiredArgsConstructor
public class ReportService {

    /** Before any company's books: "since the beginning". */
    static final LocalDate EPOCH = LocalDate.of(1900, 1, 1);
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);
    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");

    private final MasterService masters;
    private final LedgerRepository ledgers;
    private final PostingRepository postings;
    private final StockMoveRepository stockMoves;
    private final StockItemRepository items;
    private final UnitRepository units;
    private final VoucherRepository vouchers;
    private final VoucherLineRepository voucherLines;
    private final VoucherService voucherService;

    // ------------------------------------------------------------------ trial balance

    @Transactional(readOnly = true)
    public TrialBalance trialBalance(Brand brand, LocalDate asOf) {
        GroupTree tree = masters.tree(brand.getId());
        Map<Long, BigDecimal> moved = sums(postings.totalsTo(brand.getId(), asOf));
        List<TbRow> rows = new ArrayList<>();
        BigDecimal dr = ZERO;
        BigDecimal cr = ZERO;
        for (Ledger l : ledgers.findByBrandIdOrderByNameAsc(brand.getId())) {
            BigDecimal bal = l.getOpeningBalance().add(moved.getOrDefault(l.getId(), BigDecimal.ZERO));
            if (bal.signum() == 0) continue;
            AccountGroup g = tree.get(l.getGroupId());
            AccountGroup p = tree.primaryOf(l.getGroupId());
            BigDecimal debit = bal.signum() > 0 ? bal : null;
            BigDecimal credit = bal.signum() < 0 ? bal.negate() : null;
            rows.add(new TbRow(l.getId(), l.getName(), g.getId(), g.getName(), p.getName(), p.getNature().name(), debit, credit));
            if (debit != null) dr = dr.add(debit); else cr = cr.add(credit);
        }
        // the items' opening stock is not in any ledger: it is listed under Current Assets so the totals agree
        BigDecimal openingStock = brand.isInventoryEnabled() ? stockValue(brand, EPOCH.minusDays(1)) : ZERO;
        if (openingStock.signum() != 0) {
            AccountGroup stockGroup = tree.all().stream().filter(g -> g.getName().equals("Stock-in-Hand")).findFirst().orElse(null);
            AccountGroup current = stockGroup == null ? null : tree.primaryOf(stockGroup.getId());
            rows.add(new TbRow(null, "Opening stock", stockGroup == null ? null : stockGroup.getId(), "Stock-in-Hand",
                    current == null ? "Current Assets" : current.getName(), GroupNature.ASSET.name(), openingStock, null));
            dr = dr.add(openingStock);
        }
        Map<String, Integer> order = new HashMap<>();
        tree.all().forEach(g -> order.putIfAbsent(g.getName(), g.getSortOrder()));
        rows.sort(Comparator.comparing((TbRow r) -> order.getOrDefault(r.primaryName(), 0)).thenComparing(TbRow::ledgerName));
        return new TrialBalance(asOf, rows, dr, cr, dr.subtract(cr));
    }

    // ------------------------------------------------------------------ profit and loss

    @Transactional(readOnly = true)
    public ProfitLoss profitLoss(Brand brand, LocalDate from, LocalDate to) {
        GroupTree tree = masters.tree(brand.getId());
        boolean withOpening = brand.getBooksFrom() == null || !from.isAfter(brand.getBooksFrom());
        Map<Long, BigDecimal> moved = sums(postings.totalsBetween(brand.getId(), from, to));
        List<Ledger> all = ledgers.findByBrandIdOrderByNameAsc(brand.getId());
        Map<Long, BigDecimal> amount = new HashMap<>();
        for (Ledger l : all) {
            BigDecimal v = moved.getOrDefault(l.getId(), BigDecimal.ZERO);
            if (withOpening) v = v.add(l.getOpeningBalance());
            amount.put(l.getId(), v);
        }
        BigDecimal openingStock = brand.isInventoryEnabled() ? stockValue(brand, from.minusDays(1)) : ZERO;
        BigDecimal closingStock = brand.isInventoryEnabled() ? stockValue(brand, to) : ZERO;
        List<Section> tradingDr = sections(tree, all, amount, g -> g.getNature() == GroupNature.EXPENSE && g.isAffectsGrossProfit(), false);
        List<Section> tradingCr = sections(tree, all, amount, g -> g.getNature() == GroupNature.INCOME && g.isAffectsGrossProfit(), true);
        List<Section> indExp = sections(tree, all, amount, g -> g.getNature() == GroupNature.EXPENSE && !g.isAffectsGrossProfit(), false);
        List<Section> indInc = sections(tree, all, amount, g -> g.getNature() == GroupNature.INCOME && !g.isAffectsGrossProfit(), true);
        BigDecimal gross = total(tradingCr).add(closingStock).subtract(total(tradingDr)).subtract(openingStock);
        BigDecimal net = gross.add(total(indInc)).subtract(total(indExp));
        return new ProfitLoss(from, to, openingStock, closingStock, tradingDr, tradingCr, gross, indExp, indInc, net,
                total(tradingCr).add(total(indInc)), total(tradingDr).add(total(indExp)));
    }

    // ------------------------------------------------------------------ balance sheet

    @Transactional(readOnly = true)
    public BalanceSheet balanceSheet(Brand brand, LocalDate asOf) {
        GroupTree tree = masters.tree(brand.getId());
        Map<Long, BigDecimal> moved = sums(postings.totalsTo(brand.getId(), asOf));
        List<Ledger> all = ledgers.findByBrandIdOrderByNameAsc(brand.getId());
        Map<Long, BigDecimal> bal = new HashMap<>();
        all.forEach(l -> bal.put(l.getId(), l.getOpeningBalance().add(moved.getOrDefault(l.getId(), BigDecimal.ZERO))));
        List<Section> liabilities = sections(tree, all, bal, g -> g.getNature() == GroupNature.LIABILITY, true);
        List<Section> assets = sections(tree, all, bal, g -> g.getNature() == GroupNature.ASSET, false);
        BigDecimal profit = profitLoss(brand, EPOCH, asOf).netProfit();
        BigDecimal closingStock = brand.isInventoryEnabled() ? stockValue(brand, asOf) : ZERO;
        BigDecimal totalLiab = total(liabilities).add(profit);
        BigDecimal totalAssets = total(assets).add(closingStock);
        return new BalanceSheet(asOf, liabilities, assets, profit, closingStock, totalLiab, totalAssets, totalAssets.subtract(totalLiab));
    }

    /**
     * One section per primary group that passes the filter, with every ledger in it (sub-groups included) that has an
     * amount. credit = the section is shown with credits positive (incomes, liabilities).
     */
    private static List<Section> sections(GroupTree tree, List<Ledger> all, Map<Long, BigDecimal> amount,
                                          Predicate<AccountGroup> which, boolean credit) {
        List<Section> out = new ArrayList<>();
        for (AccountGroup primary : tree.all()) {
            if (!primary.isPrimaryGroup() || !which.test(primary)) continue;
            List<AmountLine> lines = new ArrayList<>();
            BigDecimal sum = ZERO;
            for (Ledger l : all) {
                AccountGroup p = tree.primaryOf(l.getGroupId());
                if (p == null || !p.getId().equals(primary.getId())) continue;
                BigDecimal v = amount.getOrDefault(l.getId(), BigDecimal.ZERO);
                if (credit) v = v.negate();
                if (v.signum() == 0) continue;
                lines.add(new AmountLine(l.getId(), l.getName(), v));
                sum = sum.add(v);
            }
            if (!lines.isEmpty()) out.add(new Section(primary.getName(), sum, lines));
        }
        return out;
    }

    private static BigDecimal total(List<Section> sections) {
        return sections.stream().map(Section::total).reduce(ZERO, BigDecimal::add);
    }

    // ------------------------------------------------------------------ ledger statement

    @Transactional(readOnly = true)
    public LedgerStatement ledgerStatement(Brand brand, Long ledgerId, LocalDate from, LocalDate to) {
        Ledger ledger = masters.ledger(brand, ledgerId);
        GroupTree tree = masters.tree(brand.getId());
        BigDecimal opening = ledger.getOpeningBalance().add(postings.totalBefore(brand.getId(), ledgerId, from));
        List<Posting> mine = postings.forLedger(brand.getId(), ledgerId, from, to);
        List<Long> voucherIds = mine.stream().map(Posting::getVoucherId).distinct().toList();
        Map<Long, Voucher> vById = vouchers.findAllById(voucherIds).stream().collect(Collectors.toMap(Voucher::getId, v -> v));
        Map<Long, List<Posting>> byVoucher = postings.findByVoucherIdIn(voucherIds).stream()
                .collect(Collectors.groupingBy(Posting::getVoucherId));
        Map<Long, String> names = new HashMap<>();
        ledgers.findByBrandIdOrderByNameAsc(brand.getId()).forEach(l -> names.put(l.getId(), l.getName()));
        List<StatementRow> rows = new ArrayList<>();
        BigDecimal running = opening;
        BigDecimal dr = ZERO;
        BigDecimal cr = ZERO;
        for (Posting p : mine) {
            Voucher v = vById.get(p.getVoucherId());
            // the other side: ledgers posted the opposite way in the same voucher, largest first
            List<Posting> others = byVoucher.getOrDefault(p.getVoucherId(), List.of()).stream()
                    .filter(o -> !o.getLedgerId().equals(ledgerId) && o.getAmount().signum() == -p.getAmount().signum())
                    .sorted(Comparator.comparing((Posting o) -> o.getAmount().abs()).reversed()).toList();
            String particulars = others.isEmpty() ? "" : names.get(others.get(0).getLedgerId())
                    + (others.size() > 1 ? " and " + (others.size() - 1) + " more" : "");
            running = running.add(p.getAmount());
            BigDecimal debit = p.getAmount().signum() > 0 ? p.getAmount() : null;
            BigDecimal credit = p.getAmount().signum() < 0 ? p.getAmount().negate() : null;
            if (debit != null) dr = dr.add(debit); else cr = cr.add(credit);
            rows.add(new StatementRow(p.getPostingDate(), p.getVoucherId(), v == null ? null : v.getVoucherClass(),
                    v == null ? null : v.getVoucherNumber(), particulars, v == null ? null : v.getNarration(), debit, credit, running));
        }
        AccountGroup g = tree.get(ledger.getGroupId());
        return new LedgerStatement(ledgerId, ledger.getName(), g == null ? null : g.getName(), from, to, opening, rows, dr, cr, running);
    }

    // ------------------------------------------------------------------ stock

    private record Valued(BigDecimal qty, BigDecimal rate, BigDecimal value) {
    }

    /** Each goods item's quantity, weighted average rate and value on a date. */
    private Map<Long, Valued> valuation(Brand brand, LocalDate on, List<StockItem> goods) {
        Map<Long, Object[]> moves = new HashMap<>();
        for (Object[] r : stockMoves.totalsBefore(brand.getId(), on.plusDays(1))) moves.put((Long) r[0], r);
        Map<Long, Valued> out = new HashMap<>();
        for (StockItem i : goods) {
            Object[] m = moves.get(i.getId());
            BigDecimal in = m == null ? BigDecimal.ZERO : Money.n(m[1]);
            BigDecimal outQty = m == null ? BigDecimal.ZERO : Money.n(m[2]);
            BigDecimal valueIn = m == null ? BigDecimal.ZERO : Money.n(m[3]);
            BigDecimal costQty = i.getOpeningQty().add(in);
            BigDecimal cost = i.getOpeningQty().multiply(i.getOpeningRate()).add(valueIn);
            BigDecimal rate = costQty.signum() > 0 ? cost.divide(costQty, 2, RoundingMode.HALF_UP)
                    : (i.getOpeningRate().signum() > 0 ? i.getOpeningRate() : i.getPurchasePrice());
            BigDecimal qty = i.getOpeningQty().add(in).subtract(outQty);
            out.put(i.getId(), new Valued(qty, rate, Money.round(qty.multiply(rate))));
        }
        return out;
    }

    private List<StockItem> goods(Brand brand) {
        return items.findByBrandIdOrderByNameAsc(brand.getId()).stream().filter(i -> !i.isService()).toList();
    }

    BigDecimal stockValue(Brand brand, LocalDate on) {
        if (on.isBefore(EPOCH)) {
            return goods(brand).stream().map(i -> Money.round(i.getOpeningQty().multiply(i.getOpeningRate()))).reduce(ZERO, BigDecimal::add);
        }
        return valuation(brand, on, goods(brand)).values().stream().map(Valued::value).reduce(ZERO, BigDecimal::add);
    }

    @Transactional(readOnly = true)
    public StockSummary stockSummary(Brand brand, LocalDate from, LocalDate to) {
        List<StockItem> goods = goods(brand);
        Map<Long, Unit> unitById = new HashMap<>();
        units.findByBrandIdOrderBySymbolAsc(brand.getId()).forEach(u -> unitById.put(u.getId(), u));
        Map<Long, Valued> open = valuation(brand, from.minusDays(1), goods);
        Map<Long, Valued> close = valuation(brand, to, goods);
        Map<Long, Object[]> period = new HashMap<>();
        for (Object[] r : stockMoves.totalsBetween(brand.getId(), from, to)) period.put((Long) r[0], r);
        List<StockRow> rows = new ArrayList<>();
        BigDecimal ov = ZERO;
        BigDecimal cv = ZERO;
        for (StockItem i : goods) {
            Valued o = open.get(i.getId());
            Valued c = close.get(i.getId());
            Object[] p = period.get(i.getId());
            BigDecimal inQ = p == null ? BigDecimal.ZERO : Money.n(p[1]);
            BigDecimal outQ = p == null ? BigDecimal.ZERO : Money.n(p[2]);
            BigDecimal inV = p == null ? ZERO : Money.round(Money.n(p[3]));
            boolean low = i.getReorderLevel() != null && c.qty().compareTo(i.getReorderLevel()) < 0;
            Unit u = unitById.get(i.getUnitId());
            rows.add(new StockRow(i.getId(), i.getName(), u == null ? null : u.getSymbol(), o.qty(), o.value(), inQ, inV, outQ,
                    c.qty(), c.rate(), c.value(), low));
            ov = ov.add(o.value());
            cv = cv.add(c.value());
        }
        return new StockSummary(from, to, rows, ov, cv);
    }

    // ------------------------------------------------------------------ outstanding

    @Transactional(readOnly = true)
    public Outstanding outstanding(Brand brand, LocalDate asOf) {
        GroupTree tree = masters.tree(brand.getId());
        Map<Long, BigDecimal> moved = sums(postings.totalsTo(brand.getId(), asOf));
        Map<Long, LocalDate> last = new HashMap<>();
        for (Object[] r : postings.lastDates(brand.getId(), asOf)) last.put((Long) r[0], (LocalDate) r[1]);
        List<PartyBalance> receivables = new ArrayList<>();
        List<PartyBalance> payables = new ArrayList<>();
        for (Ledger l : ledgers.findByBrandIdOrderByNameAsc(brand.getId())) {
            BigDecimal bal = l.getOpeningBalance().add(moved.getOrDefault(l.getId(), BigDecimal.ZERO));
            if (bal.signum() == 0) continue;
            if (tree.isUnder(l.getGroupId(), CompanySetupService.SUNDRY_DEBTORS)) {
                receivables.add(party(l, bal, last.get(l.getId())));
            } else if (tree.isUnder(l.getGroupId(), CompanySetupService.SUNDRY_CREDITORS)) {
                payables.add(party(l, bal.negate(), last.get(l.getId())));
            }
        }
        receivables.sort(Comparator.comparing(PartyBalance::balance).reversed());
        payables.sort(Comparator.comparing(PartyBalance::balance).reversed());
        return new Outstanding(asOf, receivables, receivables.stream().map(PartyBalance::balance).reduce(ZERO, BigDecimal::add),
                payables, payables.stream().map(PartyBalance::balance).reduce(ZERO, BigDecimal::add));
    }

    private static PartyBalance party(Ledger l, BigDecimal balance, LocalDate lastEntry) {
        boolean over = l.getCreditLimit() != null && l.getCreditLimit().signum() > 0 && balance.compareTo(l.getCreditLimit()) > 0;
        return new PartyBalance(l.getId(), l.getName(), l.getPhone(), l.getEmail(), l.getGstin(), balance, l.getCreditDays(),
                lastEntry, l.getCreditLimit(), over);
    }

    // ------------------------------------------------------------------ GST

    @Transactional(readOnly = true)
    public GstSummary gst(Brand brand, LocalDate from, LocalDate to) {
        Map<VoucherClass, BigDecimal[]> byClass = new HashMap<>();
        for (Object[] r : voucherLines.gstByClass(brand.getId(), from, to)) {
            byClass.put((VoucherClass) r[0], new BigDecimal[]{Money.n(r[1]), Money.n(r[2]), Money.n(r[3]), Money.n(r[4])});
        }
        GstHead outward = head(byClass.get(VoucherClass.SALES), byClass.get(VoucherClass.CREDIT_NOTE));
        GstHead inward = head(byClass.get(VoucherClass.PURCHASE), byClass.get(VoucherClass.DEBIT_NOTE));
        GstHead payable = new GstHead(outward.taxable(), outward.cgst().subtract(inward.cgst()), outward.sgst().subtract(inward.sgst()),
                outward.igst().subtract(inward.igst()), outward.total().subtract(inward.total()));

        Map<Long, StockItem> itemById = new HashMap<>();
        items.findByBrandIdOrderByNameAsc(brand.getId()).forEach(i -> itemById.put(i.getId(), i));
        Map<Long, Unit> unitById = new HashMap<>();
        units.findByBrandIdOrderBySymbolAsc(brand.getId()).forEach(u -> unitById.put(u.getId(), u));
        Map<String, BigDecimal[]> hsn = new LinkedHashMap<>();
        Map<String, String[]> hsnInfo = new HashMap<>();
        for (Object[] r : voucherLines.hsnRows(brand.getId(), from, to)) {
            VoucherClass c = (VoucherClass) r[0];
            if (c != VoucherClass.SALES && c != VoucherClass.CREDIT_NOTE) continue;
            BigDecimal sign = c == VoucherClass.SALES ? BigDecimal.ONE : BigDecimal.ONE.negate();
            StockItem item = itemById.get((Long) r[1]);
            Unit unit = item == null ? null : unitById.get(item.getUnitId());
            String code = item == null || item.getHsnSac() == null ? "-" : item.getHsnSac();
            BigDecimal rate = Money.n(r[2]);
            String key = code + "|" + rate.stripTrailingZeros().toPlainString() + "|" + (unit == null ? "" : unit.getSymbol());
            BigDecimal[] acc = hsn.computeIfAbsent(key, k -> new BigDecimal[]{BigDecimal.ZERO, ZERO, ZERO, ZERO, ZERO});
            for (int i = 0; i < 5; i++) acc[i] = acc[i].add(Money.n(r[3 + i]).multiply(sign));
            hsnInfo.putIfAbsent(key, new String[]{code, item == null ? "" : item.getName(), unit == null ? null : unit.getSymbol(), rate.toPlainString()});
        }
        List<HsnRow> rows = hsn.entrySet().stream().map(e -> {
            String[] info = hsnInfo.get(e.getKey());
            BigDecimal[] a = e.getValue();
            return new HsnRow(info[0], info[1], info[2], new BigDecimal(info[3]), a[0], a[1], a[2], a[3], a[4]);
        }).sorted(Comparator.comparing(HsnRow::hsnSac)).toList();
        return new GstSummary(from, to, outward, inward, payable, rows);
    }

    private static GstHead head(BigDecimal[] plus, BigDecimal[] minus) {
        BigDecimal[] v = {ZERO, ZERO, ZERO, ZERO};
        for (int i = 0; i < 4; i++) {
            if (plus != null) v[i] = v[i].add(plus[i]);
            if (minus != null) v[i] = v[i].subtract(minus[i]);
        }
        return new GstHead(v[0], v[1], v[2], v[3], v[1].add(v[2]).add(v[3]));
    }

    // ------------------------------------------------------------------ dashboard

    @Transactional(readOnly = true)
    public Dashboard dashboard(Brand brand) {
        LocalDate today = LocalDate.now(INDIA);
        LocalDate fyFrom = fyStart(brand, today);
        List<Voucher> trade = vouchers.findByBrandIdAndVoucherClassInAndStatusAndVoucherDateBetween(brand.getId(),
                List.of(VoucherClass.SALES, VoucherClass.CREDIT_NOTE, VoucherClass.PURCHASE, VoucherClass.DEBIT_NOTE),
                VoucherStatus.POSTED, fyFrom, today);
        Map<YearMonth, BigDecimal[]> months = new LinkedHashMap<>();
        for (YearMonth m = YearMonth.from(fyFrom); !m.isAfter(YearMonth.from(today)); m = m.plusMonths(1)) {
            months.put(m, new BigDecimal[]{ZERO, ZERO});
        }
        BigDecimal sales = ZERO;
        BigDecimal purchases = ZERO;
        for (Voucher v : trade) {
            BigDecimal[] m = months.get(YearMonth.from(v.getVoucherDate()));
            switch (v.getVoucherClass()) {
                case SALES -> { sales = sales.add(v.getTaxableTotal()); m[0] = m[0].add(v.getTaxableTotal()); }
                case CREDIT_NOTE -> { sales = sales.subtract(v.getTaxableTotal()); m[0] = m[0].subtract(v.getTaxableTotal()); }
                case PURCHASE -> { purchases = purchases.add(v.getTaxableTotal()); m[1] = m[1].add(v.getTaxableTotal()); }
                case DEBIT_NOTE -> { purchases = purchases.subtract(v.getTaxableTotal()); m[1] = m[1].subtract(v.getTaxableTotal()); }
                default -> { }
            }
        }
        List<MonthAmount> trend = months.entrySet().stream()
                .map(e -> new MonthAmount(e.getKey().getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH) + " " + e.getKey().getYear(),
                        e.getValue()[0], e.getValue()[1])).toList();
        BigDecimal thisMonth = months.getOrDefault(YearMonth.from(today), new BigDecimal[]{ZERO, ZERO})[0];

        Map<Long, BigDecimal> moved = sums(postings.totalsTo(brand.getId(), today));
        BigDecimal cash = ZERO;
        BigDecimal bank = ZERO;
        for (Ledger l : ledgers.findByBrandIdOrderByNameAsc(brand.getId())) {
            BigDecimal bal = l.getOpeningBalance().add(moved.getOrDefault(l.getId(), BigDecimal.ZERO));
            if (l.getKind() == LedgerKind.CASH) cash = cash.add(bal);
            if (l.getKind() == LedgerKind.BANK) bank = bank.add(bal);
        }
        Outstanding out = outstanding(brand, today);
        StockSummary stock = brand.isInventoryEnabled() ? stockSummary(brand, fyFrom, today) : null;
        Map<Long, String> itemNames = new HashMap<>();
        items.findByBrandIdOrderByNameAsc(brand.getId()).forEach(i -> itemNames.put(i.getId(), i.getName()));
        List<TopItem> top = voucherLines.topSold(brand.getId(), fyFrom, today).stream().limit(5)
                .map(r -> new TopItem((Long) r[0], itemNames.get((Long) r[0]), Money.n(r[1]), Money.n(r[2]))).toList();
        List<VoucherSummary> recent = new ArrayList<>(voucherService.list(brand, today.minusDays(90), today, null));
        java.util.Collections.reverse(recent);
        return new Dashboard(fyFrom, today, sales, purchases, thisMonth, out.totalReceivable(), out.totalPayable(), cash, bank,
                stock == null ? ZERO : stock.closingValue(), gst(brand, today.withDayOfMonth(1), today).payable().total(),
                profitLoss(brand, fyFrom, today).netProfit(), trend, top, recent.stream().limit(8).toList(),
                stock == null ? 0 : (int) stock.rows().stream().filter(StockRow::belowReorder).count());
    }

    /** The start of the financial year a date falls in (April 1 by default). */
    public static LocalDate fyStart(Brand brand, LocalDate on) {
        int m = brand.getFyStartMonth();
        int year = on.getMonthValue() >= m ? on.getYear() : on.getYear() - 1;
        return LocalDate.of(year, m, 1);
    }

    private static Map<Long, BigDecimal> sums(List<Object[]> rows) {
        Map<Long, BigDecimal> out = new HashMap<>();
        for (Object[] r : rows) out.put((Long) r[0], Money.n(r[1]));
        return out;
    }
}
