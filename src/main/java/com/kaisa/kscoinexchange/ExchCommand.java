package com.kaisa.kscoinexchange;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * /exch 玩家指令（Java 8 语法）。
 */
public final class ExchCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBS = Arrays.asList("gui", "rate", "history", "c2p", "p2c", "help");

    private final KsCoinExchangePlugin plugin;

    public ExchCommand(KsCoinExchangePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        Messages msg = plugin.messages();
        if (args.length == 0) {
            if (!(sender instanceof Player)) {
                sender.sendMessage(Messages.color(msg.raw("help")));
                return true;
            }
            Player p = (Player) sender;
            if (!plugin.economy().isReady()) {
                msg.send(p, "economy-not-ready", Maps.of());
                return true;
            }
            MainMenu.open(plugin, p);
            return true;
        }

        String sub = args[0].toLowerCase();
        if (equalsAny(sub, "help", "帮助", "?")) {
            sender.sendMessage(Messages.color(msg.raw("help")));
        } else if (equalsAny(sub, "rate", "汇率", "rateinfo")) {
            sendRate(sender);
        } else if (equalsAny(sub, "gui", "menu", "菜单")) {
            if (!(sender instanceof Player)) {
                msg.send(sender, "player-only", Maps.of());
                return true;
            }
            Player p = (Player) sender;
            if (!plugin.economy().isReady()) {
                msg.send(p, "economy-not-ready", Maps.of());
                return true;
            }
            MainMenu.open(plugin, p);
        } else if (equalsAny(sub, "history", "历史", "lishi")) {
            if (!(sender instanceof Player)) {
                msg.send(sender, "player-only", Maps.of());
                return true;
            }
            HistoryMenu.open(plugin, (Player) sender, 0);
        } else if (equalsAny(sub, "coin2point", "c2p", "金币换点券")) {
            exchange(sender, args, ExchangeMath.Direction.COIN_TO_POINT);
        } else if (equalsAny(sub, "point2coin", "p2c", "点券换金币")) {
            exchange(sender, args, ExchangeMath.Direction.POINT_TO_COIN);
        } else {
            sender.sendMessage(Messages.color(msg.raw("help")));
        }
        return true;
    }

    private static boolean equalsAny(String s, String... options) {
        for (String o : options) {
            if (s.equalsIgnoreCase(o)) return true;
        }
        return false;
    }

    private void sendRate(CommandSender sender) {
        int rate = plugin.service().todayRate();
        plugin.messages().send(sender, "rate-info", Maps.of(
                "rate", ExchangeMath.format(rate),
                "fee", String.valueOf(plugin.service().feePercent())));
        plugin.messages().send(sender, "rate-range", Maps.of(
                "min", ExchangeMath.format(plugin.rates().getMin()),
                "max", ExchangeMath.format(plugin.rates().getMax())));
    }

    private void exchange(CommandSender sender, String[] args, ExchangeMath.Direction dir) {
        if (!(sender instanceof Player)) {
            plugin.messages().send(sender, "player-only", Maps.of());
            return;
        }
        Player p = (Player) sender;
        if (args.length < 2) {
            p.sendMessage(Messages.color("&c用法: /exch " + (dir == ExchangeMath.Direction.COIN_TO_POINT ? "c2p" : "p2c") + " <点券数>"));
            return;
        }
        int points = ExchangeMath.parsePoints(args[1]);
        if (points <= 0) {
            plugin.messages().send(p, "not-a-number", Maps.of());
            return;
        }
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

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (String s : SUBS) {
                if (s.startsWith(args[0].toLowerCase())) out.add(s);
            }
        } else if (args.length == 2 && (args[0].equalsIgnoreCase("c2p") || args[0].equalsIgnoreCase("p2c"))) {
            if (sender instanceof Player && plugin.economy().isReady()) {
                Player p = (Player) sender;
                List<String> candidates = new ArrayList<>(Arrays.asList("1", "10", "100"));
                int rate = plugin.service().todayRate();
                if (args[0].equalsIgnoreCase("c2p")) {
                    long coins = plugin.economy().getCoins(p);
                    candidates.add(String.valueOf(Math.max(1, Math.min(Integer.MAX_VALUE, coins / Math.max(1, rate)))));
                } else {
                    candidates.add(String.valueOf(Math.max(1, plugin.economy().getPoints(p))));
                }
                for (String s : candidates) {
                    if (s.startsWith(args[1])) out.add(s);
                }
            }
        }
        return out;
    }
}
