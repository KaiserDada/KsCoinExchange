package com.kaisa.kscoinexchange;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 历史汇率界面（箱子）。每页 45 条 + 翻页按钮。1.8.8 兼容版。
 */
public final class HistoryMenu implements InventoryHolder {

    public static final int SIZE = 54;
    public static final int PER_PAGE = 45;
    public static final int SLOT_PREV = 45;
    public static final int SLOT_PAGE_INFO = 49;
    public static final int SLOT_NEXT = 53;

    private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("MM/dd");

    private final KsCoinExchangePlugin plugin;
    private final int page;
    private final Inventory inventory;

    private HistoryMenu(KsCoinExchangePlugin plugin, int page) {
        this.plugin = plugin;
        this.page = page;
        String title = Messages.guiName(plugin.messages().raw("gui.history-title"));
        this.inventory = Bukkit.createInventory(this, SIZE, title);
    }

    public static void open(KsCoinExchangePlugin plugin, Player p, int page) {
        List<RateEntry> all = plugin.rates().getRecent(plugin.rates().getHistoryDays(), LocalDate.now());
        int maxPage = Math.max(0, (all.size() - 1) / PER_PAGE);
        int pg = Math.max(0, Math.min(page, maxPage));
        HistoryMenu menu = new HistoryMenu(plugin, pg);
        menu.build(all, maxPage);
        p.openInventory(menu.inventory);
        Sounds.open(p);
    }

    private void build(List<RateEntry> all, int maxPage) {
        LocalDate today = LocalDate.now();
        int from = page * PER_PAGE;
        int to = Math.min(all.size(), from + PER_PAGE);
        int min = plugin.rates().getMin();
        int max = plugin.rates().getMax();
        int feePct = plugin.service().feePercent();

        for (int i = from; i < to; i++) {
            RateEntry e = all.get(i);
            int slot = i - from;
            boolean isToday = e.date().equals(today);
            List<String> lore = new ArrayList<>();
            lore.add("&71 点券 = &6" + ExchangeMath.format(e.rate()) + " 金币");
            lore.add("&7" + e.date().format(DateTimeFormatter.ISO_LOCAL_DATE) + (isToday ? " &a(今天)" : ""));
            lore.add("&7点券→金币手续费: &c" + feePct + "%");
            lore.add("");
            lore.add(isToday ? "&e当前有效汇率" : "&8历史记录");
            inventory.setItem(slot, new ItemBuilder(Materials.forRate(e.rate(), min, max))
                    .name(titleFor(e, isToday)).lore(lore).build());
        }

        if (page > 0) {
            inventory.setItem(SLOT_PREV, new ItemBuilder(Materials.arrow())
                    .name("&e上一页").lore("&7第 " + page + " 页").build());
        }
        inventory.setItem(SLOT_PAGE_INFO, new ItemBuilder(Material.PAPER)
                .name("&7第 &e" + (page + 1) + "&7/&e" + (maxPage + 1) + " 页")
                .lore("&8共 " + all.size() + " 条", "&7最近 " + plugin.rates().getHistoryDays() + " 天", "", "&7区间: &f" + min + " ~ " + max)
                .build());
        if (page < maxPage) {
            inventory.setItem(SLOT_NEXT, new ItemBuilder(Materials.arrow())
                    .name("&e下一页").lore("&7第 " + (page + 2) + " 页").build());
        }
    }

    private static String titleFor(RateEntry e, boolean isToday) {
        String tag = e.manual() ? " &d[手动]" : "";
        String dayTag = isToday ? "&a今天 " : "&7";
        return dayTag + e.date().format(DISPLAY) + tag;
    }

    public int page() {
        return page;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    public KsCoinExchangePlugin plugin() {
        return plugin;
    }
}
