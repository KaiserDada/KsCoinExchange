package com.kaisa.kscoinexchange;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 每日转换限额跟踪。按服务器日期滚动，跨天自动清零。限额为 0 表示不限制。
 */
public final class DailyLimitTracker {

    /** 每日限额配置（Java 8 兼容：普通类代替 record）。 */
    public static final class Limits {
        public static final Limits UNLIMITED = new Limits(0, 0);

        private final int pointsPerDay;
        private final long coinsPerDay;

        public Limits(int pointsPerDay, long coinsPerDay) {
            this.pointsPerDay = pointsPerDay;
            this.coinsPerDay = coinsPerDay;
        }

        public int pointsPerDay() {
            return pointsPerDay;
        }

        public long coinsPerDay() {
            return coinsPerDay;
        }
    }

    private static final class Usage {
        static final Usage ZERO = new Usage(0, 0);

        final int points;
        final long coins;

        Usage(int points, long coins) {
            this.points = points;
            this.coins = coins;
        }

        Usage add(Usage o) {
            return new Usage(points + o.points, coins + o.coins);
        }
    }

    private final Map<UUID, Usage> usage = new HashMap<>();
    private LocalDate currentDay;
    private Limits limits;

    public DailyLimitTracker(LocalDate today, Limits limits) {
        this.currentDay = today;
        this.limits = limits == null ? Limits.UNLIMITED : limits;
    }

    public void setLimits(Limits limits) {
        this.limits = limits == null ? Limits.UNLIMITED : limits;
    }

    public Limits getLimits() {
        return limits;
    }

    public LocalDate currentDay() {
        return currentDay;
    }

    /** 日期前进时清零（往回拨不会清零）。 */
    public void rollDay(LocalDate today) {
        if (today.isAfter(currentDay)) {
            currentDay = today;
            usage.clear();
        }
    }

    /** 记录一次兑换用量（调用前应先用 check 校验）。不会自动滚动日期。 */
    public void record(UUID player, int points, long coins) {
        Usage add = new Usage(points, coins);
        Usage old = usage.get(player);
        usage.put(player, old == null ? add : old.add(add));
    }

    public int usedPoints(UUID player) {
        Usage u = usage.get(player);
        return u == null ? 0 : u.points;
    }

    public long usedCoins(UUID player) {
        Usage u = usage.get(player);
        return u == null ? 0 : u.coins;
    }

    /** 校验本次兑换是否超出每日限额。会先以"今天"滚动日期。 */
    public String check(UUID player, int points, long coins) {
        rollDay(LocalDate.now());
        if (limits.pointsPerDay() > 0) {
            if (usedPoints(player) + points > limits.pointsPerDay()) {
                return "points";
            }
        }
        if (limits.coinsPerDay() > 0) {
            if (usedCoins(player) + coins > limits.coinsPerDay()) {
                return "coins";
            }
        }
        return null;
    }
}
