package com.kaisa.kscoinexchange;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 箱子菜单选数量（低版本降级方案，1.8.8 ~ 1.12.2 或没有 ProtocolLib 时）。
 *
 * <p>布局（27 格）：
 * <pre>
 *  [10] -1    [11] -10    [12] -100   [13] 当前数量   [14] +100  [15] +10  [16] +1
 *  [19] 全部    [20] 清零   [22] 确认    [24] 取消
 * </pre>
 */
public final class ChestInputMenu implements InventoryHolder {

    public static final int SIZE = 27;
    public static final int SLOT_MINUS_1 = 10, SLOT_MINUS_10 = 11, SLOT_MINUS_100 = 12;
    public static final int SLOT_CURRENT = 13;
    public static final int SLOT_PLUS_100 = 14, SLOT_PLUS_10 = 15, SLOT_PLUS_1 = 16;
    public static final int SLOT_MAX = 19, SLOT_CLEAR = 20, SLOT_CONFIRM = 22, SLOT_CANCEL = 24;

    private static final Map<UUID, Session> sessions = new HashMap<>();

    /** 一次输入会话。 */
    static final class Session {
        final Player player;
        final ExchangeMath.Direction dir;
        final AnvilProvider.Callback callback;
        int amount = 1;
        final int maxAffordable;

        Session(KsCoinExchangePlugin plugin, Player player, ExchangeMath.Direction dir, AnvilProvider.Callback callback) {
            this.player = player;
            this.dir = dir;
            this.callback = callback;
            int rate = plugin.service().todayRate();
            if (dir == ExchangeMath.Direction.COIN_TO_POINT) {
                long coins = plugin.economy().isReady() ? plugin.economy().getCoins(player) : 0;
                maxAffordable = (int) Math.min(Integer.MAX_VALUE, coins / Math.max(1, rate));
            } else {
                maxAffordable = plugin.economy().isReady() ? plugin.economy().getPoints(player) : 0;
            }
        }
    }

    private final KsCoinExchangePlugin plugin;
    private final Session session;
    private final Inventory inventory;

    private ChestInputMenu(KsCoinExchangePlugin plugin, Session session) {
        this.plugin = plugin;
        this.session = session;
        this.inventory = Bukkit.createInventory(this, SIZE,
                Messages.guiName("&8输入数量 &7» " + (session.dir == ExchangeMath.Direction.COIN_TO_POINT ? "&a金币 → 点券" : "&b点券 → 金币")));
    }

    /** 打开箱子输入。 */
    public static void open(KsCoinExchangePlugin plugin, Player p, ExchangeMath.Direction dir, AnvilProvider.Callback callback) {
        Session s = new Session(plugin, p, dir, callback);
        if (s.maxAffordable < 1) {
            callback.onInput(p, -1);
            return;
        }
        s.amount = 1;
        sessions.put(p.getUniqueId(), s);
        ChestInputMenu menu = new ChestInputMenu(plugin, s);
        menu.render();
        p.openInventory(menu.inventory);
        Sounds.open(p);
    }

    static Session getSession(Player p) {
        return sessions.get(p.getUniqueId());
    }

    static void removeSession(Player p) {
        sessions.remove(p.getUniqueId());
    }

    static void clearAll() {
        sessions.clear();
    }

    private void render() {
        int rate = plugin.service().todayRate();
        int amt = session.amount;
        String dirName = session.dir == ExchangeMath.Direction.COIN_TO_POINT ? "&a金币 → 点券" : "&b点券 → 金币";

        String preview;
        if (session.dir == ExchangeMath.Direction.COIN_TO_POINT) {
            preview = "&7支付 &6" + ExchangeMath.format((long) amt * rate) + " 金币 &7→ 获得 &b" + ExchangeMath.format(amt) + " 点券";
        } else {
            double fee = plugin.fee();
            long got = Math.round((long) amt * rate * (1.0 - fee));
            preview = "&7支付 &b" + ExchangeMath.format(amt) + " 点券 &7→ 获得 &6" + ExchangeMath.format(got) + " 金币 &7(扣 " + plugin.service().feePercent() + "% 手续费)";
        }
        inventory.setItem(SLOT_CURRENT, new ItemBuilder(Materials.emeraldBlock())
                .name("&e当前数量: &f" + amt + " 点券")
                .lore(dirName, preview, "", "&7最多可兑换: &f" + session.maxAffordable + " 点券")
                .build());

        Material red = Materials.of("RED_STAINED_GLASS_PANE", "STAINED_GLASS_PANE", "GLASS_PANE");
        Material lime = Materials.of("LIME_STAINED_GLASS_PANE", "STAINED_GLASS_PANE", "GLASS_PANE");
        inventory.setItem(SLOT_MINUS_100, new ItemBuilder(red, 14).name("&c-100").build());
        inventory.setItem(SLOT_MINUS_10, new ItemBuilder(red, 14).name("&c-10").build());
        inventory.setItem(SLOT_MINUS_1, new ItemBuilder(red, 14).name("&c-1").build());
        inventory.setItem(SLOT_PLUS_1, new ItemBuilder(lime, 5).name("&a+1").build());
        inventory.setItem(SLOT_PLUS_10, new ItemBuilder(lime, 5).name("&a+10").build());
        inventory.setItem(SLOT_PLUS_100, new ItemBuilder(lime, 5).name("&a+100").build());

        inventory.setItem(SLOT_MAX, new ItemBuilder(Materials.goldIngot()).name("&e全部 (&f" + session.maxAffordable + "&e)")
                .lore("&7设为最多可兑换数量").build());
        inventory.setItem(SLOT_CLEAR, new ItemBuilder(Materials.of("GRAY_DYE", "INK_SAC", "BONE"))
                .name("&7清零 (设为 1)").build());
        inventory.setItem(SLOT_CONFIRM, new ItemBuilder(Material.EMERALD).name("&a✔ 确认兑换")
                .lore(preview, "", "&e点击执行").build());
        inventory.setItem(SLOT_CANCEL, new ItemBuilder(Material.BARRIER).name("&c✘ 取消").build());

        ItemStack filler = new ItemBuilder(Materials.of("GRAY_STAINED_GLASS_PANE", "STAINED_GLASS_PANE", "GLASS_PANE"), 7)
                .name(" ").build();
        for (int i = 0; i < SIZE; i++) {
            if (inventory.getItem(i) == null) inventory.setItem(i, filler);
        }
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    /** AnvilProvider 实现：事件统一注册在这里（只注册一次）。 */
    public static final class Provider implements AnvilProvider, Listener {
        private final KsCoinExchangePlugin plugin;

        public Provider(KsCoinExchangePlugin plugin) {
            this.plugin = plugin;
            plugin.getServer().getPluginManager().registerEvents(this, plugin);
        }

        @Override
        public String name() {
            return "ChestMenu(低版本降级)";
        }

        @Override
        public void open(Player p, String title, ExchangeMath.Direction dir, Callback callback) {
            ChestInputMenu.open(plugin, p, dir, callback);
        }

        @EventHandler
        public void onClick(InventoryClickEvent e) {
            if (!(e.getWhoClicked() instanceof Player)) return;
            Player p = (Player) e.getWhoClicked();
            Inventory top = e.getView().getTopInventory();
            if (!(top.getHolder() instanceof ChestInputMenu)) return;
            ChestInputMenu menu = (ChestInputMenu) top.getHolder();
            e.setCancelled(true);
            Session s = getSession(p);
            if (s == null) return;
            if (e.getClickedInventory() != top) return;
            int slot = e.getRawSlot();
            int delta = 0;
            switch (slot) {
                case SLOT_MINUS_100: delta = -100; break;
                case SLOT_MINUS_10: delta = -10; break;
                case SLOT_MINUS_1: delta = -1; break;
                case SLOT_PLUS_1: delta = 1; break;
                case SLOT_PLUS_10: delta = 10; break;
                case SLOT_PLUS_100: delta = 100; break;
                case SLOT_MAX: s.amount = s.maxAffordable; break;
                case SLOT_CLEAR: s.amount = 1; break;
                case SLOT_CANCEL:
                    removeSession(p);
                    p.closeInventory();
                    s.callback.onInput(p, -1);
                    return;
                case SLOT_CONFIRM:
                    int amt = s.amount;
                    removeSession(p);
                    p.closeInventory();
                    s.callback.onInput(p, amt);
                    return;
                default: return;
            }
            if (delta != 0) {
                s.amount = Math.max(1, Math.min(s.maxAffordable, s.amount + delta));
                Sounds.click(p);
            }
            menu.render();
        }

        @EventHandler
        public void onDrag(InventoryDragEvent e) {
            if (e.getView().getTopInventory().getHolder() instanceof ChestInputMenu) {
                e.setCancelled(true);
            }
        }

        @EventHandler
        public void onClose(InventoryCloseEvent e) {
            if (!(e.getInventory().getHolder() instanceof ChestInputMenu)) return;
            if (!(e.getPlayer() instanceof Player)) return;
            Player p = (Player) e.getPlayer();
            Session s = getSession(p);
            if (s != null) {
                removeSession(p);
                s.callback.onInput(p, -1);
            }
        }

        @Override
        public void shutdown() {
            HandlerList.unregisterAll(this);
            clearAll();
        }
    }
}
