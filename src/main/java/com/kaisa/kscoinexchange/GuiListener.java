package com.kaisa.kscoinexchange;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.InventoryHolder;

/**
 * GUI 事件分发：主菜单点击、历史翻页、输入界面的打开。
 * 实际的输入界面由 {@link AnvilProvider} 实现，这里只负责"点哪个按钮 → 用哪个 provider"。
 */
public final class GuiListener implements Listener {

    public enum AnvilMode {
        /** 自动：1.20.4+ 原生铁砧；1.13~1.20.3 且装了 ProtocolLib 用发包铁砧；否则箱子菜单。 */
        AUTO,
        /** 只用原生铁砧（1.20.4+），低版本用箱子菜单。 */
        NATIVE_ONLY,
        /** 强制用 ProtocolLib 铁砧（1.13+），不可用时箱子菜单。 */
        PROTOCOL_LIB,
        /** 全部用箱子菜单。 */
        CHEST
    }

    private final KsCoinExchangePlugin plugin;
    private AnvilProvider provider;
    private AnvilMode mode = AnvilMode.AUTO;

    public GuiListener(KsCoinExchangePlugin plugin) {
        this.plugin = plugin;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        this.mode = readMode();
        this.provider = createProvider();
        plugin.getLogger().info("输入方式: " + provider.name() + " (模式 " + mode + ", 服务端 " + ServerVersion.get() + ")");
    }

    private AnvilMode readMode() {
        String s = plugin.getConfig().getString("settings.anvil-mode", "AUTO");
        try {
            return AnvilMode.valueOf(s.trim().toUpperCase().replace("-", "_"));
        } catch (IllegalArgumentException e) {
            return AnvilMode.AUTO;
        }
    }

    /** 根据版本和模式选 provider。 */
    private AnvilProvider createProvider() {
        ServerVersion v = ServerVersion.get();
        boolean wantProtocolLib = mode == AnvilMode.AUTO || mode == AnvilMode.PROTOCOL_LIB;

        if (mode != AnvilMode.CHEST && v.hasNativeAnvil() && NativeAnvilProvider.isSupported()) {
            return new NativeAnvilProvider(plugin);
        }
        if (wantProtocolLib && v.supportsProtocolLibAnvil()) {
            // ProtocolLibProvider 内部反射判断可用性；不可用时 open() 会自动降级
            if (ProtocolLibAnvilProvider.isAvailable()) {
                return new ProtocolLibAnvilProvider(plugin);
            }
        }
        return new ChestInputMenu.Provider(plugin);
    }

    /** 重载模式（/exchadmin reload 时调用）。 */
    public void reload() {
        AnvilMode newMode = readMode();
        if (newMode == mode) return;
        provider.shutdown();
        mode = newMode;
        provider = createProvider();
        plugin.getLogger().info("输入方式已切换: " + provider.name());
    }

    /** 打开输入界面。 */
    public void openInput(Player p, ExchangeMath.Direction dir) {
        if (!plugin.economy().isReady()) {
            plugin.messages().send(p, "economy-not-ready", Maps.of());
            return;
        }
        String title = dir == ExchangeMath.Direction.COIN_TO_POINT
                ? "&a金币 → 点券：输入点券数量"
                : "&b点券 → 金币：输入点券数量";
        provider.open(p, title, dir, (player, points) -> {
            if (points <= 0) return; // 取消
            execute(player, dir, points);
        });
    }

    // ------------------------------------------------------------------
    // 菜单点击
    // ------------------------------------------------------------------

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player)) return;
        Player p = (Player) e.getWhoClicked();
        InventoryHolder holder = e.getView().getTopInventory().getHolder();
        if (!(holder instanceof MainMenu)) return;
        e.setCancelled(true);
        if (e.getClickedInventory() != e.getView().getTopInventory()) return;
        int slot = e.getRawSlot();
        if (slot == MainMenu.SLOT_COIN_TO_POINT) {
            openInput(p, ExchangeMath.Direction.COIN_TO_POINT);
        } else if (slot == MainMenu.SLOT_POINT_TO_COIN) {
            openInput(p, ExchangeMath.Direction.POINT_TO_COIN);
        } else if (slot == MainMenu.SLOT_HISTORY) {
            HistoryMenu.open(plugin, p, 0);
        }
    }

    @EventHandler
    public void onClickHistory(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player)) return;
        Player p = (Player) e.getWhoClicked();
        InventoryHolder holder = e.getView().getTopInventory().getHolder();
        if (!(holder instanceof HistoryMenu)) return;
        HistoryMenu hm = (HistoryMenu) holder;
        e.setCancelled(true);
        if (e.getClickedInventory() != e.getView().getTopInventory()) return;
        int slot = e.getRawSlot();
        if (slot == HistoryMenu.SLOT_PREV) {
            HistoryMenu.open(plugin, p, hm.page() - 1);
        } else if (slot == HistoryMenu.SLOT_NEXT) {
            HistoryMenu.open(plugin, p, hm.page() + 1);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        InventoryHolder h = e.getView().getTopInventory().getHolder();
        if (h instanceof MainMenu || h instanceof HistoryMenu) {
            e.setCancelled(true);
        }
    }

    // ------------------------------------------------------------------
    // 执行
    // ------------------------------------------------------------------

    /** 执行兑换（GUI 和指令共用）。 */
    public void execute(Player p, ExchangeMath.Direction dir, int points) {
        ExchangeService.Result r = dir == ExchangeMath.Direction.COIN_TO_POINT
                ? plugin.service().coinToPoint(p, points)
                : plugin.service().pointToCoin(p, points);
        plugin.messages().send(p, r.messageKey(), r.placeholders());
        if (r.success()) {
            Sounds.success(p);
        } else {
            Sounds.fail(p);
        }
    }

    public void shutdown() {
        provider.shutdown();
        HandlerList.unregisterAll(this);
    }

    /** 当前 provider 名字（给 /exchadmin info 用）。 */
    public String providerName() {
        return provider.name();
    }

    public AnvilMode mode() {
        return mode;
    }
}
