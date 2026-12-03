package com.kaisa.kscoinexchange;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * KsCoinExchange 主类（1.8.8 ~ 最新版 全版本通用，Java 8 字节码）。
 */
public final class KsCoinExchangePlugin extends JavaPlugin {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE;

    private RateManager rates;
    private DailyLimitTracker limits;
    private EconomyBridge economy;
    private ExchangeService service;
    private Messages messages;
    private GuiListener gui;
    private Path dataFile;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        this.messages = new Messages(this);
        this.dataFile = getDataFolder().toPath().resolve("rates.txt");

        this.economy = setupEconomy();

        this.rates = new RateManager(
                getConfig().getInt("settings.rate-min", 800),
                getConfig().getInt("settings.rate-max", 1200),
                getConfig().getInt("settings.history-days", 28),
                ThreadLocalRandom.current()
        );
        this.limits = new DailyLimitTracker(LocalDate.now(), readLimits());
        this.service = new ExchangeService(this);

        loadRates();
        rates.ensureToday(LocalDate.now());
        saveRates();

        PluginCommand exch = getCommand("exch");
        if (exch != null) {
            ExchCommand cmd = new ExchCommand(this);
            exch.setExecutor(cmd);
            exch.setTabCompleter(cmd);
        }
        PluginCommand admin = getCommand("exchadmin");
        if (admin != null) {
            ExchAdminCommand cmd = new ExchAdminCommand(this);
            admin.setExecutor(cmd);
            admin.setTabCompleter(cmd);
        }

        // GUI（内部按版本选输入方式）
        this.gui = new GuiListener(this);

        getServer().getPluginManager().registerEvents(new JoinListener(this), this);

        scheduleDailyRefresh();
        new BukkitRunnable() {
            @Override
            public void run() {
                LocalDate today = LocalDate.now();
                limits.rollDay(today);
                if (!rates.hasToday(today)) {
                    rates.ensureToday(today);
                    saveRates();
                }
            }
        }.runTaskTimer(this, 20L * 60, 20L * 300);

        if (economy.isReady()) {
            getLogger().info("KsCoinExchange 已启用。服务端 " + ServerVersion.get()
                    + "，今日汇率: 1 点券 = " + rates.getRateOrRoll(LocalDate.now()) + " 金币");
        } else {
            getLogger().warning("KsCoinExchange 已启用，但经济系统未就绪（Vault/PlayerPoints 缺失）。");
        }
    }

    @Override
    public void onDisable() {
        if (gui != null) gui.shutdown();
        saveRates();
    }

    private EconomyBridge setupEconomy() {
        Economy eco = null;
        if (getServer().getPluginManager().getPlugin("Vault") != null) {
            RegisteredServiceProvider<Economy> rsp = getServer().getServicesManager().getRegistration(Economy.class);
            if (rsp != null) {
                eco = rsp.getProvider();
            }
        }
        if (eco == null) {
            getLogger().severe("未找到 Vault 经济提供者，请确认已安装 Vault 及任意经济插件（如 EssentialsX）。");
        }
        org.black_ixx.playerpoints.PlayerPointsAPI ppApi = null;
        if (getServer().getPluginManager().getPlugin("PlayerPoints") instanceof org.black_ixx.playerpoints.PlayerPoints) {
            org.black_ixx.playerpoints.PlayerPoints pp =
                    (org.black_ixx.playerpoints.PlayerPoints) getServer().getPluginManager().getPlugin("PlayerPoints");
            ppApi = pp.getAPI();
        }
        if (ppApi == null) {
            getLogger().severe("未找到 PlayerPoints 插件，兑换功能不可用。");
        }
        return new EconomyBridge.VaultPlayerPoints(eco, ppApi);
    }

    // ------------------------------------------------------------------
    // 配置
    // ------------------------------------------------------------------

    public DailyLimitTracker.Limits readLimits() {
        int p = Math.max(0, getConfig().getInt("settings.daily-limit-points", 0));
        long c = Math.max(0, getConfig().getLong("settings.daily-limit-coins", 0));
        return new DailyLimitTracker.Limits(p, c);
    }

    public double fee() {
        double f = getConfig().getDouble("settings.point-to-coin-fee", 0.05);
        if (f < 0) f = 0;
        if (f >= 1) f = 0.99;
        return f;
    }

    public void reloadConfigSafe() {
        reloadConfig();
        messages = new Messages(this);
        try {
            rates.setRange(
                    getConfig().getInt("settings.rate-min", 800),
                    getConfig().getInt("settings.rate-max", 1200)
            );
        } catch (IllegalArgumentException ex) {
            getLogger().warning("config.yml 里的汇率区间无效，保留原区间: " + ex.getMessage());
        }
        rates.setHistoryDays(getConfig().getInt("settings.history-days", 28));
        limits.setLimits(readLimits());
        if (gui != null) gui.reload();
    }

    // ------------------------------------------------------------------
    // 每日刷新
    // ------------------------------------------------------------------

    private void scheduleDailyRefresh() {
        long delay = ticksUntil(getConfig().getString("settings.daily-reset-time", "04:00"));
        new BukkitRunnable() {
            @Override
            public void run() {
                LocalDate today = LocalDate.now();
                limits.rollDay(today);
                if (!rates.hasToday(today)) {
                    rates.ensureToday(today);
                    saveRates();
                    broadcastRate();
                }
                scheduleDailyRefresh();
            }
        }.runTaskLater(this, Math.max(20L, delay));
    }

    static long ticksUntil(String hhmm) {
        LocalTime t;
        try {
            t = LocalTime.parse(hhmm.trim());
        } catch (Exception ex) {
            t = LocalTime.of(4, 0);
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime next = now.toLocalDate().atTime(t);
        if (!next.isAfter(now)) {
            next = next.plusDays(1);
        }
        long seconds = Duration.between(now, next).getSeconds();
        return seconds * 20L;
    }

    private void broadcastRate() {
        String msg = Messages.color(messages.prefixed(
                messages.raw("rate-info")
                        .replace("{rate}", String.valueOf(rates.getRateOrRoll(LocalDate.now())))
                        .replace("{fee}", String.valueOf((int) Math.round(fee() * 100)))));
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.sendMessage(msg);
        }
    }

    // ------------------------------------------------------------------
    // 持久化：rates.txt  (每行: 日期|汇率|是否手动)
    // ------------------------------------------------------------------

    private void loadRates() {
        if (!Files.exists(dataFile)) {
            return;
        }
        try {
            List<String> lines = Files.readAllLines(dataFile, StandardCharsets.UTF_8);
            for (String line : lines) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] parts = line.split("\\|");
                if (parts.length < 2) continue;
                try {
                    LocalDate d = LocalDate.parse(parts[0].trim(), DATE_FMT);
                    int r = Integer.parseInt(parts[1].trim());
                    boolean manual = parts.length >= 3 && Boolean.parseBoolean(parts[2].trim());
                    rates.load(d, r, manual);
                } catch (Exception ignored) {
                }
            }
        } catch (IOException e) {
            getLogger().warning("读取 rates.txt 失败: " + e.getMessage());
        }
    }

    public void saveRates() {
        StringBuilder sb = new StringBuilder();
        sb.append("# KsCoinExchange 汇率历史  日期|汇率|手动\n");
        for (RateEntry e : rates.getAll()) {
            sb.append(e.date().format(DATE_FMT)).append('|').append(e.rate()).append('|').append(e.manual()).append('\n');
        }
        try {
            Files.createDirectories(dataFile.getParent());
            Files.write(dataFile, sb.toString().getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            getLogger().warning("保存 rates.txt 失败: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    // getter
    // ------------------------------------------------------------------

    public RateManager rates() {
        return rates;
    }

    public DailyLimitTracker limits() {
        return limits;
    }

    public EconomyBridge economy() {
        return economy;
    }

    public ExchangeService service() {
        return service;
    }

    public Messages messages() {
        return messages;
    }

    public GuiListener gui() {
        return gui;
    }
}
