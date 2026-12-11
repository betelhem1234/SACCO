package com.example.ngrxcrud.api.service;

import com.example.ngrxcrud.api.model.LoanPenaltyMethod;
import com.example.ngrxcrud.api.model.LoanSchedule;
import com.example.ngrxcrud.api.model.Setting;
import com.example.ngrxcrud.api.repository.SettingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LoanPenaltyCalculatorServiceTest {

    @Mock
    private SettingRepository settingRepository;

    @InjectMocks
    private LoanPenaltyCalculatorService calculatorService;

    private Map<String, String> settingsMap;

    @BeforeEach
    void setUp() {
        settingsMap = new HashMap<>();
        when(settingRepository.findByKey(anyString())).thenAnswer(inv -> {
            String key = inv.getArgument(0);
            if (settingsMap.containsKey(key)) {
                Setting s = new Setting();
                s.setKey(key);
                s.setValue(settingsMap.get(key));
                return Optional.of(s);
            }
            return Optional.empty();
        });
    }

    private LoanSchedule createSchedule(int installmentNo, LocalDate dueDate, double principal, double interest) {
        LoanSchedule s = new LoanSchedule();
        s.setId(UUID.randomUUID());
        s.setInstallmentNo(installmentNo);
        s.setDueDate(dueDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli());
        s.setPrincipalAmount(BigDecimal.valueOf(principal));
        s.setInterestAmount(BigDecimal.valueOf(interest));
        s.setTotalAmount(BigDecimal.valueOf(principal + interest));
        s.setPaidAmount(BigDecimal.ZERO);
        s.setPaidPenaltyAmount(BigDecimal.ZERO);
        s.setStatus("PENDING");
        return s;
    }

    @Test
    void testDailyProratedWithGracePeriod() {
        settingsMap.put("loan_penalty_calculation_method", "DAILY_PRORATED");
        settingsMap.put("loan_penalty_grace_period_enabled", "true");
        settingsMap.put("loan_penalty_grace_period_days", "4");
        settingsMap.put("loan_penalty_rate", "5.0"); // 5% per month

        LocalDate dueDate = LocalDate.of(2026, 8, 1); // August (31 days)
        // Schedule 1: 3 days late -> within 4-day grace period -> penalty should be 0
        LoanSchedule s1 = createSchedule(1, dueDate, 1000.0, 100.0);
        long refDateMsWithinGrace = dueDate.plusDays(3).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();

        calculatorService.recalculate(List.of(s1), refDateMsWithinGrace);
        assertEquals(0, s1.getPenaltyAmount().compareTo(BigDecimal.ZERO));

        // Schedule 2: 10 days late -> after grace period -> penalty calculated:
        // monthly = 1100, daysInMonth = 31, dailyRate = (0.05) / 31, unpaidDays = 10
        // expected = 1100 * (0.05 / 31) * 10 = 17.74
        long refDateMsPastGrace = dueDate.plusDays(10).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        calculatorService.recalculate(List.of(s1), refDateMsPastGrace);

        assertEquals(new BigDecimal("17.74"), s1.getPenaltyAmount());
    }

    @Test
    void testCompoundInterestOfInterest() {
        settingsMap.put("loan_penalty_calculation_method", "COMPOUND_INTEREST_OF_INTEREST");
        settingsMap.put("loan_penalty_rate", "5.0"); // 5% penalty
        settingsMap.put("loan_interest_of_interest_rate", "2.0"); // 2% int-of-int
        settingsMap.put("loan_penalty_grace_period_enabled", "false");

        LocalDate dueDate1 = LocalDate.of(2026, 6, 1);
        LocalDate dueDate2 = LocalDate.of(2026, 7, 1);
        LoanSchedule s1 = createSchedule(1, dueDate1, 1000.0, 200.0);
        LoanSchedule s2 = createSchedule(2, dueDate2, 1000.0, 200.0);

        long refDate = LocalDate.of(2026, 8, 1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        calculatorService.recalculate(List.of(s1, s2), refDate);

        // Total overdue interest = 200 + 200 = 400
        // Interest of interest = 400 * 0.02 = 8.00
        // Penalty = (400 + 8.00) * 0.05 = 20.40
        // Applied to last overdue schedule (s2)
        assertEquals(0, s1.getPenaltyAmount().compareTo(BigDecimal.ZERO));
        assertEquals(0, s1.getInterestOfInterestAmount().compareTo(BigDecimal.ZERO));

        assertEquals(new BigDecimal("20.40"), s2.getPenaltyAmount());
        assertEquals(new BigDecimal("8.00"), s2.getInterestOfInterestAmount());
    }

    @Test
    void testTieredByOverdueMonths() {
        settingsMap.put("loan_penalty_calculation_method", "TIERED_BY_OVERDUE_MONTHS");
        settingsMap.put("loan_penalty_month_1_rate", "8.0");
        settingsMap.put("loan_penalty_month_2_rate", "7.0");
        settingsMap.put("loan_penalty_grace_period_enabled", "true");
        settingsMap.put("loan_penalty_grace_period_days", "4");

        LocalDate dueDate1 = LocalDate.of(2026, 6, 1);
        LocalDate dueDate2 = LocalDate.of(2026, 7, 1);
        LoanSchedule s1 = createSchedule(1, dueDate1, 1000.0, 100.0); // monthly = 1100
        LoanSchedule s2 = createSchedule(2, dueDate2, 1000.0, 100.0); // monthly = 1100

        long refDate = LocalDate.of(2026, 8, 1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        calculatorService.recalculate(List.of(s1, s2), refDate);

        // Month 1 (s1): cumulative = 1100, rate = 8% -> penalty = 88.00, cumulative becomes 1188.00
        assertEquals(new BigDecimal("88.00"), s1.getPenaltyAmount());

        // Month 2 (s2): cumulative = 1188 + 1100 = 2288, rate = 7% -> penalty = 2288 * 0.07 = 160.16
        assertEquals(new BigDecimal("160.16"), s2.getPenaltyAmount());
    }

    @Test
    void testTieredByDaysBracket() {
        settingsMap.put("loan_penalty_calculation_method", "TIERED_BY_DAYS_BRACKET");
        settingsMap.put("loan_penalty_bracket_1_5_rate", "2.0");
        settingsMap.put("loan_penalty_bracket_6_15_rate", "5.0");
        settingsMap.put("loan_penalty_bracket_16_30_rate", "10.0");
        settingsMap.put("loan_penalty_grace_period_enabled", "false");

        LocalDate refDate = LocalDate.of(2026, 8, 1);
        long refDateMs = refDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();

        // 3 days overdue -> bracket 1-5 (2%)
        LoanSchedule s1 = createSchedule(1, refDate.minusDays(3), 1000.0, 100.0);
        // 10 days overdue -> bracket 6-15 (5%)
        LoanSchedule s2 = createSchedule(2, refDate.minusDays(10), 1000.0, 100.0);
        // 20 days overdue -> bracket 16-30 (10%)
        LoanSchedule s3 = createSchedule(3, refDate.minusDays(20), 1000.0, 100.0);

        calculatorService.recalculate(List.of(s1, s2, s3), refDateMs);

        // monthly = 1100
        assertEquals(new BigDecimal("22.00"), s1.getPenaltyAmount()); // 1100 * 0.02
        assertEquals(new BigDecimal("55.00"), s2.getPenaltyAmount()); // 1100 * 0.05
        assertEquals(new BigDecimal("110.00"), s3.getPenaltyAmount()); // 1100 * 0.10
    }
}
