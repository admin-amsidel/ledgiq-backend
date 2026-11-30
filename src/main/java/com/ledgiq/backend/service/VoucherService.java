/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.service;

import com.ledgiq.backend.dto.VoucherDtos.LineRequest;
import com.ledgiq.backend.dto.VoucherDtos.LineView;
import com.ledgiq.backend.dto.VoucherDtos.PostingView;
import com.ledgiq.backend.dto.VoucherDtos.VoucherRequest;
import com.ledgiq.backend.dto.VoucherDtos.VoucherSummary;
import com.ledgiq.backend.dto.VoucherDtos.VoucherView;
import com.ledgiq.backend.entity.Brand;
import com.ledgiq.backend.entity.DrCr;
import com.ledgiq.backend.entity.Ledger;
import com.ledgiq.backend.entity.LedgerKind;
import com.ledgiq.backend.entity.Posting;
import com.ledgiq.backend.entity.StockItem;
import com.ledgiq.backend.entity.StockMove;
import com.ledgiq.backend.entity.Unit;
import com.ledgiq.backend.entity.Voucher;
import com.ledgiq.backend.entity.VoucherClass;
import com.ledgiq.backend.entity.VoucherLine;
import com.ledgiq.backend.entity.VoucherStatus;
import com.ledgiq.backend.entity.VoucherType;
import com.ledgiq.backend.exception.ApiException;
import com.ledgiq.backend.repository.LedgerRepository;
import com.ledgiq.backend.repository.PostingRepository;
import com.ledgiq.backend.repository.StockItemRepository;
import com.ledgiq.backend.repository.StockMoveRepository;
import com.ledgiq.backend.repository.UnitRepository;
import com.ledgiq.backend.repository.VoucherRepository;
import com.ledgiq.backend.repository.VoucherTypeRepository;
import com.ledgiq.backend.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The posting engine: the ONLY place that turns a voucher into postings (double entry) and stock moves, so books and
 * reports can never disagree. Item vouchers get their GST from GstCalculator; every voucher's postings must add up
 * to zero or nothing is saved. Changing a voucher re-makes its postings; cancelling removes them and keeps the number.
 */
@Service
@RequiredArgsConstructor
public class VoucherService {

    private final VoucherRepository vouchers;
    private final VoucherTypeRepository voucherTypes;
    private final LedgerRepository ledgers;
    private final StockItemRepository items;
    private final UnitRepository units;
    private final PostingRepository postings;
    private final StockMoveRepository stockMoves;
    private final AuditService audit;

    // ------------------------------------------------------------------ reading

    @Transactional(readOnly = true)
    public List<VoucherSummary> list(Brand brand, LocalDate from, LocalDate to, VoucherClass type) {
        List<Voucher> found = type == null
                ? vouchers.findByBrandIdAndVoucherDateBetweenOrderByVoucherDateAscIdAsc(brand.getId(), from, to)
                : vouchers.findByBrandIdAndVoucherClassAndVoucherDateBetweenOrderByVoucherDateAscIdAsc(brand.getId(), type, from, to);
        Map<Long, String> names = ledgerNames(brand);
        return found.stream().map(v -> new VoucherSummary(v.getId(), v.getVoucherClass(), v.getVoucherNumber(), v.getVoucherDate(),
                partyName(v, names), v.getNarration(), v.getGrandTotal(), v.getStatus())).toList();
    }

    @Transactional(readOnly = true)
    public Voucher get(Brand brand, Long id) {
        Voucher v = vouchers.findById(id).orElseThrow(() -> ApiException.notFound("Entry"));
        if (!v.getBrandId().equals(brand.getId())) throw ApiException.notFound("Entry");
        return v;
    }

    @Transactional(readOnly = true)
    public VoucherView view(Brand brand, Long id) {
        return view(brand, get(brand, id));
    }

    /** Works the voucher out without saving it: the screen shows taxes and totals as people type. */
    @Transactional(readOnly = true)
    public VoucherView preview(Brand brand, VoucherRequest req) {
        Voucher v = new Voucher();
        v.setBrandId(brand.getId());
        v.setVoucherClass(req.voucherClass());
        v.setVoucherNumber("(new)");
        Built built = build(brand, v, req, false);
        return view(brand, v, built.postings());
    }

    // ------------------------------------------------------------------ writing

    @Transactional
    public VoucherView create(AuthUser me, Brand brand, VoucherRequest req) {
        VoucherType type = voucherTypes.findByBrandIdAndVoucherClass(brand.getId(), req.voucherClass())
                .orElseThrow(() -> ApiException.notFound("Voucher type"));
        Voucher v = new Voucher();
        v.setBrandId(brand.getId());
        v.setVoucherTypeId(type.getId());
        v.setVoucherClass(req.voucherClass());
        v.setVoucherNumber((type.getPrefix() == null ? "" : type.getPrefix()) + type.getNextNumber());
        v.setCreatedBy(me.userId());
        type.setNextNumber(type.getNextNumber() + 1);
        Built built = build(brand, v, req, true);
        vouchers.save(v);
        post(v, built);
        audit.record(me, brand.getId(), "VOUCHER", v.getId(), "CREATE", summary(v));
        return view(brand, v);
    }

    @Transactional
    public VoucherView update(AuthUser me, Brand brand, Long id, VoucherRequest req) {
        Voucher v = get(brand, id);
        if (v.getStatus() == VoucherStatus.CANCELLED) throw ApiException.badRequest("A cancelled entry cannot be changed");
        if (v.getVoucherClass() != req.voucherClass()) throw ApiException.badRequest("The entry type cannot be changed");
        if (req.version() != null && req.version() != v.getVersion()) {
            throw ApiException.conflict("Someone else changed this entry meanwhile. Open it again and repeat your change.");
        }
        String before = summary(v);
        postings.deleteByVoucherId(v.getId());
        stockMoves.deleteByVoucherId(v.getId());
        Built built = build(brand, v, req, true);
        vouchers.saveAndFlush(v);
        post(v, built);
        audit.record(me, brand.getId(), "VOUCHER", v.getId(), "UPDATE", before + " -> " + summary(v));
        return view(brand, v);
    }

    @Transactional
    public VoucherView cancel(AuthUser me, Brand brand, Long id) {
        Voucher v = get(brand, id);
        if (v.getStatus() == VoucherStatus.CANCELLED) return view(brand, v);
        postings.deleteByVoucherId(v.getId());
        stockMoves.deleteByVoucherId(v.getId());
        v.setStatus(VoucherStatus.CANCELLED);
        audit.record(me, brand.getId(), "VOUCHER", v.getId(), "CANCEL", summary(v));
        return view(brand, v);
    }

    // ------------------------------------------------------------------ the engine

    private record Built(List<Posting> postings, List<StockMove> moves) {
    }

    /** Fills the voucher from the request (header, lines, totals) and works out its postings and stock moves. */
    private Built build(Brand brand, Voucher v, VoucherRequest req, boolean saving) {
        v.setVoucherDate(req.voucherDate());
        v.setReference(UserService.blank(req.reference()));
        v.setNarration(UserService.blank(req.narration()));
        v.setTerms(req.voucherClass().isTrade() ? UserService.blank(req.terms()) : null);
        v.setIntro(req.voucherClass().isTrade() ? UserService.blank(req.intro()) : null);
        v.setStatus(VoucherStatus.POSTED);
        v.getLines().clear();
        return req.voucherClass().isTrade() ? buildTrade(brand, v, req, saving) : buildLedgerVoucher(brand, v, req);
    }

    private Built buildTrade(Brand brand, Voucher v, VoucherRequest req, boolean saving) {
        VoucherClass c = req.voucherClass();
        // a quotation may go to someone who is not a ledger yet: their name and details are kept on it as typed
        String typedName = c.postsNothing() && req.partyLedgerId() == null ? UserService.blank(req.partyName()) : null;
        if (req.partyLedgerId() == null && typedName == null) {
            throw ApiException.badRequest(c.postsNothing() ? "Choose the customer, or type their name"
                    : c.isSalesSide() ? "Choose the customer (or Cash for a cash sale)" : "Choose the supplier (or Cash)");
        }
        Ledger party = typedName == null ? ledger(brand, req.partyLedgerId()) : null;
        String typedGstin = typedName == null ? null : UserService.blank(req.partyGstin());
        Ledger account = req.accountLedgerId() != null ? ledger(brand, req.accountLedgerId())
                : byKind(brand, c.isSalesSide() ? LedgerKind.SALES : LedgerKind.PURCHASE);
        LedgerKind expected = c.isSalesSide() ? LedgerKind.SALES : LedgerKind.PURCHASE;
        if (account.getKind() != expected) {
            throw ApiException.badRequest("Choose a " + (c.isSalesSide() ? "sales" : "purchase") + " account");
        }
        String pos = UserService.blank(req.placeOfSupply());
        String partyState = party != null ? party.getStateCode() : typedGstin != null ? typedGstin.substring(0, 2) : null;
        if (pos == null) pos = partyState != null ? partyState : brand.getStateCode();
        boolean inter = !pos.equals(brand.getStateCode());
        v.setPartyLedgerId(party == null ? null : party.getId());
        v.setPartyName(typedName);
        v.setPartyAddress(typedName == null ? null : UserService.blank(req.partyAddress()));
        v.setPartyGstin(typedGstin);
        v.setPartyPhone(typedName == null ? null : UserService.blank(req.partyPhone()));
        v.setAccountLedgerId(account.getId());
        v.setPlaceOfSupply(pos);

        List<GstCalculator.LineIn> ins = new ArrayList<>();
        // per line: the item from the masters, or null for a quotation line typed by hand
        List<StockItem> lineItems = new ArrayList<>();
        List<BigDecimal> gstRates = new ArrayList<>();
        for (LineRequest l : req.lines()) {
            StockItem item = null;
            String name;
            BigDecimal gstRate;
            if (l.itemId() != null) {
                item = item(brand, l.itemId());
                name = item.getName();
                // a quotation may carry its own GST rate for a line; invoices always use the item's
                gstRate = c.postsNothing() && req.billGstRate() != null ? req.billGstRate()
                        : c.postsNothing() && l.gstRate() != null ? l.gstRate() : item.getGstRate();
                if (gstRate.signum() < 0 || gstRate.compareTo(BigDecimal.valueOf(100)) > 0) throw ApiException.badRequest("GST is 0 to 100% for " + name);
            } else if (c.postsNothing() && UserService.blank(l.itemName()) != null) {
                name = l.itemName().trim();
                gstRate = req.billGstRate() != null ? req.billGstRate() : Money.orZero(l.gstRate());
                if (gstRate.signum() < 0 || gstRate.compareTo(BigDecimal.valueOf(100)) > 0) throw ApiException.badRequest("GST is 0 to 100% for " + name);
            } else {
                throw ApiException.badRequest(c.postsNothing() ? "Choose an item, or type its name, on every line" : "Choose an item on every line");
            }
            if (l.qty() == null || l.qty().signum() <= 0) throw ApiException.badRequest("Enter a quantity for " + name);
            if (l.rate() == null || l.rate().signum() < 0) throw ApiException.badRequest("Enter a rate for " + name);
            BigDecimal disc = Money.orZero(l.discountPct());
            if (disc.signum() < 0 || disc.compareTo(BigDecimal.valueOf(100)) > 0) throw ApiException.badRequest("Discount is 0 to 100%");
            ins.add(new GstCalculator.LineIn(l.qty(), l.rate(), disc, gstRate));
            lineItems.add(item);
            gstRates.add(gstRate);
        }
        // a discount on the total: quotations and sales invoices
        boolean billDiscountAllowed = c == VoucherClass.SALES || c == VoucherClass.QUOTATION;
        String dType = billDiscountAllowed ? UserService.blank(req.billDiscountType()) : null;
        BigDecimal dValue = dType == null ? null : Money.orZero(req.billDiscountValue());
        if (dValue != null && dValue.signum() < 0) throw ApiException.badRequest("The discount on the total cannot be below zero");
        if ("PCT".equals(dType) && dValue.compareTo(BigDecimal.valueOf(100)) > 0) throw ApiException.badRequest("The discount on the total is 0 to 100%");
        if (req.billGstRate() != null && (req.billGstRate().signum() < 0 || req.billGstRate().compareTo(BigDecimal.valueOf(100)) > 0)) {
            throw ApiException.badRequest("GST on the total is 0 to 100%");
        }
        BigDecimal lineValue = ins.stream().map(GstCalculator::beforeBillDiscount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal billDiscount = dType == null || dValue.signum() == 0 ? BigDecimal.ZERO
                : "PCT".equals(dType) ? Money.round(lineValue.multiply(dValue).divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP))
                : Money.round(dValue.min(lineValue));
        v.setBillDiscountType(billDiscount.signum() == 0 ? null : dType);
        v.setBillDiscountValue(billDiscount.signum() == 0 ? null : Money.round(dValue));
        v.setBillDiscount(billDiscount);
        v.setBillGstRate(c.postsNothing() ? req.billGstRate() : null);
        GstCalculator.Totals t = GstCalculator.totals(ins, billDiscount, inter, brand.isGstEnabled(), brand.isRoundOffEnabled());
        int no = 0;
        for (int i = 0; i < ins.size(); i++) {
            LineRequest r = req.lines().get(i);
            GstCalculator.LineOut o = t.lines().get(i);
            VoucherLine line = new VoucherLine();
            line.setVoucher(v);
            line.setLineNo(++no);
            StockItem item = lineItems.get(i);
            line.setItemId(item == null ? null : item.getId());
            if (item == null) {
                line.setItemName(r.itemName().trim());
                line.setHsnSac(UserService.blank(r.hsnSac()));
            }
            if (c.postsNothing()) {
                line.setUnit(UserService.blank(r.unit()));
                line.setPieces(r.pieces() == null || r.pieces().signum() <= 0 ? null : Money.qty(r.pieces()));
            }
            line.setCosting(UserService.blank(r.costing()));
            line.setDescription(UserService.blank(r.description()));
            line.setQty(Money.qty(r.qty()));
            line.setRate(Money.round(r.rate()));
            line.setDiscountPct(Money.orZero(r.discountPct()).setScale(2, RoundingMode.HALF_UP));
            line.setAmount(o.taxable());
            line.setGstRate(brand.isGstEnabled() ? gstRates.get(i) : BigDecimal.ZERO);
            line.setCgst(o.cgst());
            line.setSgst(o.sgst());
            line.setIgst(o.igst());
            line.setDesign(UserService.blank(r.design()));
            v.getLines().add(line);
        }
        v.setTaxableTotal(t.taxable());
        v.setTaxTotal(t.tax());
        v.setRoundOff(t.roundOff());
        v.setGrandTotal(t.grandTotal());
        if (c.postsNothing()) {
            return new Built(List.of(), List.of()); // a quotation: an offer, not a sale
        }

        // party side: +1 = the party is debited (sales, debit note), -1 = credited (purchase, credit note)
        BigDecimal sign = (c == VoucherClass.SALES || c == VoucherClass.DEBIT_NOTE) ? BigDecimal.ONE : BigDecimal.ONE.negate();
        boolean output = c.isSalesSide();
        List<Posting> ps = new ArrayList<>();
        add(ps, brand, v, party.getId(), t.grandTotal().multiply(sign));
        add(ps, brand, v, account.getId(), t.taxable().multiply(sign).negate());
        add(ps, brand, v, taxLedger(brand, output ? LedgerKind.OUTPUT_CGST : LedgerKind.INPUT_CGST, t.cgst()), t.cgst().multiply(sign).negate());
        add(ps, brand, v, taxLedger(brand, output ? LedgerKind.OUTPUT_SGST : LedgerKind.INPUT_SGST, t.sgst()), t.sgst().multiply(sign).negate());
        add(ps, brand, v, taxLedger(brand, output ? LedgerKind.OUTPUT_IGST : LedgerKind.INPUT_IGST, t.igst()), t.igst().multiply(sign).negate());
        if (t.roundOff().signum() != 0) {
            add(ps, brand, v, byKind(brand, LedgerKind.ROUND_OFF).getId(), t.roundOff().multiply(sign).negate());
        }
        balanced(ps);

        List<StockMove> moves = new ArrayList<>();
        if (brand.isInventoryEnabled()) {
            Map<Long, BigDecimal> outQty = new LinkedHashMap<>();
            for (int i = 0; i < lineItems.size(); i++) {
                StockItem item = lineItems.get(i);
                if (item.isService()) continue;
                VoucherLine line = v.getLines().get(i);
                StockMove m = new StockMove();
                m.setBrandId(brand.getId());
                m.setItemId(item.getId());
                m.setMoveDate(v.getVoucherDate());
                // purchases come in at their net cost after discount; sales go out at what they fetched; goods a
                // customer returns come back at their average cost, not the sale price, so the stock is not overvalued
                m.setRate(c == VoucherClass.CREDIT_NOTE ? averageCost(item, v.getVoucherDate())
                        : line.getAmount().divide(line.getQty(), 2, RoundingMode.HALF_UP));
                if (c.isOutward()) {
                    m.setQtyOut(line.getQty());
                    outQty.merge(item.getId(), line.getQty(), BigDecimal::add);
                } else {
                    m.setQtyIn(line.getQty());
                }
                moves.add(m);
            }
            if (saving && !brand.isNegativeStockAllowed()) {
                for (Map.Entry<Long, BigDecimal> e : outQty.entrySet()) {
                    StockItem item = item(brand, e.getKey());
                    BigDecimal have = item.getOpeningQty().add(stockMoves.movedTo(item.getId(), v.getVoucherDate()));
                    if (have.compareTo(e.getValue()) < 0) {
                        throw ApiException.badRequest("Not enough " + item.getName() + " in stock on " + v.getVoucherDate()
                                + ": " + have.stripTrailingZeros().toPlainString() + " available. (A company setting allows selling below zero.)");
                    }
                }
            }
        }
        return new Built(ps, moves);
    }

    private Built buildLedgerVoucher(Brand brand, Voucher v, VoucherRequest req) {
        VoucherClass c = req.voucherClass();
        if (req.lines().size() < 2) throw ApiException.badRequest("An entry needs at least two lines: one debit and one credit");
        List<Posting> ps = new ArrayList<>();
        BigDecimal debit = BigDecimal.ZERO;
        BigDecimal credit = BigDecimal.ZERO;
        boolean cashBankDr = false;
        boolean cashBankCr = false;
        Long firstOther = null;
        int no = 0;
        for (LineRequest r : req.lines()) {
            if (r.ledgerId() == null) throw ApiException.badRequest("Choose a ledger on every line");
            if (r.amount() == null || r.amount().signum() <= 0) throw ApiException.badRequest("Enter an amount on every line");
            if (r.drCr() == null) throw ApiException.badRequest("Mark every line as Dr or Cr");
            Ledger l = ledger(brand, r.ledgerId());
            BigDecimal amount = Money.round(r.amount());
            boolean dr = r.drCr() == DrCr.DR;
            if (dr) debit = debit.add(amount); else credit = credit.add(amount);
            if (l.getKind().isCashOrBank()) {
                if (dr) cashBankDr = true; else cashBankCr = true;
            } else if (firstOther == null) {
                firstOther = l.getId();
            }
            if (c == VoucherClass.CONTRA && !l.getKind().isCashOrBank()) {
                throw ApiException.badRequest("A cash & bank transfer uses only cash and bank ledgers (" + l.getName() + " is neither)");
            }
            VoucherLine line = new VoucherLine();
            line.setVoucher(v);
            line.setLineNo(++no);
            line.setLedgerId(l.getId());
            line.setDescription(UserService.blank(r.description()));
            line.setAmount(amount);
            line.setDrCr(r.drCr());
            v.getLines().add(line);
            add(ps, brand, v, l.getId(), dr ? amount : amount.negate());
        }
        if (debit.compareTo(credit) != 0) {
            throw ApiException.badRequest("Debits (" + debit + ") and credits (" + credit + ") must be equal; the difference is "
                    + debit.subtract(credit).abs());
        }
        if (c == VoucherClass.RECEIPT && !cashBankDr) throw ApiException.badRequest("Money received goes into a cash or bank ledger (debit side)");
        if (c == VoucherClass.PAYMENT && !cashBankCr) throw ApiException.badRequest("Money paid comes out of a cash or bank ledger (credit side)");
        v.setPartyLedgerId(firstOther);
        v.setAccountLedgerId(null);
        v.setPlaceOfSupply(null);
        v.setTaxableTotal(debit);
        v.setTaxTotal(BigDecimal.ZERO);
        v.setRoundOff(BigDecimal.ZERO);
        v.setGrandTotal(debit);
        balanced(ps);
        return new Built(ps, List.of());
    }

    private void post(Voucher v, Built built) {
        for (Posting p : built.postings()) {
            p.setVoucherId(v.getId());
            postings.save(p);
        }
        for (StockMove m : built.moves()) {
            m.setVoucherId(v.getId());
            stockMoves.save(m);
        }
    }

    private static void add(List<Posting> ps, Brand brand, Voucher v, Long ledgerId, BigDecimal amount) {
        if (ledgerId == null || amount.signum() == 0) return;
        ps.add(new Posting(brand.getId(), v.getId(), ledgerId, v.getVoucherDate(), Money.round(amount)));
    }

    private static void balanced(List<Posting> ps) {
        BigDecimal sum = ps.stream().map(Posting::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (sum.signum() != 0) {
            throw new IllegalStateException("Postings do not balance by " + sum + ": nothing was saved");
        }
    }

    /** Weighted average cost of an item on a date: opening stock and every inward move so far (ReportService values stock the same way). */
    private BigDecimal averageCost(StockItem item, LocalDate on) {
        Object[] in = stockMoves.inwardTo(item.getId(), on).getFirst();
        BigDecimal qty = item.getOpeningQty().add(Money.n(in[0]));
        BigDecimal value = item.getOpeningQty().multiply(item.getOpeningRate()).add(Money.n(in[1]));
        if (qty.signum() > 0) return value.divide(qty, 2, RoundingMode.HALF_UP);
        return item.getOpeningRate().signum() > 0 ? item.getOpeningRate() : item.getPurchasePrice();
    }

    private Long taxLedger(Brand brand, LedgerKind kind, BigDecimal amount) {
        return amount.signum() == 0 ? null : byKind(brand, kind).getId();
    }

    private Ledger byKind(Brand brand, LedgerKind kind) {
        return ledgers.findFirstByBrandIdAndKindOrderByIdAsc(brand.getId(), kind)
                .orElseThrow(() -> ApiException.badRequest("This company has no " + kind.name().replace('_', ' ').toLowerCase() + " ledger"));
    }

    private Ledger ledger(Brand brand, Long id) {
        Ledger l = ledgers.findById(id).orElseThrow(() -> ApiException.notFound("Ledger"));
        if (!l.getBrandId().equals(brand.getId())) throw ApiException.notFound("Ledger");
        if (!l.isActive()) throw ApiException.badRequest(l.getName() + " is switched off");
        return l;
    }

    private StockItem item(Brand brand, Long id) {
        StockItem i = items.findById(id).orElseThrow(() -> ApiException.notFound("Item"));
        if (!i.getBrandId().equals(brand.getId())) throw ApiException.notFound("Item");
        return i;
    }

    // ------------------------------------------------------------------ views

    private VoucherView view(Brand brand, Voucher v) {
        return view(brand, v, v.getId() == null ? List.of() : postings.findByVoucherId(v.getId()));
    }

    private VoucherView view(Brand brand, Voucher v, List<Posting> ps) {
        Map<Long, Ledger> ledgerById = new HashMap<>();
        ledgers.findByBrandIdOrderByNameAsc(brand.getId()).forEach(l -> ledgerById.put(l.getId(), l));
        Map<Long, StockItem> itemById = new HashMap<>();
        Map<Long, Unit> unitById = new HashMap<>();
        if (v.getVoucherClass().isTrade()) {
            items.findByBrandIdOrderByNameAsc(brand.getId()).forEach(i -> itemById.put(i.getId(), i));
            units.findByBrandIdOrderBySymbolAsc(brand.getId()).forEach(u -> unitById.put(u.getId(), u));
        }
        List<LineView> lines = v.getLines().stream().map(l -> {
            StockItem item = l.getItemId() == null ? null : itemById.get(l.getItemId());
            Unit unit = item == null ? null : unitById.get(item.getUnitId());
            Ledger led = l.getLedgerId() == null ? null : ledgerById.get(l.getLedgerId());
            return new LineView(l.getLineNo(), l.getItemId(), item == null ? l.getItemName() : item.getName(),
                    item == null ? l.getHsnSac() : item.getHsnSac(), l.getUnit() != null || unit == null ? l.getUnit() : unit.getSymbol(), l.getLedgerId(), led == null ? null : led.getName(), l.getDescription(),
                    l.getQty(), l.getRate(), l.getDiscountPct(), l.getAmount(), l.getGstRate(), l.getCgst(), l.getSgst(), l.getIgst(), l.getDrCr(),
                    l.getDesign(), l.getPieces(), l.getCosting());
        }).toList();
        List<PostingView> pv = ps.stream().map(p -> new PostingView(p.getLedgerId(),
                ledgerById.containsKey(p.getLedgerId()) ? ledgerById.get(p.getLedgerId()).getName() : null,
                p.getAmount().signum() > 0 ? p.getAmount() : null,
                p.getAmount().signum() < 0 ? p.getAmount().negate() : null)).toList();
        Ledger party = v.getPartyLedgerId() == null ? null : ledgerById.get(v.getPartyLedgerId());
        BigDecimal cgst = v.getLines().stream().map(VoucherLine::getCgst).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal sgst = v.getLines().stream().map(VoucherLine::getSgst).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal igst = v.getLines().stream().map(VoucherLine::getIgst).reduce(BigDecimal.ZERO, BigDecimal::add);
        boolean inter = v.getPlaceOfSupply() != null && !Objects.equals(v.getPlaceOfSupply(), brand.getStateCode());
        return new VoucherView(v.getId(), v.getVoucherClass(), v.getVoucherNumber(), v.getVoucherDate(), v.getPartyLedgerId(),
                party == null ? v.getPartyName() : party.getName(), party == null ? v.getPartyGstin() : party.getGstin(),
                party == null ? v.getPartyAddress() : party.getAddress(), party == null ? v.getPartyPhone() : party.getPhone(),
                v.getAccountLedgerId(), v.getPlaceOfSupply(), inter, v.getReference(), v.getNarration(), v.getTerms(), v.getIntro(),
                v.getBillDiscountType(), v.getBillDiscountValue(), v.getBillDiscount(), v.getBillGstRate(), v.getStatus(),
                v.getTaxableTotal(), cgst, sgst, igst, v.getTaxTotal(), v.getRoundOff(), v.getGrandTotal(),
                Money.inWords(v.getGrandTotal()), lines, pv, v.getCreatedBy(), v.getCreatedAt(), v.getUpdatedAt(),
                v.getId() == null ? null : v.getVersion());
    }

    private Map<Long, String> ledgerNames(Brand brand) {
        Map<Long, String> names = new HashMap<>();
        ledgers.findByBrandIdOrderByNameAsc(brand.getId()).forEach(l -> names.put(l.getId(), l.getName()));
        return names;
    }

    private static String partyName(Voucher v, Map<Long, String> names) {
        return v.getPartyLedgerId() == null ? v.getPartyName() : names.get(v.getPartyLedgerId());
    }

    private static String summary(Voucher v) {
        return v.getVoucherClass().label() + " " + v.getVoucherNumber() + " " + v.getVoucherDate() + " total " + v.getGrandTotal()
                + (v.getStatus() == VoucherStatus.CANCELLED ? " (cancelled)" : "");
    }
}
