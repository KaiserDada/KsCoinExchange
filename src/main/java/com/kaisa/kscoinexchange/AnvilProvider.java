package com.kaisa.kscoinexchange;

import org.bukkit.entity.Player;

/**
 * 数字输入提供者：让玩家输入一个数量。
 *
 * <p>不同版本有不同实现：
 * <ul>
 *   <li>1.20.4+ → {@link NativeAnvilProvider}：Bukkit 原生 openAnvil</li>
 *   <li>1.13 ~ 1.20.3（装了 ProtocolLib）→ {@link ProtocolLibAnvilProvider}：发包开铁砧</li>
 *   <li>1.8.8 ~ 1.12.2 或没装 ProtocolLib → {@link ChestInputMenu}：箱子菜单选数量</li>
 * </ul>
 */
public interface AnvilProvider {

    /** 输入完成后的回调。points 为玩家输入的数量，<=0 表示取消。 */
    interface Callback {
        void onInput(Player player, int points);
    }

    /** 提供者名字（用于日志）。 */
    String name();

    /**
     * 打开输入界面。
     *
     * @param player   玩家
     * @param title    界面标题（带 & 颜色码）
     * @param dir      兑换方向（用于报价预览）
     * @param callback 输入完成回调
     */
    void open(Player player, String title, ExchangeMath.Direction dir, Callback callback);

    /** 插件关闭时清理（取消监听等）。 */
    void shutdown();
}
