package com.kaisa.kscoinexchange;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 1.20.4+ 原生铁砧输入。编译基准是 1.8.8 API，所以 openAnvil / getRenameText /
 * PrepareAnvilEvent 全部走反射。这个类只会在版本判断为 1.20.4+ 后被加载。
 *
 * <p>PrepareAnvilEvent 在 1.8 不存在，不能用 @EventHandler 直接声明（否则监听器类加载失败）。
 * 这里用反射找到该事件类，再用一个"通用监听器 + Executor"的方式注册：
 * Bukkit 的 SimplePluginManager 注册事件需要 EventExecutor，我们通过反射调用 registerEvent。
 */
public final class NativeAnvilProvider implements AnvilProvider, Listener {

    private static final Method OPEN_ANVIL;
    private static final Method GET_RENAME_TEXT;
    private static final Method SET_TITLE;

    static {
        Method open = null, rename = null, setTitle = null;
        try {
            open = org.bukkit.entity.HumanEntity.class.getMethod("openAnvil", org.bukkit.Location.class, boolean.class);
        } catch (NoSuchMethodException ignored) {
        }
        try {
            rename = AnvilInventory.class.getMethod("getRenameText");
        } catch (NoSuchMethodException ignored) {
        }
        try {
            setTitle = InventoryView.class.getMethod("setTitle", String.class);
        } catch (NoSuchMethodException ignored) {
        }
        OPEN_ANVIL = open;
        GET_RENAME_TEXT = rename;
        SET_TITLE = setTitle;
    }

    /** 当前服务端是否支持原生铁砧。 */
    public static boolean isSupported() {
        return OPEN_ANVIL != null && GET_RENAME_TEXT != null;
    }

    private final KsCoinExchangePlugin plugin;
    private final Map<UUID, Pending> pending = new HashMap<>();
    private Listener prepareListener;

    private static final class Pending {
        final ExchangeMath.Direction dir;
        final Callback callback;

        Pending(ExchangeMath.Direction dir, Callback callback) {
            this.dir = dir;
            this.callback = callback;
        }
    }

    public NativeAnvilProvider(KsCoinExchangePlugin plugin) {
        this.plugin = plugin;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        registerPrepareAnvilListener();
    }

    /** 用反射注册 PrepareAnvilEvent 监听器（事件类在 1.8 不存在）。 */
    private void registerPrepareAnvilListener() {
        try {
            Class<?> eventClass = Class.forName("org.bukkit.event.inventory.PrepareAnvilEvent");
            Class<?> executorClass = Class.forName("org.bukkit.plugin.EventExecutor");
            final Listener listener = this;
            // 实现 EventExecutor 的匿名类无法用反射创建，用 Proxy
            Object executor = java.lang.reflect.Proxy.newProxyInstance(
                    plugin.getClass().getClassLoader(),
                    new Class<?>[]{executorClass},
                    (proxy, method, args) -> {
                        if ("execute".equals(method.getName()) && args != null && args.length == 2) {
                            Event event = (Event) args[1];
                            if (eventClass.isInstance(event)) {
                                handlePrepare(event);
                            }
                        }
                        return null;
                    });
            Method registerEvent = plugin.getServer().getPluginManager().getClass()
                    .getMethod("registerEvent", Class.class, Listener.class, EventPriority.class, executorClass, boolean.class);
            registerEvent.invoke(plugin.getServer().getPluginManager(), eventClass, listener, EventPriority.HIGH, executor, false);
            prepareListener = listener;
        } catch (Exception e) {
            plugin.getLogger().warning("注册 PrepareAnvilEvent 监听器失败（报价预览不可用，但仍可兑换）: " + e.getMessage());
        }
    }

    @Override
    public String name() {
        return "NativeAnvil(1.20.4+)";
    }

    @Override
    public void open(Player p, String title, ExchangeMath.Direction dir, Callback callback) {
        InventoryView view;
        try {
            view = (InventoryView) OPEN_ANVIL.invoke(p, null, true);
        } catch (Exception e) {
            plugin.getLogger().warning("openAnvil 调用失败: " + e.getMessage());
            callback.onInput(p, -1);
            return;
        }
        AnvilInventory anvil = (AnvilInventory) view.getTopInventory();
        anvil.setItem(0, ItemBuilder.of(Materials.paper(), "&f在这里输入数量 →"));
        if (SET_TITLE != null) {
            try {
                SET_TITLE.invoke(view, Messages.guiName(title));
            } catch (Exception ignored) {
            }
        }
        pending.put(p.getUniqueId(), new Pending(dir, callback));
    }

    /** 处理 PrepareAnvilEvent：按玩家输入刷新输出格报价。 */
    private void handlePrepare(Event event) {
        try {
            Method getView = event.getClass().getMethod("getView");
            InventoryView view = (InventoryView) getView.invoke(event);
            if (!(view.getPlayer() instanceof Player)) return;
            Player p = (Player) view.getPlayer();
            Pending pd = pending.get(p.getUniqueId());
            if (pd == null) return;
            AnvilInventory anvil = (AnvilInventory) view.getTopInventory();
            String text = (String) GET_RENAME_TEXT.invoke(anvil);
            int points = ExchangeMath.parsePoints(text);
            Method setResult = event.getClass().getMethod("setResult", ItemStack.class);
            if (points <= 0) {
                setResult.invoke(event, (Object) null);
            } else {
                setResult.invoke(event, confirmItem(pd.dir, points));
            }
        } catch (Exception e) {
            plugin.getLogger().warning("PrepareAnvil 处理失败: " + e.getMessage());
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player)) return;
        Player p = (Player) e.getWhoClicked();
        InventoryView view = e.getView();
        if (view.getType() != InventoryType.ANVIL) return;
        Pending pd = pending.get(p.getUniqueId());
        if (pd == null) return;
        e.setCancelled(true);
        if (e.getSlotType() == InventoryType.SlotType.RESULT) {
            AnvilInventory anvil = (AnvilInventory) view.getTopInventory();
            String text;
            try {
                text = (String) GET_RENAME_TEXT.invoke(anvil);
            } catch (Exception ex) {
                text = null;
            }
            pending.remove(p.getUniqueId());
            int points = ExchangeMath.parsePoints(text);
            p.closeInventory();
            pd.callback.onInput(p, points);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (!(e.getInventory() instanceof AnvilInventory)) return;
        if (!(e.getPlayer() instanceof Player)) return;
        Player p = (Player) e.getPlayer();
        Pending pd = pending.remove(p.getUniqueId());
        if (pd != null) {
            pd.callback.onInput(p, -1); // ESC 取消
        }
    }

    private ItemStack confirmItem(ExchangeMath.Direction dir, int points) {
        int rate = plugin.service().todayRate();
        double fee = plugin.fee();
        if (dir == ExchangeMath.Direction.COIN_TO_POINT) {
            long cost = (long) points * rate;
            return ItemBuilder.of(Materials.emeraldBlock(), "&a确认：金币 → 点券",
                    "&7你将支付: &6" + ExchangeMath.format(cost) + " 金币",
                    "&7你将获得: &b" + ExchangeMath.format(points) + " 点券",
                    "&7汇率: &f1 点券 = " + rate + " 金币",
                    "&7无手续费", "", "&e拿走此物品 = 确认兑换");
        }
        long gross = (long) points * rate;
        long got = Math.round(gross * (1.0 - fee));
        return ItemBuilder.of(Materials.emeraldBlock(), "&a确认：点券 → 金币",
                "&7你将支付: &b" + ExchangeMath.format(points) + " 点券",
                "&7你将获得: &6" + ExchangeMath.format(got) + " 金币",
                "&7汇率: &f1 点券 = " + rate + " 金币",
                "&7手续费: &c" + plugin.service().feePercent() + "% &7(-" + ExchangeMath.format(gross - got) + " 金币)",
                "", "&e拿走此物品 = 确认兑换");
    }

    @Override
    public void shutdown() {
        HandlerList.unregisterAll(this);
        pending.clear();
    }
}
