package com.kaisa.kscoinexchange;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.TreeMap;

/**
 * 纯逻辑的汇率引擎，不依赖 Bukkit，方便单元测试。
 *
 * <p>规则：
 * <ul>
 *   <li>每日在 [min, max] 区间内随机取一个整数作为当日汇率（1 点券 = rate 金币）。</li>
 *   <li>管理员可手动设定当日汇率（manual=true），手动值当日不会被随机覆盖。</li>
 *   <li>区间变更只影响之后的随机，不改变已经确定的今日汇率（除非 reroll）。</li>
 *   <li>历史记录按日期升序保存，最多保留 historyDays 天。</li>
 * </ul>
 */
public final class RateManager {

    private final Random random;
    private final TreeMap<LocalDate, RateEntry> history = new TreeMap<>();
    private int min;
    private int max;
    private int historyDays;

    public RateManager(int min, int max, int historyDays, Random random) {
        if (min <= 0 || max < min) {
            throw new IllegalArgumentException("invalid range: " + min + "~" + max);
        }
        this.min = min;
        this.max = max;
        this.historyDays = Math.max(1, historyDays);
        this.random = random == null ? new Random() : random;
    }

    public RateManager(int min, int max, int historyDays) {
        this(min, max, historyDays, null);
    }

    // ------------------------------------------------------------------
    // 区间 / 配置
    // ------------------------------------------------------------------

    public int getMin() {
        return min;
    }

    public int getMax() {
        return max;
    }

    public void setRange(int newMin, int newMax) {
        if (newMin <= 0 || newMax < newMin) {
            throw new IllegalArgumentException("invalid range: " + newMin + "~" + newMax);
        }
        this.min = newMin;
        this.max = newMax;
    }

    public int getHistoryDays() {
        return historyDays;
    }

    public void setHistoryDays(int days) {
        this.historyDays = Math.max(1, days);
        trim();
    }

    // ------------------------------------------------------------------
    // 当日汇率
    // ------------------------------------------------------------------

    /**
     * 确保今天有汇率。如果没有，就随机一个（若当天是手动设定过的则保留）。
     *
     * @return 今天的汇率记录
     */
    public RateEntry ensureToday(LocalDate today) {
        RateEntry e = history.get(today);
        if (e != null) {
            return e;
        }
        int rate = randomRate();
        RateEntry created = new RateEntry(today, rate, false);
        history.put(today, created);
        trim();
        return created;
    }

    /** 今日是否已经生成过汇率。 */
    public boolean hasToday(LocalDate today) {
        return history.containsKey(today);
    }

    /** 获取今日汇率，若无则返回空。 */
    public Optional<RateEntry> get(LocalDate date) {
        return Optional.ofNullable(history.get(date));
    }

    /** 当日汇率（整数），若没有记录则先随机生成。 */
    public int getRateOrRoll(LocalDate today) {
        return ensureToday(today).rate();
    }

    /**
     * 重新随机今日汇率（无视是否手动设定）。
     */
    public RateEntry rerollToday(LocalDate today) {
        int rate = randomRate();
        RateEntry e = new RateEntry(today, rate, false);
        history.put(today, e);
        return e;
    }

    /**
     * 管理员手动设定今日汇率。
     */
    public RateEntry setToday(LocalDate today, int rate) {
        RateEntry e = new RateEntry(today, rate, true);
        history.put(today, e);
        return e;
    }

    /** 从历史记录里加载（从文件恢复）。 */
    public void load(LocalDate date, int rate, boolean manual) {
        history.put(date, new RateEntry(date, rate, manual));
    }

    // ------------------------------------------------------------------
    // 历史
    // ------------------------------------------------------------------

    /** 全部历史记录（按日期升序），只读。 */
    public List<RateEntry> getAll() {
        return Collections.unmodifiableList(new ArrayList<>(history.values()));
    }

    /** 最近 n 天（含今天），按日期降序（最新的在前）。 */
    public List<RateEntry> getRecent(int n, LocalDate today) {
        List<RateEntry> all = new ArrayList<>(history.headMap(today, true).values());
        Collections.reverse(all);
        return java.util.Collections.unmodifiableList(new java.util.ArrayList<>(all.size() > n ? all.subList(0, n) : all));
    }

    /** 历史记录条数。 */
    public int size() {
        return history.size();
    }

    // ------------------------------------------------------------------
    // 内部
    // ------------------------------------------------------------------

    private int randomRate() {
        if (min == max) {
            return min;
        }
        return min + random.nextInt(max - min + 1);
    }

    private void trim() {
        while (history.size() > historyDays) {
            history.pollFirstEntry();
        }
    }
}
