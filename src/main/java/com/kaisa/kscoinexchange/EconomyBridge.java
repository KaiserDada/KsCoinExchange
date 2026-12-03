package com.kaisa.kscoinexchange;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.OfflinePlayer;
import org.black_ixx.playerpoints.PlayerPointsAPI;

/**
 * 经济系统桥接：封装 Vault（金币）与 PlayerPoints（点券）的具体调用。
 * 让上层逻辑只跟这个接口打交道，方便测试与替换。
 */
public interface EconomyBridge {

    boolean isReady();

    /** 玩家金币余额（向下取整）。 */
    long getCoins(OfflinePlayer player);

    /** 玩家点券余额。 */
    int getPoints(OfflinePlayer player);

    /** 扣除金币；成功返回 true。 */
    boolean takeCoins(OfflinePlayer player, long amount);

    /** 增加金币；成功返回 true。 */
    boolean giveCoins(OfflinePlayer player, long amount);

    /** 扣除点券；成功返回 true。 */
    boolean takePoints(OfflinePlayer player, int amount);

    /** 增加点券；成功返回 true。 */
    boolean givePoints(OfflinePlayer player, int amount);

    /** 金币的显示名称（单数），如 "$"。 */
    String coinName();

    /** 点券的显示名称（单数）。 */
    String pointName();

    /** Vault + PlayerPoints 的桥接实现。 */
    final class VaultPlayerPoints implements EconomyBridge {
        private final Economy economy;
        private final PlayerPointsAPI pointsApi;

        public VaultPlayerPoints(Economy economy, PlayerPointsAPI pointsApi) {
            this.economy = economy;
            this.pointsApi = pointsApi;
        }

        @Override
        public boolean isReady() {
            return economy != null && pointsApi != null;
        }

        @Override
        public long getCoins(OfflinePlayer player) {
            return (long) Math.floor(economy.getBalance(player));
        }

        @Override
        public int getPoints(OfflinePlayer player) {
            return pointsApi.look(player.getUniqueId());
        }

        @Override
        public boolean takeCoins(OfflinePlayer player, long amount) {
            if (amount <= 0) {
                return true;
            }
            return economy.withdrawPlayer(player, (double) amount).transactionSuccess();
        }

        @Override
        public boolean giveCoins(OfflinePlayer player, long amount) {
            if (amount <= 0) {
                return true;
            }
            return economy.depositPlayer(player, (double) amount).transactionSuccess();
        }

        @Override
        public boolean takePoints(OfflinePlayer player, int amount) {
            if (amount <= 0) {
                return true;
            }
            return pointsApi.take(player.getUniqueId(), amount);
        }

        @Override
        public boolean givePoints(OfflinePlayer player, int amount) {
            if (amount <= 0) {
                return true;
            }
            return pointsApi.give(player.getUniqueId(), amount);
        }

        @Override
        public String coinName() {
            return economy == null ? "金币" : economy.currencyNameSingular();
        }

        @Override
        public String pointName() {
            return pointsApi == null ? "点券" : pointsApi.getCurrencyNameSingular();
        }
    }
}
