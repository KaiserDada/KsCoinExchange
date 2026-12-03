package com.kaisa.kscoinexchange;

/**
 * 兑换计算（纯逻辑，不依赖 Bukkit）。
 *
 * <p>约定：
 * <ul>
 *   <li>所有兑换以「点券」为单位输入：玩家输入想兑换的点券数 n。</li>
 *   <li>金币 -> 点券：消耗 n * rate 金币，得到 n 点券。无手续费。</li>
 *   <li>点券 -> 金币：消耗 n 点券，得到 round(n * rate * (1 - fee)) 金币。</li>
 * </ul>
 */
public final class ExchangeMath {

    private ExchangeMath() {
    }

    /** 兑换方向。 */
    public enum Direction {
        COIN_TO_POINT("金币 → 点券"),
        POINT_TO_COIN("点券 → 金币");

        private final String displayName;

        Direction(String displayName) {
            this.displayName = displayName;
        }

        public String displayName() {
            return displayName;
        }
    }

    /** 一次兑换的报价（Java 8 兼容：普通类代替 record）。 */
    public static final class Quote {
        private final Direction direction;
        private final int points;
        private final int rate;
        private final double fee;
        private final long coinsPaid;
        private final long coinsReceived;
        private final long feeAmount;

        Quote(Direction direction, int points, int rate, double fee, long coinsPaid, long coinsReceived, long feeAmount) {
            this.direction = direction;
            this.points = points;
            this.rate = rate;
            this.fee = fee;
            this.coinsPaid = coinsPaid;
            this.coinsReceived = coinsReceived;
            this.feeAmount = feeAmount;
        }

        public Direction direction() {
            return direction;
        }

        public int points() {
            return points;
        }

        public int rate() {
            return rate;
        }

        public double fee() {
            return fee;
        }

        public long coinsPaid() {
            return coinsPaid;
        }

        public long coinsReceived() {
            return coinsReceived;
        }

        public long feeAmount() {
            return feeAmount;
        }
    }

    /** 计算金币 -> 点券报价：消耗 points * rate 金币，获得 points 点券。 */
    public static Quote quoteCoinToPoint(int points, int rate) {
        if (points <= 0) throw new IllegalArgumentException("points must be positive");
        if (rate <= 0) throw new IllegalArgumentException("rate must be positive");
        long coins = (long) points * rate;
        return new Quote(Direction.COIN_TO_POINT, points, rate, 0.0, coins, 0, 0);
    }

    /** 计算点券 -> 金币报价：消耗 points 点券，获得 round(points * rate * (1 - fee)) 金币。 */
    public static Quote quotePointToCoin(int points, int rate, double fee) {
        if (points <= 0) throw new IllegalArgumentException("points must be positive");
        if (rate <= 0) throw new IllegalArgumentException("rate must be positive");
        if (fee < 0 || fee >= 1) throw new IllegalArgumentException("fee must be in [0, 1)");
        long gross = (long) points * rate;
        long received = Math.round(gross * (1.0 - fee));
        if (received < 0) received = 0;
        return new Quote(Direction.POINT_TO_COIN, points, rate, fee, 0, received, gross - received);
    }

    /** 解析玩家输入的数量，非法则返回 -1。 */
    public static int parsePoints(String input) {
        if (input == null) return -1;
        String s = input.trim();
        if (s.isEmpty()) return -1;
        s = s.replace(",", "").replace(" ", "");
        try {
            long v = Long.parseLong(s);
            if (v <= 0 || v > Integer.MAX_VALUE) return -1;
            return (int) v;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** 格式化整数（千分位）。 */
    public static String format(long v) {
        return String.format("%,d", v);
    }
}
