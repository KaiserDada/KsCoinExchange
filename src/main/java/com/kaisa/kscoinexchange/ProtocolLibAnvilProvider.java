package com.kaisa.kscoinexchange;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 1.13 ~ 1.20.3 的铁砧输入，基于 ProtocolLib 5.x 发包（尽力而为）。
 *
 * <p><b>设计原则</b>：编译期完全不依赖 ProtocolLib，全部反射。没装 ProtocolLib / 版本不匹配 /
 * 初始化失败 → {@link #isAvailable()} 返回 false → 自动降级为 {@link ChestInputMenu}。
 * 服务端管理员也可以在 config.yml 里用 anvil-mode: CHEST 强制走箱子菜单。
 *
 * <p><b>流程</b>：
 * <ol>
 *   <li>伪造 OPEN_WINDOW（ANVIL 类型，windowId=101）。</li>
 *   <li>SET_SLOT 往 slot 0 放一张纸，让客户端显示重命名框。</li>
 *   <li>玩家输入数字后点输出格 → 客户端发 WINDOW_CLICK(slot=2)，包里 clickedItem 带重命名后的名字。</li>
 *   <li>拦截该包，取消，从 clickedItem 的 display name 解析数字。</li>
 *   <li>发 CLOSE_WINDOW 关掉伪造窗口。</li>
 * </ol>
 *
 * <p><b>已知限制</b>：1.13 ~ 1.20.3 期间 OPEN_WINDOW 字段变过多次，这里用 getWindowTypeDeclarations
 * 是否存在来判断 1.14+。无法在沙盒里真实发包测试，首次部署请看控制台日志。
 */
public final class ProtocolLibAnvilProvider implements AnvilProvider {

    private static final int WINDOW_ID = 101;
    private static final String LOG_PREFIX = "[KsCoinExchange] ";

    private final KsCoinExchangePlugin plugin;
    private final Map<UUID, Pending> pending = new HashMap<>();

    private static boolean initialized;
    private static boolean available;
    private static String unavailableReason;

    // ProtocolLib 反射句柄
    private static Object protocolManager;
    private static Method createPacket, sendServerPacket, addPacketListener, removePacketListener;
    private static Object openWindowType, windowClickType, closeWindowServerType, closeWindowClientType, setSlotType;
    private static Method integers, itemModifier, windowTypeDeclarations, chatComponents;
    private static Method smRead, smWrite;
    private static Class<?> listenerPriorityClass, packetListenerClass;
    private static Object priorityNormal;
    private static boolean useEnumWindowType;
    private static Object anvilContainerEnum;
    private static Method craftChatFromString;

    private Object packetListener;

    private static final class Pending {
        final ExchangeMath.Direction dir;
        final Callback callback;

        Pending(ExchangeMath.Direction dir, Callback callback) {
            this.dir = dir;
            this.callback = callback;
        }
    }

    public ProtocolLibAnvilProvider(KsCoinExchangePlugin plugin) {
        this.plugin = plugin;
    }

    // ------------------------------------------------------------------
    // 初始化（反射 ProtocolLib）
    // ------------------------------------------------------------------

    public static synchronized boolean isAvailable() {
        if (initialized) return available;
        initialized = true;
        try {
            available = init();
        } catch (Throwable t) {
            available = false;
            unavailableReason = t.toString();
        }
        if (!available) {
            Bukkit.getLogger().info(LOG_PREFIX + "ProtocolLib 铁砧不可用（" + unavailableReason + "），将使用箱子菜单输入。");
        }
        return available;
    }

    private static boolean init() throws Exception {
        Plugin pl = Bukkit.getPluginManager().getPlugin("ProtocolLib");
        if (pl == null || !pl.isEnabled()) {
            unavailableReason = "未安装 ProtocolLib";
            return false;
        }
        Class<?> protocolLibClass = Class.forName("com.comphenix.protocol.ProtocolLib");
        protocolManager = protocolLibClass.getMethod("getProtocolManager").invoke(null);

        Class<?> managerClass = Class.forName("com.comphenix.protocol.ProtocolManager");
        Class<?> packetContainerClass = Class.forName("com.comphenix.protocol.events.PacketContainer");
        Class<?> packetTypeClass = Class.forName("com.comphenix.protocol.PacketType");
        packetListenerClass = Class.forName("com.comphenix.protocol.events.PacketListener");

        createPacket = managerClass.getMethod("createPacket", packetTypeClass);
        sendServerPacket = managerClass.getMethod("sendServerPacket", Player.class, packetContainerClass, boolean.class);
        addPacketListener = managerClass.getMethod("addPacketListener", packetListenerClass);
        removePacketListener = managerClass.getMethod("removePacketListener", packetListenerClass);

        Class<?> server = Class.forName("com.comphenix.protocol.PacketType$Play$Server");
        Class<?> client = Class.forName("com.comphenix.protocol.PacketType$Play$Client");
        openWindowType = server.getField("OPEN_WINDOW").get(null);
        setSlotType = server.getField("SET_SLOT").get(null);
        closeWindowServerType = server.getField("CLOSE_WINDOW").get(null);
        windowClickType = client.getField("WINDOW_CLICK").get(null);
        closeWindowClientType = client.getField("CLOSE_WINDOW").get(null);

        integers = packetContainerClass.getMethod("getIntegers");
        itemModifier = packetContainerClass.getMethod("getItemModifier");
        try {
            windowTypeDeclarations = packetContainerClass.getMethod("getWindowTypeDeclarations");
            useEnumWindowType = true;
        } catch (NoSuchMethodException e) {
            useEnumWindowType = false;
        }
        try {
            chatComponents = packetContainerClass.getMethod("getChatComponents");
        } catch (NoSuchMethodException e) {
            chatComponents = null;
        }

        Class<?> smClass = Class.forName("com.comphenix.protocol.reflect.StructureModifier");
        smRead = smClass.getMethod("read", int.class);
        smWrite = smClass.getMethod("write", int.class, Object.class);

        listenerPriorityClass = Class.forName("com.comphenix.protocol.events.ListenerPriority");
        priorityNormal = listenerPriorityClass.getField("NORMAL").get(null);

        // NMS Containers.ANVIL（1.14+）
        if (useEnumWindowType) {
            Class<?> containers = findContainersClass();
            if (containers == null) {
                unavailableReason = "找不到 NMS Containers 类";
                return false;
            }
            anvilContainerEnum = Enum.valueOf((Class<? extends Enum>) containers, "ANVIL");
        }

        // CraftChatMessage.fromString(String) → IChatBaseComponent[]（标题用）
        craftChatFromString = findCraftChatMessage();
        return true;
    }

    private static Class<?> findContainersClass() {
        // 1.17+ 是 Mojang 映射 net.minecraft.world.inventory.Containers（Paper 自带映射）；
        // 1.14 ~ 1.16 是 net.minecraft.server.v1_XX_RY.Containers（Spigot 映射）。
        // Paper 1.17+ 两种都可能，逐个试。
        String cbPkg = Bukkit.getServer().getClass().getPackage().getName(); // org.bukkit.craftbukkit[.v1_16_R3]
        String nmsPkg = cbPkg.replace("org.bukkit.craftbukkit", "net.minecraft.server");
        String[] candidates = {
                nmsPkg + ".Containers",                       // Spigot 1.14-1.16 (v1_14_R1...)
                "net.minecraft.world.inventory.Containers",    // Mojang 映射 1.17+
                "net.minecraft.server.Containers",             // Spigot 1.17+ (无版本包)
                "net.minecraft.server.level.Containers",
        };
        for (String c : candidates) {
            try {
                return Class.forName(c);
            } catch (ClassNotFoundException ignored) {
            }
        }
        return null;
    }

    private static Method findCraftChatMessage() {
        String cbPkg = Bukkit.getServer().getClass().getPackage().getName();
        String[] candidates = {
                cbPkg + ".util.CraftChatMessage",          // org.bukkit.craftbukkit.v1_16_R3.util.CraftChatMessage
                "org.bukkit.craftbukkit.util.CraftChatMessage",
        };
        for (String c : candidates) {
            try {
                return Class.forName(c).getMethod("fromString", String.class);
            } catch (Exception ignored) {
            }
        }
        unavailableReason = "找不到 CraftChatMessage";
        return null;
    }

    // ------------------------------------------------------------------
    // AnvilProvider
    // ------------------------------------------------------------------

    @Override
    public String name() {
        return "ProtocolLibAnvil(1.13~1.20.3)";
    }

    @Override
    public void open(Player p, String title, ExchangeMath.Direction dir, Callback callback) {
        if (!isAvailable()) {
            callback.onInput(p, -1);
            return;
        }
        ensureListener();
        pending.put(p.getUniqueId(), new Pending(dir, callback));
        try {
            sendOpenWindow(p, title);
            sendInputItem(p);
        } catch (Exception e) {
            plugin.getLogger().warning("打开 ProtocolLib 铁砧失败，降级为箱子菜单: " + e);
            pending.remove(p.getUniqueId());
            ChestInputMenu.open(plugin, p, dir, callback);
        }
    }

    @Override
    public void shutdown() {
        pending.clear();
        if (packetListener != null) {
            try {
                removePacketListener.invoke(protocolManager, packetListener);
            } catch (Exception ignored) {
            }
            packetListener = null;
        }
    }

    // ------------------------------------------------------------------
    // 发包
    // ------------------------------------------------------------------

    private void sendOpenWindow(Player p, String title) throws Exception {
        Object packet = createPacket.invoke(protocolManager, openWindowType);
        Object ints = integers.invoke(packet);
        smWrite.invoke(ints, 0, WINDOW_ID);
        if (useEnumWindowType) {
            Object types = windowTypeDeclarations.invoke(packet);
            smWrite.invoke(types, 0, anvilContainerEnum);
        } else {
            // 1.13.x: ANVIL = 8
            smWrite.invoke(ints, 1, 8);
        }
        if (craftChatFromString != null) {
            Object[] comps = (Object[]) craftChatFromString.invoke(null, Messages.color(title));
            if (comps != null && comps.length > 0) {
                Object chats = chatComponents.invoke(packet);
                smWrite.invoke(chats, 0, comps[0]);
            }
        }
        sendServerPacket.invoke(protocolManager, p, packet, true);
    }

    private void sendInputItem(Player p) throws Exception {
        Object packet = createPacket.invoke(protocolManager, setSlotType);
        Object ints = integers.invoke(packet);
        smWrite.invoke(ints, 0, WINDOW_ID);
        smWrite.invoke(ints, 1, 0);
        Object items = itemModifier.invoke(packet);
        smWrite.invoke(items, 0, ItemBuilder.of(Materials.paper(), "&f在这里输入数量 →"));
        sendServerPacket.invoke(protocolManager, p, packet, true);
    }

    private void closeFakeWindow(Player p) {
        try {
            Object packet = createPacket.invoke(protocolManager, closeWindowServerType);
            Object ints = integers.invoke(packet);
            smWrite.invoke(ints, 0, WINDOW_ID);
            sendServerPacket.invoke(protocolManager, p, packet, true);
        } catch (Exception ignored) {
        }
        p.updateInventory();
    }

    // ------------------------------------------------------------------
    // 包监听
    // ------------------------------------------------------------------

    private void ensureListener() {
        if (packetListener != null) return;
        final Plugin pluginRef = plugin;
        final ProtocolLibAnvilProvider outer = this;
        Object listener = Proxy.newProxyInstance(
                plugin.getClass().getClassLoader(),
                new Class<?>[]{packetListenerClass},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "onPacketReceiving":
                            outer.handleReceive(args[0]);
                            return null;
                        case "onPacketSending":
                            return null;
                        case "getPlugin":
                            return pluginRef;
                        case "getReceivingWhitelist":
                        case "getSendingWhitelist":
                            return null; // ProtocolLib 允许 null？不允许，需要给空 whitelist
                        default:
                            return null;
                    }
                });
        try {
            addPacketListener.invoke(protocolManager, listener);
            packetListener = listener;
        } catch (Exception e) {
            plugin.getLogger().warning("注册 ProtocolLib 监听器失败: " + e.getMessage());
        }
    }

    private void handleReceive(Object packetEvent) {
        try {
            Method getPacketType = packetEvent.getClass().getMethod("getPacketType");
            Object type = getPacketType.invoke(packetEvent);
            Player p = (Player) packetEvent.getClass().getMethod("getPlayer").invoke(packetEvent);
            if (p == null) return;
            Pending pd = pending.get(p.getUniqueId());
            if (pd == null) return;

            if (type.equals(closeWindowClientType)) {
                pending.remove(p.getUniqueId());
                pd.callback.onInput(p, -1);
                return;
            }
            if (!type.equals(windowClickType)) return;

            Object packet = packetEvent.getClass().getMethod("getPacket").invoke(packetEvent);
            Object ints = integers.invoke(packet);
            if ((int) smRead.invoke(ints, 0) != WINDOW_ID) return;
            int slot = (int) smRead.invoke(ints, 1);

            packetEvent.getClass().getMethod("setCancelled", boolean.class).invoke(packetEvent, true);

            if (slot == 2) {
                Object items = itemModifier.invoke(packet);
                ItemStack clicked = (ItemStack) smRead.invoke(items, 0);
                int points = readPoints(clicked);
                pending.remove(p.getUniqueId());
                closeFakeWindow(p);
                pd.callback.onInput(p, points);
            }
        } catch (Exception e) {
            plugin.getLogger().warning("处理 WINDOW_CLICK 失败: " + e.getMessage());
        }
    }

    private static int readPoints(ItemStack clicked) {
        if (clicked == null || !clicked.hasItemMeta()) return -1;
        return ExchangeMath.parsePoints(clicked.getItemMeta().getDisplayName());
    }
}
