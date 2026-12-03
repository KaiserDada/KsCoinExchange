package com.kaisa.kscoinexchange;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.time.LocalDate;

/**
 * 玩家进入时：确保今日汇率已生成，并把限额表滚到今天。
 */
public final class JoinListener implements Listener {

    private final KsCoinExchangePlugin plugin;

    public JoinListener(KsCoinExchangePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        LocalDate today = LocalDate.now();
        plugin.limits().rollDay(today);
        if (!plugin.rates().hasToday(today)) {
            plugin.rates().ensureToday(today);
            plugin.saveRates();
        }
    }
}
