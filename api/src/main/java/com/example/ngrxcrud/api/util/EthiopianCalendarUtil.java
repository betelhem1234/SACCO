package com.example.ngrxcrud.api.util;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;

/**
 * Utility for bidirectional conversions between Gregorian Calendar (GC)
 * and Ethiopian Calendar (EC), as well as Ethiopian date formatting.
 */
public final class EthiopianCalendarUtil {

    private EthiopianCalendarUtil() {
    }

    public static final String[] MONTH_NAMES = {
            "",
            "Meskerem", "Tikimt", "Hidar", "Tahsas",
            "Tir", "Yakatit", "Magabit", "Miazia",
            "Ginbot", "Sene", "Hamle", "Nehase", "Pagume"
    };

    public static class EthiopianDate {
        private final int year;
        private final int month;
        private final int day;

        public EthiopianDate(int year, int month, int day) {
            this.year = year;
            this.month = month;
            this.day = day;
        }

        public int getYear() {
            return year;
        }

        public int getMonth() {
            return month;
        }

        public int getDay() {
            return day;
        }

        public String getMonthName() {
            if (month >= 1 && month <= 13) {
                return MONTH_NAMES[month];
            }
            return "Month " + month;
        }

        /**
         * Human-readable formatted string, e.g. "Meskerem 15, 2017 EC (15/01/2017)"
         */
        public String format() {
            return String.format("%s %d, %d EC (%02d/%02d/%04d)",
                    getMonthName(), day, year, day, month, year);
        }

        /**
         * Short date string, e.g. "2017-01-15"
         */
        public String toIsoDateString() {
            return String.format("%04d-%02d-%02d", year, month, day);
        }

        @Override
        public String toString() {
            return format();
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            EthiopianDate that = (EthiopianDate) o;
            return year == that.year && month == that.month && day == that.day;
        }

        @Override
        public int hashCode() {
            return Objects.hash(year, month, day);
        }
    }

    /**
     * Converts a Gregorian date (year, month, day) to a Julian Day Number (JDN).
     */
    public static long gregorianToJDN(int year, int month, int day) {
        int a = (14 - month) / 12;
        int y = year + 4800 - a;
        int m = month + 12 * a - 3;
        return day + (153 * m + 2) / 5 + 365L * y + y / 4 - y / 100 + y / 400 - 32045;
    }

    public static long localDateToJDN(LocalDate date) {
        return gregorianToJDN(date.getYear(), date.getMonthValue(), date.getDayOfMonth());
    }

    /**
     * Converts a Julian Day Number (JDN) to Gregorian LocalDate.
     */
    public static LocalDate jdnToGregorian(long jdn) {
        long a = jdn + 32044;
        long b = (4 * a + 3) / 146097;
        long c = a - (146097 * b) / 4;
        long d = (4 * c + 3) / 1461;
        long e = c - (1461 * d) / 4;
        long m = (5 * e + 2) / 153;
        int day = (int) (e - (153 * m + 2) / 5 + 1);
        int month = (int) (m + 3 - 12 * (m / 10));
        int year = (int) (100 * b + d - 4800 + m / 10);
        return LocalDate.of(year, month, day);
    }

    /**
     * Calculates the JDN of an Ethiopian Calendar date (year, month, day).
     * Meskerem 1 JDN offset formula: JDN = 1723856 + 365 * Y + floor(Y / 4).
     */
    public static long ethiopianToJDN(int year, int month, int day) {
        long meskerem1 = 1723856L + 365L * year + (year / 4);
        return meskerem1 + (month - 1) * 30L + (day - 1);
    }

    /**
     * Converts an Ethiopian Calendar date to Gregorian LocalDate.
     */
    public static LocalDate ethiopianToGregorian(int year, int month, int day) {
        long jdn = ethiopianToJDN(year, month, day);
        return jdnToGregorian(jdn);
    }

    public static LocalDate ethiopianToGregorian(EthiopianDate ethDate) {
        return ethiopianToGregorian(ethDate.getYear(), ethDate.getMonth(), ethDate.getDay());
    }

    /**
     * Converts a Julian Day Number (JDN) to an Ethiopian Calendar date.
     */
    public static EthiopianDate jdnToEthiopian(long jdn) {
        int year = (int) Math.floor((jdn - 1723856L) / 365.25);
        while (ethiopianToJDN(year + 1, 1, 1) <= jdn) {
            year++;
        }
        while (ethiopianToJDN(year, 1, 1) > jdn) {
            year--;
        }
        int dayOfYear = (int) (jdn - ethiopianToJDN(year, 1, 1));
        int month = (dayOfYear / 30) + 1;
        int day = (dayOfYear % 30) + 1;
        return new EthiopianDate(year, month, day);
    }

    /**
     * Converts a Gregorian LocalDate to an Ethiopian Calendar date.
     */
    public static EthiopianDate gregorianToEthiopian(LocalDate date) {
        long jdn = localDateToJDN(date);
        return jdnToEthiopian(jdn);
    }

    /**
     * Converts an epoch millisecond timestamp to an Ethiopian Calendar date in the given or default zone.
     */
    public static EthiopianDate epochMillisToEthiopian(long millis, ZoneId zoneId) {
        LocalDate date = Instant.ofEpochMilli(millis).atZone(zoneId != null ? zoneId : ZoneId.systemDefault()).toLocalDate();
        return gregorianToEthiopian(date);
    }

    public static EthiopianDate epochMillisToEthiopian(long millis) {
        return epochMillisToEthiopian(millis, ZoneId.systemDefault());
    }
}
