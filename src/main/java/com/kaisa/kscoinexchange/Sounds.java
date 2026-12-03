package com.kaisa.kscoinexchange;

import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

/**
 * 跨版本音效。1.9 把 Sound 名字全部加了 ENTITY_/BLOCK_/ITEM_ 前缀，1.8 用老名字。
 * 用 valueOf + 候选名按当前服务端自动选。
 */
public final class Sounds {

    private Sounds() {
    }

    private static Sound resolve(String... candidates) {
        for (String name : candidates) {
            try {
                return Sound.valueOf(name);
            } catch (IllegalArgumentException ignored) {
                // 尝试下一个
            }
        }
        return null;
    }

    /** 兑换成功的音效。 */
    public static void success(Player p) {
        Sound s = resolve("ENTITY_PLAYER_LEVELUP", "LEVEL_UP", "ENTITY_EXPERIENCE_ORB_PICKUP", "ORB_PICKUP");
        if (s != null) {
            p.playSound(p.getLocation(), s, 1f, 1.4f);
        }
    }

    /** 兑换失败的音效。 */
    public static void fail(Player p) {
        // 1.8 没有 VILLAGER_NO，用 NOTE_BASS_BASS 代替
        Sound s = resolve("ENTITY_VILLAGER_NO", "VILLAGER_NO", "NOTE_BASS", "BLOCK_NOTE_BASS");
        if (s != null) {
            p.playSound(p.getLocation(), s, 1f, 1f);
        }
    }

    /** 点击/翻页音效。 */
    public static void click(Player p) {
        Sound s = resolve("UI_BUTTON_CLICK", "CLICK", "BLOCK_NOTE_HAT", "NOTE_STICKS");
        if (s != null) {
            p.playSound(p.getLocation(), s, 1f, 1.6f);
        }
    }

    /** 打开菜单音效。 */
    public static void open(Player p) {
        Sound s = resolve("BLOCK_CHEST_OPEN", "CHEST_OPEN", "ITEM_BOOK_PAGE_TURN");
        if (s != null) {
            p.playSound(p.getLocation(), s, 0.6f, 1.2f);
        }
    }

    /** 兼容：某些服务端 playSound 不接受 null，先判空。 */
    public static boolean isAvailable() {
        return Bukkit.getServer() != null;
    }
}
