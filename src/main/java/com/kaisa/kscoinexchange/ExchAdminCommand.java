package com.kaisa.kscoinexchange;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * /exchadmin 管理员指令（Java 8 语法）。
 */
public final class ExchAdminCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBS = Arrays.asList("set", "setrate", "reroll", "info", "reload");

    private final KsCoinExchangePlugin plugin;

    public ExchAdminCommand(KsCoinExchangePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        Messages msg = plugin.messages();
        if (args.length == 0) {
            sender.sendMessage(Messages.color(msg.raw("admin-help")));
            return true;
        }
        String sub = args[0].toLowerCase();
        if (equalsAny(sub, "help", "帮助", "?")) {
            sender.sendMessage(Messages.color(msg.raw("admin-help")));
        } else if (equalsAny(sub, "set", "range", "区间")) {
            setRange(sender, args);
        } else if (equalsAny(sub, "setrate", "rate", "今日")) {
            setRate(sender, args);
        } else if (equalsAny(sub, "reroll", "random", "重随")) {
            reroll(sender);
        } else if (equalsAny(sub, "info", "查看")) {
            info(sender);
        } else if (equalsAny(sub, "reload", "重载")) {
            plugin.reloadConfigSafe();
            msg.send(sender, "admin-reload", Maps.of());
        } else {
            msg.send(sender, "admin-usage", Maps.of());
        }
        return true;
    }

    private static boolean equalsAny(String s, String... options) {
        for (String o : options) {
            if (s.equalsIgnoreCase(o)) return true;
        }
        return false;
    }

    private void setRange(CommandSender sender, String[] args) {
        if (args.length < 3) {
            plugin.messages().send(sender, "admin-usage", Maps.of());
            return;
        }
        int min, max;
        try {
            min = Integer.parseInt(args[1]);
            max = Integer.parseInt(args[2]);
        } catch (NumberFormatException e) {
            plugin.messages().send(sender, "admin-invalid-range", Maps.of());
            return;
        }
        if (min <= 0 || max < min) {
            plugin.messages().send(sender, "admin-invalid-range", Maps.of());
            return;
        }
        plugin.rates().setRange(min, max);
        plugin.getConfig().set("settings.rate-min", min);
        plugin.getConfig().set("settings.rate-max", max);
        plugin.saveConfig();
        plugin.messages().send(sender, "admin-set", Maps.of(
                "min", ExchangeMath.format(min),
                "max", ExchangeMath.format(max)));
    }

    private void setRate(CommandSender sender, String[] args) {
        if (args.length < 2) {
            plugin.messages().send(sender, "admin-usage", Maps.of());
            return;
        }
        int rate;
        try {
            rate = Integer.parseInt(args[1]);
        } catch (NumberFormatException e) {
            plugin.messages().send(sender, "admin-invalid-rate", Maps.of());
            return;
        }
        if (rate <= 0) {
            plugin.messages().send(sender, "admin-invalid-rate", Maps.of());
            return;
        }
        RateEntry e = plugin.rates().setToday(LocalDate.now(), rate);
        plugin.saveRates();
        plugin.messages().send(sender, "admin-setrate", Maps.of("rate", ExchangeMath.format(e.rate())));
    }

    private void reroll(CommandSender sender) {
        RateEntry e = plugin.rates().rerollToday(LocalDate.now());
        plugin.saveRates();
        plugin.messages().send(sender, "admin-reroll", Maps.of(
                "rate", ExchangeMath.format(e.rate()),
                "min", ExchangeMath.format(plugin.rates().getMin()),
                "max", ExchangeMath.format(plugin.rates().getMax())));
    }

    private void info(CommandSender sender) {
        int rate = plugin.service().todayRate();
        LocalDate today = LocalDate.now();
        boolean manual = plugin.rates().get(today).isPresent() && plugin.rates().get(today).get().manual();
        sender.sendMessage(Messages.color("&e===== KsCoinExchange 汇率信息 ====="));
        sender.sendMessage(Messages.color("&7服务端版本: &f" + ServerVersion.get() + " &7输入方式: &f" + plugin.gui().providerName()));
        sender.sendMessage(Messages.color("&7今日汇率: &61 点券 = " + rate + " 金币" + (manual ? " &d[手动设定]" : " &7[每日随机]")));
        sender.sendMessage(Messages.color("&7随机区间: &f" + plugin.rates().getMin() + " ~ " + plugin.rates().getMax()));
        sender.sendMessage(Messages.color("&7点券→金币手续费: &c" + plugin.service().feePercent() + "%"));
        DailyLimitTracker.Limits lim = plugin.limits().getLimits();
        sender.sendMessage(Messages.color("&7每日限额: 点券 " + (lim.pointsPerDay() > 0 ? lim.pointsPerDay() : "无限")
                + "，金币 " + (lim.coinsPerDay() > 0 ? lim.coinsPerDay() : "无限")));
        sender.sendMessage(Messages.color("&7每日刷新时间: &f" + plugin.getConfig().getString("settings.daily-reset-time", "04:00")));
        sender.sendMessage(Messages.color("&7历史记录: &f" + plugin.rates().size() + " 天（保留 " + plugin.rates().getHistoryDays() + " 天）"));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (String s : SUBS) {
                if (s.startsWith(args[0].toLowerCase())) out.add(s);
            }
        } else if (args.length == 2 && (args[0].equalsIgnoreCase("set") || args[0].equalsIgnoreCase("setrate"))) {
            if (args[0].equalsIgnoreCase("set")) {
                out.add(String.valueOf(plugin.rates().getMin()));
            } else {
                out.add(String.valueOf(plugin.service().todayRate()));
            }
        } else if (args.length == 3 && args[0].equalsIgnoreCase("set")) {
            out.add(String.valueOf(plugin.rates().getMax()));
        }
        return out;
    }
}
