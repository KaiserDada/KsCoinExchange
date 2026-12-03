package com.kaisa.kscoinexchange;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/**
 * 1.8.8 兼容的物品构造器。只用 setDisplayName(String) / setLore(List<String>)。
 *
 * <p>关于"加粗非斜体"：
 * <ul>
 *   <li>物品名：在首个颜色码后插入 §l 实现加粗。legacy 字符串转 Component 默认不带斜体，
 *       所以 1.20.4+ 也不会出现斜体。</li>
 *   <li>lore：不加粗、不斜体，保证可读性。</li>
 * </ul>
 */
public final class ItemBuilder {

    private final ItemStack item;
    private final ItemMeta meta;

    public ItemBuilder(Material material) {
        this.item = new ItemStack(material);
        this.meta = item.getItemMeta();
    }

    /** 1.8 的染色玻璃/羊毛要 data 值，这里支持。 */
    public ItemBuilder(Material material, int data) {
        this.item = new ItemStack(material, 1, (short) data);
        this.meta = item.getItemMeta();
    }

    /** 物品名：加粗非斜体。 */
    public ItemBuilder name(String legacy) {
        if (meta != null) {
            meta.setDisplayName(Messages.guiName(legacy));
        }
        return this;
    }

    /** 不加粗的名字（用于输入格提示等）。 */
    public ItemBuilder plainName(String legacy) {
        if (meta != null) {
            meta.setDisplayName(Messages.color(legacy));
        }
        return this;
    }

    /** lore：非斜体不加粗。 */
    public ItemBuilder lore(List<String> lines) {
        if (meta != null && lines != null && !lines.isEmpty()) {
            List<String> colored = new ArrayList<>();
            for (String l : lines) {
                colored.add(Messages.color(l));
            }
            meta.setLore(colored);
        }
        return this;
    }

    public ItemBuilder lore(String... lines) {
        List<String> list = new ArrayList<>();
        for (String l : lines) {
            list.add(l);
        }
        return lore(list);
    }

    /** 追加 lore。 */
    public ItemBuilder addLore(String... lines) {
        if (meta != null) {
            List<String> existing = meta.getLore();
            List<String> all = existing == null ? new ArrayList<>() : new ArrayList<>(existing);
            for (String l : lines) {
                all.add(Messages.color(l));
            }
            meta.setLore(all);
        }
        return this;
    }

    public ItemStack build() {
        if (meta != null) {
            item.setItemMeta(meta);
        }
        return item;
    }

    /** 快捷构造。 */
    public static ItemStack of(Material mat, String name, String... lore) {
        return new ItemBuilder(mat).name(name).lore(lore).build();
    }
}
