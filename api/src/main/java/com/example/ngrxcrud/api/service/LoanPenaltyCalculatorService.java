package com.example.ngrxcrud.api.service;

import com.example.ngrxcrud.api.model.LoanPenaltyMethod;
import com.example.ngrxcrud.api.model.LoanSchedule;
import com.example.ngrxcrud.api.model.Setting;
import com.example.ngrxcrud.api.repository.SettingRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class LoanPenaltyCalculatorService {

    @Autowired
    private SettingRepository settingRepository;

    // ─── Settings Helpers ─────────────────────────────────────────────────────

    private String readSetting(String key, String def) {
        return settingRepository.findByKey(key).map(Setting::getValue).filter(s -> !s.isBlank()).orElse(def);
    }

    private boolean readBool(String key, boolean def) {
        String v = readSetting(key, null);
        return v != null ? Boolean.parseBoolean(v.trim()) : def;
    }

    private BigDecimal readDecimal(String key, double def) {
        String v = readSetting(key, null);
        if (v == null || v.isBlank()) return BigDecimal.valueOf(def);
        try {
            return new BigDecimal(v.trim());
        } catch (NumberFormatException e) {
            return BigDecimal.valueOf(def);
        }
    }

    private int readInt(String key, int def) {
        String v = readSetting(key, null);
        if (v == null || v.isBlank()) return def;
        try {
            return Integer.parseInt(v.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    public LoanPenaltyMethod getSelectedMethod() {
        String methodStr = readSetting("loan_penalty_calculation_method", "DAILY_PRORATED");
        return LoanPenaltyMethod.fromString(methodStr);
    }

    // ─── Recalculate Penalties Entry Point ─────────────────────────────────────

    /**
     * Recalculates penalties and interest-of-interest for all schedules of a loan as of referenceDate.
     * Modifies the LoanSchedule objects in-place.
     */
    public void recalculate(List<LoanSchedule> allSchedules, long referenceDateMs) {
        LoanPenaltyMethod method = getSelectedMethod();
        if (method == LoanPenaltyMethod.NONE) {
            // Reset un-paid penalties to 0
            for (LoanSchedule s : allSchedules) {
                if (s.getPaidPenaltyAmount() == null || s.getPaidPenaltyAmount().compareTo(BigDecimal.ZERO) <= 0) {
                    s.setPenaltyAmount(BigDecimal.ZERO);
                    s.setInterestOfInterestAmount(BigDecimal.ZERO);
                }
            }
            return;
        }

        LocalDate refDate = Instant.ofEpochMilli(referenceDateMs)
                .atZone(ZoneId.systemDefault()).toLocalDate();

        boolean graceEnabled = readBool("loan_penalty_grace_period_enabled", true);
        int graceDays = readInt("loan_penalty_grace_period_days", 4);

        // Filter unpaid / overdue schedules
        List<LoanSchedule> unpaidOverdue = allSchedules.stream()
                .filter(s -> !"PAID".equalsIgnoreCase(s.getStatus()))
                .filter(s -> {
                    LocalDate dueDate = Instant.ofEpochMilli(s.getDueDate())
                            .atZone(ZoneId.systemDefault()).toLocalDate();
                    return dueDate.isBefore(refDate);
                })
                .sorted(Comparator.comparing(LoanSchedule::getInstallmentNo))
                .collect(Collectors.toList());

        // Reset unpaid penalty amounts for non-overdue or upcoming schedules
        for (LoanSchedule s : allSchedules) {
            if (!unpaidOverdue.contains(s)) {
                if (s.getPaidPenaltyAmount() == null || s.getPaidPenaltyAmount().compareTo(BigDecimal.ZERO) <= 0) {
                    s.setPenaltyAmount(BigDecimal.ZERO);
                    s.setInterestOfInterestAmount(BigDecimal.ZERO);
                }
            }
        }

        if (unpaidOverdue.isEmpty()) {
            return;
        }

        switch (method) {
            case COMPOUND_INTEREST_OF_INTEREST:
                applyCompoundInterestOfInterest(unpaidOverdue, refDate, graceEnabled, graceDays);
                break;
            case DAILY_PRORATED:
                applyDailyProrated(unpaidOverdue, refDate, graceEnabled, graceDays);
                break;
            case TIERED_BY_OVERDUE_MONTHS:
                applyTieredByOverdueMonths(unpaidOverdue, refDate, graceEnabled, graceDays);
                break;
            case TIERED_BY_DAYS_BRACKET:
                applyTieredByDaysBracket(unpaidOverdue, refDate, graceEnabled, graceDays);
                break;
            default:
                break;
        }
    }

    // ─── Method 1: COMPOUND_INTEREST_OF_INTEREST ──────────────────────────────

    private void applyCompoundInterestOfInterest(
            List<LoanSchedule> overdueSchedules, LocalDate refDate, boolean graceEnabled, int graceDays) {

        BigDecimal penaltyRate = readDecimal("loan_penalty_rate", 5.0);
        BigDecimal intOfIntRate = readDecimal("loan_interest_of_interest_rate", 2.0);

        // Reset overdue schedules first
        for (LoanSchedule s : overdueSchedules) {
            BigDecimal paidPen = s.getPaidPenaltyAmount() != null ? s.getPaidPenaltyAmount() : BigDecimal.ZERO;
            s.setPenaltyAmount(paidPen);
            s.setInterestOfInterestAmount(BigDecimal.ZERO);
        }

        // Sum overdue interest amounts
        BigDecimal totalOverdueInterest = BigDecimal.ZERO;
        boolean hasOverGrace = false;

        for (LoanSchedule s : overdueSchedules) {
            LocalDate dueDate = Instant.ofEpochMilli(s.getDueDate())
                    .atZone(ZoneId.systemDefault()).toLocalDate();
            long unpaidDays = ChronoUnit.DAYS.between(dueDate, refDate);
            if (!graceEnabled || unpaidDays > graceDays) {
                hasOverGrace = true;
            }
            totalOverdueInterest = totalOverdueInterest.add(s.getInterestAmount());
        }

        if (!hasOverGrace || totalOverdueInterest.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }

        // interestOfInterestAmount = totalOverdueInterest * (intOfIntRate / 100)
        BigDecimal interestOfInterest = totalOverdueInterest
                .multiply(intOfIntRate)
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

        // penaltyAmount = (totalOverdueInterest + interestOfInterest) * (penaltyRate / 100)
        BigDecimal penalty = totalOverdueInterest.add(interestOfInterest)
                .multiply(penaltyRate)
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

        // Apply to the latest overdue schedule (matching Vert.x design)
        LoanSchedule lastOverdue = overdueSchedules.get(overdueSchedules.size() - 1);
        BigDecimal existingPaid = lastOverdue.getPaidPenaltyAmount() != null ? lastOverdue.getPaidPenaltyAmount() : BigDecimal.ZERO;
        lastOverdue.setPenaltyAmount(penalty.max(existingPaid));
        lastOverdue.setInterestOfInterestAmount(interestOfInterest);
    }

    // ─── Method 2: DAILY_PRORATED ─────────────────────────────────────────────

    private void applyDailyProrated(
            List<LoanSchedule> overdueSchedules, LocalDate refDate, boolean graceEnabled, int graceDays) {

        BigDecimal monthlyPenaltyRate = readDecimal("loan_penalty_rate", 5.0);

        for (LoanSchedule s : overdueSchedules) {
            LocalDate dueDate = Instant.ofEpochMilli(s.getDueDate())
                    .atZone(ZoneId.systemDefault()).toLocalDate();
            long unpaidDays = ChronoUnit.DAYS.between(dueDate, refDate);

            if (unpaidDays <= 0 || (graceEnabled && unpaidDays <= graceDays)) {
                BigDecimal existingPaid = s.getPaidPenaltyAmount() != null ? s.getPaidPenaltyAmount() : BigDecimal.ZERO;
                s.setPenaltyAmount(existingPaid);
                s.setInterestOfInterestAmount(BigDecimal.ZERO);
                continue;
            }

            int daysInMonth = dueDate.lengthOfMonth();
            BigDecimal installmentTotal = s.getPrincipalAmount().add(s.getInterestAmount());

            // dailyRate = (penaltyRate / 100) / daysInMonth
            BigDecimal dailyRate = monthlyPenaltyRate
                    .divide(BigDecimal.valueOf(100), 10, RoundingMode.HALF_UP)
                    .divide(BigDecimal.valueOf(daysInMonth), 10, RoundingMode.HALF_UP);

            // penalty = installmentTotal * dailyRate * unpaidDays
            BigDecimal penalty = installmentTotal
                    .multiply(dailyRate)
                    .multiply(BigDecimal.valueOf(unpaidDays))
                    .setScale(2, RoundingMode.HALF_UP);

            BigDecimal existingPaid = s.getPaidPenaltyAmount() != null ? s.getPaidPenaltyAmount() : BigDecimal.ZERO;
            s.setPenaltyAmount(penalty.max(existingPaid));
            s.setInterestOfInterestAmount(BigDecimal.ZERO);
        }
    }

    // ─── Method 3: TIERED_BY_OVERDUE_MONTHS ───────────────────────────────────

    private void applyTieredByOverdueMonths(
            List<LoanSchedule> overdueSchedules, LocalDate refDate, boolean graceEnabled, int graceDays) {

        BigDecimal month1Rate = readDecimal("loan_penalty_month_1_rate", 8.0);
        BigDecimal month2Rate = readDecimal("loan_penalty_month_2_rate", 7.0);
        BigDecimal month3Rate = readDecimal("loan_penalty_month_3_rate", 6.0);
        BigDecimal month4Rate = readDecimal("loan_penalty_month_4_rate", 5.0);
        BigDecimal month5To7Rate = readDecimal("loan_penalty_month_5_7_rate", 4.0);
        BigDecimal month8To11Rate = readDecimal("loan_penalty_month_8_11_rate", 3.0);
        BigDecimal month12PlusRate = readDecimal("loan_penalty_month_12_plus_rate", 2.0);

        BigDecimal cumulativeBalance = BigDecimal.ZERO;

        for (int i = 0; i < overdueSchedules.size(); i++) {
            LoanSchedule s = overdueSchedules.get(i);
            LocalDate dueDate = Instant.ofEpochMilli(s.getDueDate())
                    .atZone(ZoneId.systemDefault()).toLocalDate();
            long unpaidDays = ChronoUnit.DAYS.between(dueDate, refDate);

            BigDecimal monthlyAmount = s.getPrincipalAmount().add(s.getInterestAmount());
            int lateMonthNumber = i + 1;

            BigDecimal rate;
            if (lateMonthNumber == 1 && graceEnabled && unpaidDays <= graceDays) {
                rate = BigDecimal.ZERO;
            } else {
                switch (lateMonthNumber) {
                    case 1:
                        rate = month1Rate;
                        break;
                    case 2:
                        rate = month2Rate;
                        break;
                    case 3:
                        rate = month3Rate;
                        break;
                    case 4:
                        rate = month4Rate;
                        break;
                    case 5:
                    case 6:
                    case 7:
                        rate = month5To7Rate;
                        break;
                    case 8:
                    case 9:
                    case 10:
                    case 11:
                        rate = month8To11Rate;
                        break;
                    default:
                        rate = month12PlusRate;
                        break;
                }
            }

            cumulativeBalance = cumulativeBalance.add(monthlyAmount);

            // penalty = round(cumulativeBalance * (rate / 100))
            BigDecimal penalty = cumulativeBalance
                    .multiply(rate)
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

            cumulativeBalance = cumulativeBalance.add(penalty);

            BigDecimal existingPaid = s.getPaidPenaltyAmount() != null ? s.getPaidPenaltyAmount() : BigDecimal.ZERO;
            s.setPenaltyAmount(penalty.max(existingPaid));
            s.setInterestOfInterestAmount(BigDecimal.ZERO);
        }
    }

    // ─── Method 4: TIERED_BY_DAYS_BRACKET ─────────────────────────────────────

    private void applyTieredByDaysBracket(
            List<LoanSchedule> overdueSchedules, LocalDate refDate, boolean graceEnabled, int graceDays) {

        BigDecimal bracket1To5 = readDecimal("loan_penalty_bracket_1_5_rate", 2.0);
        BigDecimal bracket6To15 = readDecimal("loan_penalty_bracket_6_15_rate", 5.0);
        BigDecimal bracket16To30 = readDecimal("loan_penalty_bracket_16_30_rate", 10.0);
        BigDecimal bracket31To60 = readDecimal("loan_penalty_bracket_31_60_rate", 15.0);
        BigDecimal bracketOver60 = readDecimal("loan_penalty_bracket_over_60_rate", 20.0);

        for (LoanSchedule s : overdueSchedules) {
            LocalDate dueDate = Instant.ofEpochMilli(s.getDueDate())
                    .atZone(ZoneId.systemDefault()).toLocalDate();
            long unpaidDays = ChronoUnit.DAYS.between(dueDate, refDate);

            if (unpaidDays <= 0 || (graceEnabled && unpaidDays <= graceDays)) {
                BigDecimal existingPaid = s.getPaidPenaltyAmount() != null ? s.getPaidPenaltyAmount() : BigDecimal.ZERO;
                s.setPenaltyAmount(existingPaid);
                s.setInterestOfInterestAmount(BigDecimal.ZERO);
                continue;
            }

            BigDecimal rate;
            if (unpaidDays <= 5) {
                rate = bracket1To5;
            } else if (unpaidDays <= 15) {
                rate = bracket6To15;
            } else if (unpaidDays <= 30) {
                rate = bracket16To30;
            } else if (unpaidDays <= 60) {
                rate = bracket31To60;
            } else {
                rate = bracketOver60;
            }

            BigDecimal monthlyAmount = s.getPrincipalAmount().add(s.getInterestAmount());
            BigDecimal penalty = monthlyAmount
                    .multiply(rate)
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

            BigDecimal existingPaid = s.getPaidPenaltyAmount() != null ? s.getPaidPenaltyAmount() : BigDecimal.ZERO;
            s.setPenaltyAmount(penalty.max(existingPaid));
            s.setInterestOfInterestAmount(BigDecimal.ZERO);
        }
    }
}
