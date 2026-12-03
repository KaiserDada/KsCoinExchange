package com.kaisa.kscoinexchange;

import org.bukkit.Material;

/**
 * 跨版本 Material 名字解析。1.13 扁平化后很多名字变了（WATCH→CLOCK、1.9 加了 SUNFLOWER），
 * 用 matchMaterial + 多候选名，按当前服务端自动选第一个存在的。
 */
public final class Materials {

    private Materials() {
    }

    /** 按候选名顺序找第一个存在的 Material。 */
    public static Material of(String... candidates) {
        for (String name : candidates) {
            Material m = Material.matchMaterial(name);
            if (m != null) {
                return m;
            }
        }
        return Material.STONE;
    }

    /** 1.8 没有 SUNFLOWER（1.9+），用 GOLD_NUGGET 代替。 */
    public static Material coinItem() {
        return of("SUNFLOWER", "GOLD_NUGGET", "GOLD_INGOT");
    }

    /** 点券：绿宝石，全版本都有。 */
    public static Material pointItem() {
        return of("EMERALD", "EMERALD_BLOCK", "DIAMOND");
    }

    /** 历史记录：1.13+ 叫 CLOCK，1.8 叫 WATCH。 */
    public static Material clockItem() {
        return of("CLOCK", "WATCH", "COMPASS");
    }

    /** 信息书。 */
    public static Material bookItem() {
        return of("BOOK", "PAPER", "KNOWLEDGE_BOOK");
    }

    /** 填充/箭头。 */
    public static Material arrow() {
        return of("ARROW", "SPECTRAL_ARROW");
    }

    public static Material paper() {
        return Material.PAPER;
    }

    public static Material emeraldBlock() {
        return Material.EMERALD_BLOCK;
    }

    public static Material glassPane(String color) {
        // 1.13+: "<COLOR>_STAINED_GLASS_PANE"；1.8: "STAINED_GLASS_PANE" + data
        return of(color + "_STAINED_GLASS_PANE", "STAINED_GLASS_PANE", "GLASS_PANE");
    }

    public static Material goldIngot() {
        return Material.GOLD_INGOT;
    }

    /** 汇率越高材质越"贵"。 */
    public static Material forRate(int rate, int min, int max) {
        if (max <= min) {
            return Material.GOLD_INGOT;
        }
        double t = (rate - min) / (double) (max - min);
        if (t < 0.2) return Material.COAL;
        if (t < 0.4) return Material.IRON_INGOT;
        if (t < 0.6) return Material.GOLD_INGOT;
        if (t < 0.8) return Material.EMERALD;
        return Material.DIAMOND;
    }
}
