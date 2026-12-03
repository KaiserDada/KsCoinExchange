package com.kaisa.kscoinexchange;

import org.bukkit.OfflinePlayer;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

/**
 * 兑换服务：把「校验 + 执行」封装起来，指令和 GUI 都调用这里。
 */
public final class ExchangeService {

    /** 兑换结果（Java 8 兼容：普通类代替 record）。 */
    public static final class Result {
        private final boolean success;
        private final String messageKey;
        private final Map<String, String> placeholders;
        private final ExchangeMath.Quote quote;

        private Result(boolean success, String messageKey, Map<String, String> placeholders, ExchangeMath.Quote quote) {
            this.success = success;
            this.messageKey = messageKey;
            this.placeholders = placeholders;
            this.quote = quote;
        }

        static Result fail(String key, Map<String, String> ph) {
            return new Result(false, key, ph, null);
        }

        static Result ok(ExchangeMath.Quote q, String key, Map<String, String> ph) {
            return new Result(true, key, ph, q);
        }

        public boolean success() {
            return success;
        }

        public String messageKey() {
            return messageKey;
        }

        public Map<String, String> placeholders() {
            return placeholders;
        }

        public ExchangeMath.Quote quote() {
            return quote;
        }
    }

    private final KsCoinExchangePlugin plugin;

    public ExchangeService(KsCoinExchangePlugin plugin) {
        this.plugin = plugin;
    }

    public boolean ready() {
        return plugin.economy().isReady();
    }

    /** 当前手续费百分比（如 5 表示 5%）。 */
    public int feePercent() {
        return (int) Math.round(plugin.fee() * 100);
    }

    /** 今日汇率。 */
    public int todayRate() {
        return plugin.rates().getRateOrRoll(LocalDate.now());
    }

    /** 金币 -> 点券。points = 想兑换的点券数。 */
    public Result coinToPoint(OfflinePlayer player, int points) {
        if (!ready()) {
            return Result.fail("economy-not-ready", Maps.of());
        }
        UUID id = player.getUniqueId();
        int rate = todayRate();
        ExchangeMath.Quote q;
        try {
            q = ExchangeMath.quoteCoinToPoint(points, rate);
        } catch (IllegalArgumentException e) {
            return Result.fail("not-a-number", Maps.of());
        }
        String limit = plugin.limits().check(id, q.points(), q.coinsPaid());
        if (limit != null) {
            return limitFail(id, limit);
        }
        long balance = plugin.economy().getCoins(player);
        if (balance < q.coinsPaid()) {
            return Result.fail("not-enough-coins", Maps.of(
                    "need", ExchangeMath.format(q.coinsPaid()),
                    "have", ExchangeMath.format(balance)));
        }
        if (!plugin.economy().takeCoins(player, q.coinsPaid())) {
            return Result.fail("transaction-failed", Maps.of());
        }
        if (!plugin.economy().givePoints(player, q.points())) {
            plugin.economy().giveCoins(player, q.coinsPaid()); // 回滚
            return Result.fail("transaction-failed", Maps.of());
        }
        plugin.limits().record(id, q.points(), q.coinsPaid());
        return Result.ok(q, "success-coin-to-point", Maps.of(
                "paid", ExchangeMath.format(q.coinsPaid()),
                "got", ExchangeMath.format(q.points()),
                "rate", ExchangeMath.format(rate)));
    }

    /** 点券 -> 金币。points = 想兑换的点券数。 */
    public Result pointToCoin(OfflinePlayer player, int points) {
        if (!ready()) {
            return Result.fail("economy-not-ready", Maps.of());
        }
        UUID id = player.getUniqueId();
        int rate = todayRate();
        double fee = plugin.fee();
        ExchangeMath.Quote q;
        try {
            q = ExchangeMath.quotePointToCoin(points, rate, fee);
        } catch (IllegalArgumentException e) {
            return Result.fail("not-a-number", Maps.of());
        }
        String limit = plugin.limits().check(id, q.points(), 0);
        if (limit != null) {
            return limitFail(id, limit);
        }
        int balance = plugin.economy().getPoints(player);
        if (balance < q.points()) {
            return Result.fail("not-enough-points", Maps.of(
                    "need", ExchangeMath.format(q.points()),
                    "have", ExchangeMath.format(balance)));
        }
        if (!plugin.economy().takePoints(player, q.points())) {
            return Result.fail("transaction-failed", Maps.of());
        }
        if (!plugin.economy().giveCoins(player, q.coinsReceived())) {
            plugin.economy().givePoints(player, q.points()); // 回滚
            return Result.fail("transaction-failed", Maps.of());
        }
        plugin.limits().record(id, q.points(), 0);
        return Result.ok(q, "success-point-to-coin", Maps.of(
                "paid", ExchangeMath.format(q.points()),
                "got", ExchangeMath.format(q.coinsReceived()),
                "rate", ExchangeMath.format(rate),
                "fee", String.valueOf(feePercent()),
                "feeamt", ExchangeMath.format(q.feeAmount())));
    }

    private Result limitFail(UUID id, String kind) {
        DailyLimitTracker.Limits l = plugin.limits().getLimits();
        if ("coins".equals(kind)) {
            return Result.fail("daily-limit-reached-coins", Maps.of(
                    "used", ExchangeMath.format(plugin.limits().usedCoins(id)),
                    "limit", ExchangeMath.format(l.coinsPerDay())));
        }
        return Result.fail("daily-limit-reached", Maps.of(
                "used", ExchangeMath.format(plugin.limits().usedPoints(id)),
                "limit", ExchangeMath.format(l.pointsPerDay())));
    }
}
