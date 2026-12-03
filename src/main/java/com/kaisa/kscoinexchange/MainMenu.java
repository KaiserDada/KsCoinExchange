package com.kaisa.kscoinexchange;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 兑换主菜单（箱子界面）。1.8.8 兼容版：只用 createInventory(holder, size, String)。
 */
public final class MainMenu implements InventoryHolder {

    public static final int SIZE = 27;
    public static final int SLOT_INFO = 4;
    public static final int SLOT_COIN_TO_POINT = 11;
    public static final int SLOT_POINT_TO_COIN = 15;
    public static final int SLOT_HISTORY = 22;

    private final KsCoinExchangePlugin plugin;
    private final Inventory inventory;

    public MainMenu(KsCoinExchangePlugin plugin) {
        this.plugin = plugin;
        String title = Messages.guiName(plugin.messages().raw("gui.main-title"));
        this.inventory = Bukkit.createInventory(this, SIZE, title);
    }

    /** 创建并打开主菜单。 */
    public static void open(KsCoinExchangePlugin plugin, Player p) {
        MainMenu menu = new MainMenu(plugin);
        menu.refreshBalances(p);
        p.openInventory(menu.inventory);
        Sounds.open(p);
    }

    /** 打开时刷新余额信息。 */
    public void refreshBalances(Player p) {
        Messages msg = plugin.messages();
        int rate = plugin.service().todayRate();
        String fee = String.valueOf(plugin.service().feePercent());
        String coins = "?", points = "?";
        if (plugin.economy().isReady()) {
            coins = ExchangeMath.format(plugin.economy().getCoins(p));
            points = ExchangeMath.format(plugin.economy().getPoints(p));
        }

        // 中间信息书
        List<String> infoLore = new ArrayList<>(msg.rawList("gui.exchange-item-lore"));
        infoLore.add("");
        infoLore.add("&7今日汇率: &61 点券 = " + rate + " 金币");
        infoLore.add("&7浮动区间: &f" + plugin.rates().getMin() + " ~ " + plugin.rates().getMax());
        DailyLimitTracker.Limits lim = plugin.limits().getLimits();
        if (lim.pointsPerDay() > 0) {
            infoLore.add("&7今日已用点券额度: &f" + plugin.limits().usedPoints(p.getUniqueId()) + " / " + lim.pointsPerDay());
        }
        if (lim.coinsPerDay() > 0) {
            infoLore.add("&7今日已用金币额度: &f" + plugin.limits().usedCoins(p.getUniqueId()) + " / " + lim.coinsPerDay());
        }
        inventory.setItem(SLOT_INFO, new ItemBuilder(Materials.bookItem())
                .name(msg.raw("gui.exchange-item-name")).lore(infoLore).build());

        // 金币 -> 点券
        List<String> c2p = replaceAll(msg.rawList("gui.coin-to-point-item-lore"), Maps.of("rate", String.valueOf(rate), "fee", fee));
        c2p.add("");
        c2p.add("&7你的金币: &6" + coins);
        inventory.setItem(SLOT_COIN_TO_POINT, new ItemBuilder(Materials.coinItem())
                .name(msg.raw("gui.coin-to-point-item-name")).lore(c2p).build());

        // 点券 -> 金币
        List<String> p2c = replaceAll(msg.rawList("gui.point-to-coin-item-lore"), Maps.of("rate", String.valueOf(rate), "fee", fee));
        p2c.add("");
        p2c.add("&7你的点券: &b" + points);
        inventory.setItem(SLOT_POINT_TO_COIN, new ItemBuilder(Materials.pointItem())
                .name(msg.raw("gui.point-to-coin-item-name")).lore(p2c).build());

        // 历史
        inventory.setItem(SLOT_HISTORY, new ItemBuilder(Materials.clockItem())
                .name("&e历史汇率")
                .lore("&7查看最近 " + plugin.rates().getHistoryDays() + " 天的汇率变化", "", "&e点击打开")
                .build());
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    public KsCoinExchangePlugin plugin() {
        return plugin;
    }

    static List<String> replaceAll(List<String> list, Map<String, String> ph) {
        List<String> out = new ArrayList<>(list.size());
        for (String s : list) {
            out.add(Messages.fill(s, ph));
        }
        return out;
    }
}
