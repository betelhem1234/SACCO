package com.example.ngrxcrud.api.util;

import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import java.time.Month;
import java.time.YearMonth;
import static org.junit.jupiter.api.Assertions.*;

public class EthiopianCalendarUtilTest {

    public static void main(String[] args) {
        EthiopianCalendarUtilTest t = new EthiopianCalendarUtilTest();
        t.testMeskerem1Conversion();
        t.testEthiopianCalendarSkippingPagume();
        t.testGregorianDay30FebruaryOverflow();
        t.testGregorianDay31MonthOverflow();
        System.out.println("ALL_CALENDAR_TESTS_PASSED_SUCCESSFULLY");
    }

    @Test
    public void testMeskerem1Conversion() {
        // Sep 12, 2023 was Meskerem 1, 2016 EC
        LocalDate gcDate = LocalDate.of(2023, Month.SEPTEMBER, 12);
        EthiopianCalendarUtil.EthiopianDate ethDate = EthiopianCalendarUtil.gregorianToEthiopian(gcDate);
        assertEquals(2016, ethDate.getYear());
        assertEquals(1, ethDate.getMonth());
        assertEquals(1, ethDate.getDay());
        assertEquals("Meskerem", ethDate.getMonthName());

        LocalDate backToGc = EthiopianCalendarUtil.ethiopianToGregorian(2016, 1, 1);
        assertEquals(gcDate, backToGc);
    }

    @Test
    public void testEthiopianCalendarSkippingPagume() {
        // Disbursed on Hamle 15, 2016 (month 11, day 15)
        int currEthYear = 2016;
        int currEthMonth = 11;
        int currEthDay = 15;

        // Next month: Nehase 15, 2016 (month 12)
        currEthMonth++;
        if (currEthMonth > 12) {
            currEthMonth = 1;
            currEthYear++;
        }
        assertEquals(12, currEthMonth);
        assertEquals(2016, currEthYear);

        // Next month: jumps Pagume (13) directly to Meskerem 15, 2017 (month 1)
        currEthMonth++;
        if (currEthMonth > 12) {
            currEthMonth = 1;
            currEthYear++;
        }
        assertEquals(1, currEthMonth);
        assertEquals(2017, currEthYear);

        // Ensure date can be converted back to Gregorian
        LocalDate gcDate = EthiopianCalendarUtil.ethiopianToGregorian(currEthYear, currEthMonth, currEthDay);
        assertNotNull(gcDate);
    }

    @Test
    public void testGregorianDay30FebruaryOverflow() {
        // Disbursed on Jan 30, 2025 (non-leap year)
        LocalDate startDate = LocalDate.of(2025, Month.JANUARY, 30);
        int targetDay = 30;

        // Month 1: Feb 2025 (28 days) -> overflows by 2 days into March 2
        YearMonth ymFeb = YearMonth.from(startDate).plusMonths(1);
        assertEquals(Month.FEBRUARY, ymFeb.getMonth());
        int overflowDays = targetDay - ymFeb.lengthOfMonth(); // 30 - 28 = 2
        LocalDate due1 = ymFeb.plusMonths(1).atDay(overflowDays);
        assertEquals(LocalDate.of(2025, Month.MARCH, 2), due1);

        // Month 2: Mar 2025 (31 days) -> regular payment on March 30
        YearMonth ymMar = YearMonth.from(startDate).plusMonths(2);
        LocalDate due2 = ymMar.atDay(targetDay);
        assertEquals(LocalDate.of(2025, Month.MARCH, 30), due2);
    }

    @Test
    public void testGregorianDay31MonthOverflow() {
        // Disbursed on March 31, 2025
        LocalDate startDate = LocalDate.of(2025, Month.MARCH, 31);
        int targetDay = 31;

        // Month 1: April 2025 (30 days) -> overflows by 1 day to May 1
        YearMonth ymApr = YearMonth.from(startDate).plusMonths(1);
        assertEquals(Month.APRIL, ymApr.getMonth());
        int overflow1 = targetDay - ymApr.lengthOfMonth(); // 31 - 30 = 1
        LocalDate due1 = ymApr.plusMonths(1).atDay(overflow1);
        assertEquals(LocalDate.of(2025, Month.MAY, 1), due1);

        // Month 2: May 2025 (31 days) -> regular payment on May 31
        YearMonth ymMay = YearMonth.from(startDate).plusMonths(2);
        LocalDate due2 = ymMay.atDay(targetDay);
        assertEquals(LocalDate.of(2025, Month.MAY, 31), due2);
    }
}
