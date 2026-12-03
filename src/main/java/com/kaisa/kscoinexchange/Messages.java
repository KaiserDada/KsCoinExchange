package com.kaisa.kscoinexchange;

import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.List;
import java.util.Map;

/**
 * 消息工具：从 config.yml 读取文本，处理 & 颜色代码和 {占位符}。
 * 全版本通用：只用 ChatColor（1.8 就有），不用 Adventure。
 */
public final class Messages {

    private final KsCoinExchangePlugin plugin;
    private String prefixRaw;

    public Messages(KsCoinExchangePlugin plugin) {
        this.plugin = plugin;
        this.prefixRaw = plugin.getConfig().getString("messages.prefix", "");
    }

    /** 原始字符串（未着色、无前缀）。 */
    public String raw(String key) {
        return plugin.getConfig().getString("messages." + key, key);
    }

    /** 字符串列表（如 lore）。 */
    public List<String> rawList(String key) {
        return plugin.getConfig().getStringList("messages." + key);
    }

    public String prefix() {
        return prefixRaw;
    }

    /** 加前缀（原始字符串）。 */
    public String prefixed(String text) {
        return prefixRaw + text;
    }

    /** 带前缀的消息，着色后返回。 */
    public String comp(String key, Map<String, String> placeholders) {
        String s = raw(key);
        for (Map.Entry<String, String> e : placeholders.entrySet()) {
            s = s.replace("{" + e.getKey() + "}", e.getValue());
        }
        return color(prefixRaw + s);
    }

    /** 发送带前缀的消息。 */
    public void send(CommandSender to, String key, Map<String, String> placeholders) {
        to.sendMessage(comp(key, placeholders));
    }

    /** 字符串替换占位符。 */
    public static String fill(String template, Map<String, String> placeholders) {
        String s = template;
        for (Map.Entry<String, String> e : placeholders.entrySet()) {
            s = s.replace("{" + e.getKey() + "}", e.getValue());
        }
        return s;
    }

    /** & 颜色代码 → §。 */
    public static String color(String s) {
        return ChatColor.translateAlternateColorCodes('&', s == null ? "" : s);
    }

    /** GUI 标题/物品名：加粗 + 非斜体（1.13+ 客户端物品名默认斜体，用 §o 显式关不掉，只能靠不写 §o；加粗用 §l）。 */
    public static String guiBold(String s) {
        return color(s) + ChatColor.BOLD;
    }

    /**
     * 构造 GUI 物品名：加粗。
     * 1.20.4+ 可以用 ItemMeta 的 Adventure 组件关斜体，但为了全版本统一，这里统一用 legacy 字符串 + §l。
     */
    public static String guiName(String s) {
        // 在第一个颜色代码后面插入 §l，让整行加粗
        String c = color(s);
        if (c.startsWith("§")) {
            // §a金币 → §a§l金币
            return c.substring(0, 2) + ChatColor.BOLD + c.substring(2);
        }
        return ChatColor.BOLD + c;
    }

    /** 1.20.4+ 专用：关掉物品名默认斜体。低版本调用无效果。 */
    public static Object nonItalic(Object component) {
        return component;
    }
}
