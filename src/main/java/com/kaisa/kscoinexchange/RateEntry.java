package com.kaisa.kscoinexchange;

import java.time.LocalDate;
import java.util.Objects;

/**
 * 某一天的汇率记录（Java 8 兼容：普通类代替 record）。
 */
public final class RateEntry {

    private final LocalDate date;
    private final int rate;
    private final boolean manual;

    public RateEntry(LocalDate date, int rate, boolean manual) {
        if (date == null) throw new IllegalArgumentException("date");
        if (rate <= 0) throw new IllegalArgumentException("rate must be positive: " + rate);
        this.date = date;
        this.rate = rate;
        this.manual = manual;
    }

    public LocalDate date() {
        return date;
    }

    public int rate() {
        return rate;
    }

    public boolean manual() {
        return manual;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof RateEntry)) return false;
        RateEntry that = (RateEntry) o;
        return rate == that.rate && manual == that.manual && date.equals(that.date);
    }

    @Override
    public int hashCode() {
        return Objects.hash(date, rate, manual);
    }

    @Override
    public String toString() {
        return "RateEntry[" + date + "|" + rate + "|" + manual + "]";
    }
}
