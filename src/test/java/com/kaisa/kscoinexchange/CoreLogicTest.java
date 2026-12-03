package com.kaisa.kscoinexchange;

import org.junit.Test;

import java.time.LocalDate;
import java.util.Random;

import static org.junit.Assert.*;

public class CoreLogicTest {

    // ------------------------------------------------------------------
    // RateManager
    // ------------------------------------------------------------------

    @Test
    public void rateStaysWithinRange() {
        RateManager rm = new RateManager(800, 1200, 28);
        for (int i = 0; i < 500; i++) {
            LocalDate d = LocalDate.of(2026, 1, 1).plusDays(i);
            int r = rm.ensureToday(d).rate();
            assertTrue("rate in range: " + r, r >= 800 && r <= 1200);
        }
    }

    @Test
    public void sameDayReturnsSameRate() {
        RateManager rm = new RateManager(800, 1200, 28, new Random(42));
        LocalDate d = LocalDate.of(2026, 3, 15);
        int a = rm.ensureToday(d).rate();
        int b = rm.ensureToday(d).rate();
        assertEquals(a, b);
    }

    @Test
    public void manualSetIsNotOverwrittenByRoll() {
        RateManager rm = new RateManager(800, 1200, 28, new Random(1));
        LocalDate d = LocalDate.of(2026, 3, 15);
        rm.setToday(d, 999);
        assertEquals(999, rm.ensureToday(d).rate());
        assertTrue(rm.get(d).get().manual());
    }

    @Test
    public void rerollIgnoresManual() {
        RateManager rm = new RateManager(800, 1200, 28, new Random(1));
        LocalDate d = LocalDate.of(2026, 3, 15);
        rm.setToday(d, 999);
        RateEntry e = rm.rerollToday(d);
        assertFalse(e.manual());
        assertTrue(e.rate() >= 800 && e.rate() <= 1200);
    }

    @Test
    public void historyTrimmedToDays() {
        RateManager rm = new RateManager(800, 1200, 5);
        for (int i = 0; i < 20; i++) {
            rm.ensureToday(LocalDate.of(2026, 1, 1).plusDays(i));
        }
        assertEquals(5, rm.size());
        // 保留的是最近的 5 天
        assertEquals(LocalDate.of(2026, 1, 16), rm.getAll().get(0).date());
        assertEquals(LocalDate.of(2026, 1, 20), rm.getAll().get(4).date());
    }

    @Test
    public void recentReturnsNewestFirst() {
        RateManager rm = new RateManager(800, 1200, 28, new Random(1));
        LocalDate base = LocalDate.of(2026, 5, 1);
        for (int i = 0; i < 10; i++) {
            rm.ensureToday(base.plusDays(i));
        }
        java.util.List<RateEntry> recent = rm.getRecent(3, base.plusDays(9));
        assertEquals(3, recent.size());
        assertEquals(base.plusDays(9), recent.get(0).date());
        assertEquals(base.plusDays(7), recent.get(2).date());
    }

    @Test
    public void rangeChangeDoesNotAlterToday() {
        RateManager rm = new RateManager(800, 1200, 28, new Random(7));
        LocalDate d = LocalDate.of(2026, 3, 15);
        int before = rm.ensureToday(d).rate();
        rm.setRange(1, 2);
        assertEquals(before, rm.ensureToday(d).rate());
        // 但下一天会落在新区间
        int next = rm.ensureToday(d.plusDays(1)).rate();
        assertTrue(next >= 1 && next <= 2);
    }

    @Test
    public void minEqualsMaxAlwaysReturnsThat() {
        RateManager rm = new RateManager(1000, 1000, 28);
        for (int i = 0; i < 50; i++) {
            assertEquals(1000, rm.ensureToday(LocalDate.of(2026, 1, 1).plusDays(i)).rate());
        }
    }

    @Test(expected = IllegalArgumentException.class)
    public void invalidRangeRejected() {
        new RateManager(1200, 800, 28);
    }

    @Test(expected = IllegalArgumentException.class)
    public void zeroRateRejected() {
        new RateEntry(LocalDate.now(), 0, false);
    }

    // ------------------------------------------------------------------
    // ExchangeMath
    // ------------------------------------------------------------------

    @Test
    public void coinToPointNoFee() {
        ExchangeMath.Quote q = ExchangeMath.quoteCoinToPoint(10, 1000);
        assertEquals(10_000L, q.coinsPaid());
        assertEquals(0L, q.coinsReceived());
        assertEquals(0L, q.feeAmount());
        assertEquals(ExchangeMath.Direction.COIN_TO_POINT, q.direction());
    }

    @Test
    public void pointToCoinAppliesFivePercentFee() {
        ExchangeMath.Quote q = ExchangeMath.quotePointToCoin(10, 1000, 0.05);
        assertEquals(10_000L * 0.95, q.coinsReceived(), 0.001); // 9500
        assertEquals(500L, q.feeAmount());
    }

    @Test
    public void pointToCoinFeeRoundsDownToProtectServer() {
        // 1 点券 * 1000 * 0.95 = 950 整数
        assertEquals(950L, ExchangeMath.quotePointToCoin(1, 1000, 0.05).coinsReceived());
        // 3 点券 * 999 * 0.95 = 2847.15 -> round -> 2847
        assertEquals(2847L, ExchangeMath.quotePointToCoin(3, 999, 0.05).coinsReceived());
    }

    @Test
    public void zeroFeeGivesFullAmount() {
        assertEquals(1234L, ExchangeMath.quotePointToCoin(1, 1234, 0.0).coinsReceived());
    }

    @Test(expected = IllegalArgumentException.class)
    public void negativePointsRejected() {
        ExchangeMath.quoteCoinToPoint(-1, 1000);
    }

    @Test(expected = IllegalArgumentException.class)
    public void feeOneOrMoreRejected() {
        ExchangeMath.quotePointToCoin(1, 1000, 1.0);
    }

    @Test
    public void parsePointsHandlesFormats() {
        assertEquals(5, ExchangeMath.parsePoints("5"));
        assertEquals(1000, ExchangeMath.parsePoints("1,000"));
        assertEquals(1000, ExchangeMath.parsePoints(" 1000 "));
        assertEquals(-1, ExchangeMath.parsePoints("abc"));
        assertEquals(-1, ExchangeMath.parsePoints(""));
        assertEquals(-1, ExchangeMath.parsePoints("0"));
        assertEquals(-1, ExchangeMath.parsePoints("-5"));
        assertEquals(-1, ExchangeMath.parsePoints("1.5"));
        assertEquals(-1, ExchangeMath.parsePoints(null));
    }

    @Test
    public void formatUsesThousandsSeparator() {
        assertEquals("1,234,567", ExchangeMath.format(1234567));
        assertEquals("0", ExchangeMath.format(0));
    }

    @Test
    public void largeAmountsDoNotOverflowInt() {
        // 2,000,000 点券 * 1000 = 2e9，超过 int 范围，必须用 long
        ExchangeMath.Quote q = ExchangeMath.quoteCoinToPoint(2_000_000, 1000);
        assertEquals(2_000_000_000L, q.coinsPaid());
    }

    // ------------------------------------------------------------------
    // DailyLimitTracker
    // ------------------------------------------------------------------

    @Test
    public void unlimitedWhenZero() {
        DailyLimitTracker t = new DailyLimitTracker(LocalDate.now(), new DailyLimitTracker.Limits(0, 0));
        assertNull(t.check(java.util.UUID.randomUUID(), 999_999, 999_999_999L));
    }

    @Test
    public void pointsLimitBlocks() {
        java.util.UUID id = java.util.UUID.randomUUID();
        DailyLimitTracker t = new DailyLimitTracker(LocalDate.now(), new DailyLimitTracker.Limits(100, 0));
        assertNull(t.check(id, 60, 0));
        t.record(id, 60, 0);
        assertNull(t.check(id, 40, 0));
        t.record(id, 40, 0);
        assertEquals("points", t.check(id, 1, 0));
        assertNull(t.check(id, 0, 0)); // 0 永远允许
    }

    @Test
    public void coinsLimitBlocks() {
        java.util.UUID id = java.util.UUID.randomUUID();
        DailyLimitTracker t = new DailyLimitTracker(LocalDate.now(), new DailyLimitTracker.Limits(0, 5000));
        assertNull(t.check(id, 1, 5000));
        t.record(id, 1, 5000);
        assertEquals("coins", t.check(id, 1, 1));
    }

    @Test
    public void sameDayUsageBlocksThenRollingDayResets() {
        java.util.UUID id = java.util.UUID.randomUUID();
        LocalDate today = LocalDate.now();
        DailyLimitTracker t = new DailyLimitTracker(today, new DailyLimitTracker.Limits(10, 0));
        // 同一天内：记满 10 点券后再兑换会被拒绝
        t.record(id, 10, 0);
        assertEquals("points", t.check(id, 1, 0));
        // 跨天后：用量清零，可以继续兑换
        t.rollDay(today.plusDays(1));
        assertNull(t.check(id, 1, 0));
        assertEquals(0, t.usedPoints(id));
    }

    @Test
    public void rollingBackwardsDoesNotReset() {
        java.util.UUID id = java.util.UUID.randomUUID();
        LocalDate today = LocalDate.now();
        DailyLimitTracker t = new DailyLimitTracker(today, new DailyLimitTracker.Limits(10, 0));
        t.record(id, 10, 0);
        t.rollDay(today.minusDays(1)); // 往回拨不应该清零
        assertEquals(10, t.usedPoints(id));
    }

    @Test
    public void limitsCanBeChangedAtRuntime() {
        java.util.UUID id = java.util.UUID.randomUUID();
        DailyLimitTracker t = new DailyLimitTracker(LocalDate.now(), new DailyLimitTracker.Limits(10, 0));
        t.record(id, 10, 0);
        assertEquals("points", t.check(id, 1, 0));
        t.setLimits(new DailyLimitTracker.Limits(0, 0));
        assertNull(t.check(id, 1, 0));
    }

    @Test
    public void differentPlayersIndependent() {
        java.util.UUID a = java.util.UUID.randomUUID(), b = java.util.UUID.randomUUID();
        DailyLimitTracker t = new DailyLimitTracker(LocalDate.now(), new DailyLimitTracker.Limits(10, 0));
        t.record(a, 10, 0);
        assertEquals("points", t.check(a, 1, 0));
        assertNull(t.check(b, 10, 0));
    }

    // ------------------------------------------------------------------
    // ticksUntil
    // ------------------------------------------------------------------

    @Test
    public void ticksUntilIsPositiveAndRoughlyCorrect() {
        long ticks = KsCoinExchangePlugin.ticksUntil("04:00");
        assertTrue(ticks > 0);
        assertTrue(ticks <= 24L * 60 * 60 * 20);
    }

    @Test
    public void ticksUntilBadFormatFallsBack() {
        assertTrue(KsCoinExchangePlugin.ticksUntil("garbage") > 0);
    }
}
