package com.example.ngrxcrud.api.service;

import com.example.ngrxcrud.api.dto.DividendDetail;
import com.example.ngrxcrud.api.model.AccountType;
import com.example.ngrxcrud.api.model.Dividend;
import com.example.ngrxcrud.api.model.DividendClaimType;
import com.example.ngrxcrud.api.model.Member;
import com.example.ngrxcrud.api.model.Setting;
import com.example.ngrxcrud.api.model.ShareDividend;
import com.example.ngrxcrud.api.model.SharePurchase;
import com.example.ngrxcrud.api.model.ShareStatus;
import com.example.ngrxcrud.api.repository.AccountRepository;
import com.example.ngrxcrud.api.repository.DividendRepository;
import com.example.ngrxcrud.api.repository.MemberRepository;
import com.example.ngrxcrud.api.repository.SettingRepository;
import com.example.ngrxcrud.api.repository.ShareDividendRepository;
import com.example.ngrxcrud.api.repository.SharePurchaseRepository;
import jakarta.transaction.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class DividendService {

    private static final long DAY = 86_400_000L;

    private static final String KEY_MEMBER_PCT   = "dividend_member_percentage";
    private static final String KEY_RESERVATION_PCT = "dividend_reservation_percentage";
    private static final String KEY_ADDITIONAL_PCT  = "dividend_additional_percentage";
    private static final String KEY_MEMBER_ACCOUNT   = "dividend_member_account_id";
    private static final String KEY_RESERVATION_ACCOUNT = "dividend_reservation_account_id";
    private static final String KEY_ADDITIONAL_ACCOUNT  = "dividend_additional_account_id";
    private static final String KEY_ALLOCATION_ACCOUNT  = "dividend_allocation_account_id";
    private static final String KEY_UNIT_PRICE = "share_unit_price";

    @Autowired private DividendRepository dividendRepository;
    @Autowired private ShareDividendRepository shareDividendRepository;
    @Autowired private SettingRepository settingRepository;
    @Autowired private SharePurchaseRepository sharePurchaseRepository;
    @Autowired private MemberRepository memberRepository;
    @Autowired private FinanceService financeService;
    @Autowired private JournalEntryService journalEntryService;
    @Autowired private AccountRepository accountRepository;

    public List<Dividend> list() {
        return dividendRepository.findAllByOrderByCreatedAtDesc();
    }

    public DividendDetail detail(UUID id) {
        Dividend dividend = dividendRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Dividend not found"));
        List<ShareDividend> rows = shareDividendRepository.findAllByDividendId(id);
        Map<UUID, String> memberNames = memberNames(rows);
        DividendDetail detail = new DividendDetail();
        detail.dividend = dividend;
        for (ShareDividend sd : rows) {
            detail.rows.add(DividendDetail.DividendRow.from(sd, memberNames.get(sd.getMemberId())));
        }
        return detail;
    }

    /**
     * Returns a preview of net profit, distribution amounts, and weighted-share stats
     * for the given window without persisting anything.
     */
    public Map<String, Object> preview(Long start, Long end) {
        validateDates(start, end);
        double netProfit = financeService.incomeStatement(start, end).netIncome;
        if (netProfit <= 0) {
            throw badRequest("Net profit for the selected period must be positive (currently "
                    + round2(netProfit) + ")");
        }
        double memberPct = settingDouble(KEY_MEMBER_PCT);
        double reservationPct = settingDouble(KEY_RESERVATION_PCT);
        double additionalPct = settingDouble(KEY_ADDITIONAL_PCT);
        double memberAmount = round2(netProfit * memberPct / 100.0);
        double additionalAmount = round2(netProfit * additionalPct / 100.0);
        double reservationAmount = round2(netProfit - memberAmount - additionalAmount);

        double unitPrice = settingDouble(KEY_UNIT_PRICE);
        long totalDays = (end - start) / DAY + 1;
        double totalWeighted = 0;
        for (SharePurchase p : sharePurchaseRepository.findAll()) {
            if (!isPosted(p)) continue;
            long effective = Math.max(start, p.getPurchaseDate());
            if (effective > end) continue;
            long days = (end - effective) / DAY + 1;
            totalWeighted += Math.abs(p.getUnits()) * days / (double) totalDays;
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("netProfit", round2(netProfit));
        result.put("memberPct", memberPct);
        result.put("reservationPct", reservationPct);
        result.put("additionalPct", additionalPct);
        result.put("memberAmount", memberAmount);
        result.put("reservationAmount", reservationAmount);
        result.put("additionalAmount", additionalAmount);
        result.put("unitPrice", unitPrice);
        result.put("totalDays", totalDays);
        result.put("totalWeightedShares", round2(totalWeighted));
        return result;
    }

    /**
     * Generates dividend share-dividend rows for the given window (sets isDistributed=true,
     * isPublished=false). The dividend must not overlap an existing one.
     */
    @Transactional
    public Dividend generate(Long start, Long end, Long dividendDate, String remark) {
        validateDates(start, end);
        if (dividendDate == null) dividendDate = System.currentTimeMillis();

        if (dividendRepository.existsByStartDateLessThanEqualAndEndDateGreaterThanEqual(start, end)) {
            throw badRequest("The selected period overlaps an existing dividend record");
        }

        double memberPct = settingDouble(KEY_MEMBER_PCT);
        double reservationPct = settingDouble(KEY_RESERVATION_PCT);
        double additionalPct = settingDouble(KEY_ADDITIONAL_PCT);
        if (Math.abs(memberPct + reservationPct + additionalPct - 100) > 0.01) {
            throw badRequest("Distribution percentages must sum to 100% (currently "
                    + round2(memberPct + reservationPct + additionalPct) + "%)");
        }

        UUID memberAcct = settingUuid(KEY_MEMBER_ACCOUNT);
        UUID reservationAcct = settingUuid(KEY_RESERVATION_ACCOUNT);
        UUID additionalAcct = settingUuid(KEY_ADDITIONAL_ACCOUNT);
        UUID allocationAcct = settingUuid(KEY_ALLOCATION_ACCOUNT);
        requirePresent(memberAcct, "Member distribution account");
        requirePresent(reservationAcct, "Reservation account");
        requirePresent(additionalAcct, "Additional fund account");
        requirePresent(allocationAcct, "Allocation/appropriation account");

        double unitPrice = settingDouble(KEY_UNIT_PRICE);
        if (unitPrice <= 0) {
            throw badRequest("share_unit_price must be configured and positive");
        }

        double netProfit = financeService.incomeStatement(start, end).netIncome;
        if (netProfit <= 0) {
            throw badRequest("Net profit for the selected period must be positive (currently "
                    + round2(netProfit) + ")");
        }

        double memberAmount = round2(netProfit * memberPct / 100.0);
        double additionalAmount = round2(netProfit * additionalPct / 100.0);
        double reservationAmount = round2(netProfit - memberAmount - additionalAmount);

        long totalDays = (end - start) / DAY + 1;
        Map<UUID, Double> memberTotalWeighted = new LinkedHashMap<>();
        List<WeightedRow> weightedRows = new ArrayList<>();

        for (SharePurchase p : sharePurchaseRepository.findAll()) {
            if (!isPosted(p)) continue;
            long effective = Math.max(start, p.getPurchaseDate());
            if (effective > end) continue;
            long days = (end - effective) / DAY + 1;
            boolean isFullYear = p.getPurchaseDate() <= start;
            double weighted = round8(Math.abs(p.getUnits()) * days / (double) totalDays);

            int claimType;
            if (p.getTransferId() != null) {
                claimType = p.getUnits() < 0
                        ? DividendClaimType.TRANSFERFROM.getCode()
                        : DividendClaimType.TRANSFERTO.getCode();
            } else {
                claimType = DividendClaimType.PURCHASE.getCode();
            }

            WeightedRow wr = new WeightedRow();
            wr.memberId = p.getMemberId();
            wr.weighted = weighted;
            wr.noOfDays = (int) days;
            wr.isFullYear = isFullYear;
            wr.claimType = claimType;
            wr.targetId = p.getTransferId() != null ? p.getTransferId() : p.getId();
            weightedRows.add(wr);

            memberTotalWeighted.merge(p.getMemberId(), weighted, Double::sum);
        }

        if (weightedRows.isEmpty()) {
            throw badRequest("No posted share activity found for the selected period");
        }

        double totalWeighted = 0;
        for (Double v : memberTotalWeighted.values()) totalWeighted += v;
        totalWeighted = round8(totalWeighted);

        double dividendSharePct = round8(memberAmount / (totalWeighted * unitPrice));

        Dividend dividend = new Dividend();
        dividend.setStartDate(start);
        dividend.setEndDate(end);
        dividend.setDividendDate(dividendDate);
        dividend.setNetProfitAmount(round2(netProfit));
        dividend.setMemberAmount(memberAmount);
        dividend.setReservationAmount(reservationAmount);
        dividend.setAdditionalAmount(additionalAmount);
        dividend.setDividendSharePercentage(dividendSharePct);
        dividend.setIsDistributed(true);
        dividend.setIsPublished(false);
        dividend.setRemark(remark);
        dividend.setCreatedAt(System.currentTimeMillis());
        Dividend saved = dividendRepository.save(dividend);

        Map<UUID, Double> memberAllocated = new HashMap<>();
        for (WeightedRow wr : weightedRows) {
            ShareDividend sd = new ShareDividend();
            sd.setMemberId(wr.memberId);
            sd.setClaimType(wr.claimType);
            sd.setDividendId(saved.getId());
            sd.setTargetId(wr.targetId);
            sd.setNoOfDays(wr.noOfDays);
            sd.setIsFullYear(wr.isFullYear);
            sd.setWeightedAverageShareAmount(wr.weighted);
            sd.setStartDate(start);
            sd.setEndDate(end);
            sd.setUnit(unitPrice);
            // First compute raw, then adjust last row per member to hit exact amount
            double raw = round2(dividendSharePct * wr.weighted * unitPrice);
            sd.setDividendAmount(raw);
            memberAllocated.merge(wr.memberId, raw, Double::sum);
            shareDividendRepository.save(sd);
        }

        // Adjust rounding: for each member, the sum of row amounts may drift from
        // memberAmount × (memberTotalWeighted[member] / totalWeighted) by a few cents.
        // We correct by adjusting the first row of each member.
        for (UUID memberId : memberTotalWeighted.keySet()) {
            double expectedForMember = round2(memberAmount * memberTotalWeighted.get(memberId) / totalWeighted);
            double actualForMember = round2(memberAllocated.getOrDefault(memberId, 0.0));
            double delta = round2(expectedForMember - actualForMember);
            if (Math.abs(delta) < 0.01) continue;
            List<ShareDividend> memberRows = shareDividendRepository.findAllByDividendId(saved.getId())
                    .stream().filter(r -> r.getMemberId().equals(memberId)).toList();
            if (!memberRows.isEmpty()) {
                ShareDividend first = memberRows.get(0);
                first.setDividendAmount(round2(first.getDividendAmount() + delta));
                shareDividendRepository.save(first);
            }
        }

        return saved;
    }

    /**
     * Posts GL journal entries for the dividend and marks it as published.
     * Debit allocation account (EQUITY) = netProfit;
     * Credit member (LIABILITY), reservation (EQUITY), additional (EQUITY).
     */
    @Transactional
    public Dividend publish(UUID id) {
        Dividend dividend = dividendRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Dividend not found"));
        if (!Boolean.TRUE.equals(dividend.getIsDistributed())) {
            throw badRequest("Cannot publish a dividend that has not been distributed");
        }
        if (Boolean.TRUE.equals(dividend.getIsPublished())) {
            throw badRequest("Dividend is already published");
        }

        UUID allocationAcct = settingUuid(KEY_ALLOCATION_ACCOUNT);
        UUID memberAcct = settingUuid(KEY_MEMBER_ACCOUNT);
        UUID reservationAcct = settingUuid(KEY_RESERVATION_ACCOUNT);
        UUID additionalAcct = settingUuid(KEY_ADDITIONAL_ACCOUNT);
        requirePresent(allocationAcct, "Allocation/appropriation account");
        requirePresent(memberAcct, "Member distribution account");
        requirePresent(reservationAcct, "Reservation account");
        requirePresent(additionalAcct, "Additional fund account");

        Long date = dividend.getDividendDate() != null ? dividend.getDividendDate() : System.currentTimeMillis();
        String ftp = "DIV-" + id.toString().substring(0, 8);
        String desc = "Dividend distribution";

        // Debit allocation (EQUITY) = total net profit
        journalEntryService.recordDebitEntry(allocationAcct, id, ftp, date, desc, dividend.getNetProfitAmount());

        // Credit the three distribution accounts
        if (dividend.getMemberAmount() != null && dividend.getMemberAmount() > 0) {
            journalEntryService.recordCreditEntry(memberAcct, id, ftp, date, desc + " - member", dividend.getMemberAmount());
        }
        if (dividend.getReservationAmount() != null && dividend.getReservationAmount() > 0) {
            journalEntryService.recordCreditEntry(reservationAcct, id, ftp, date, desc + " - reservation", dividend.getReservationAmount());
        }
        if (dividend.getAdditionalAmount() != null && dividend.getAdditionalAmount() > 0) {
            journalEntryService.recordCreditEntry(additionalAcct, id, ftp, date, desc + " - additional fund", dividend.getAdditionalAmount());
        }

        dividend.setIsPublished(true);
        return dividendRepository.save(dividend);
    }

    /**
     * Removes a dividend and its share-dividend rows. Only allowed if not yet published.
     */
    @Transactional
    public void delete(UUID id) {
        Dividend dividend = dividendRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Dividend not found"));
        if (Boolean.TRUE.equals(dividend.getIsPublished())) {
            throw badRequest("Cannot delete a published dividend");
        }
        shareDividendRepository.deleteByDividendId(id);
        dividendRepository.deleteById(id);
    }

    // ─── helpers ───────────────────────────────────────────────────────────────

    private boolean isPosted(SharePurchase p) {
        return ShareStatus.resolve(p.getStatus()).postsToLedger();
    }

    private Map<UUID, String> memberNames(List<ShareDividend> rows) {
        Map<UUID, String> names = new HashMap<>();
        for (ShareDividend sd : rows) {
            if (names.containsKey(sd.getMemberId())) continue;
            memberRepository.findById(sd.getMemberId()).ifPresent(m -> {
                String n = m.getFullName();
                if (n == null || n.isBlank()) n = m.getIdNumbe();
                names.put(m.getId(), n != null ? n : "");
            });
        }
        return names;
    }

    private double settingDouble(String key) {
        return settingRepository.findByKey(key)
                .map(s -> { try { return Double.parseDouble(s.getValue().trim()); }
                            catch (Exception e) { return 0.0; } })
                .orElse(0.0);
    }

    private UUID settingUuid(String key) {
        return settingRepository.findByKey(key)
                .map(s -> { try { return UUID.fromString(s.getValue().trim()); }
                            catch (Exception e) { return null; } })
                .orElse(null);
    }

    private void requirePresent(UUID value, String label) {
        if (value == null) {
            throw badRequest(label + " must be configured in Settings before distributing dividends");
        }
    }

    private void validateDates(Long start, Long end) {
        if (start == null || end == null) {
            throw badRequest("Start date and end date are required");
        }
        if (start >= end) {
            throw badRequest("Start date must be before end date");
        }
    }

    private double round2(double v) {
        return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    private double round8(double v) {
        return BigDecimal.valueOf(v).setScale(8, RoundingMode.HALF_UP).doubleValue();
    }

    private ResponseStatusException badRequest(String msg) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, msg);
    }

    private static class WeightedRow {
        UUID memberId;
        double weighted;
        int noOfDays;
        boolean isFullYear;
        int claimType;
        UUID targetId;
    }
}
