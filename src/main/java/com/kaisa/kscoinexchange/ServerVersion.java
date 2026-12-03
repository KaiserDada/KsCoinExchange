package com.kaisa.kscoinexchange;

import org.bukkit.Bukkit;

/**
 * 服务端版本识别。解析 Bukkit.getBukkitVersion() 形如 "1.8.8-R0.1-SNAPSHOT" 或 "1.21.8-R0.1-SNAPSHOT"。
 *
 * <p>注意 1.21.11 之后 Mojang 把版本号改成了 "26.x"（年份.序号），所以解析时同时支持两段和三段数字。
 */
public final class ServerVersion implements Comparable<ServerVersion> {

    private static ServerVersion cached;

    public final int major;   // 1 或 26
    public final int minor;   // 8 / 21
    public final int patch;   // 8
    public final String raw;

    private ServerVersion(String raw, int major, int minor, int patch) {
        this.raw = raw;
        this.major = major;
        this.minor = minor;
        this.patch = patch;
    }

    /** 解析并缓存当前服务端版本。 */
    public static ServerVersion get() {
        if (cached == null) {
            cached = parse(Bukkit.getBukkitVersion());
        }
        return cached;
    }

    /** 解析形如 "1.8.8-R0.1-SNAPSHOT" / "1.21-R0.1-SNAPSHOT" / "26.1-R0.1-SNAPSHOT" 的字符串。 */
    public static ServerVersion parse(String bukkitVersion) {
        String s = bukkitVersion == null ? "" : bukkitVersion.trim();
        int dash = s.indexOf('-');
        if (dash > 0) {
            s = s.substring(0, dash);
        }
        String[] parts = s.split("\\.");
        int major = 0, minor = 0, patch = 0;
        try {
            if (parts.length > 0) major = Integer.parseInt(parts[0].trim());
            if (parts.length > 1) minor = Integer.parseInt(parts[1].trim());
            if (parts.length > 2) {
                String p = parts[2].trim();
                // 去掉可能的 "pre"/"rc" 后缀
                int i = 0;
                while (i < p.length() && Character.isDigit(p.charAt(i))) i++;
                patch = Integer.parseInt(p.substring(0, i));
            }
        } catch (NumberFormatException ignored) {
            // 保留默认 0
        }
        return new ServerVersion(bukkitVersion, major, minor, patch);
    }

    /** 主版本比较：先比 major，再 minor，再 patch。 */
    @Override
    public int compareTo(ServerVersion o) {
        int c = Integer.compare(major, o.major);
        if (c != 0) return c;
        c = Integer.compare(minor, o.minor);
        if (c != 0) return c;
        return Integer.compare(patch, o.patch);
    }

    public boolean isAtLeast(int maj, int min) {
        return isAtLeast(maj, min, 0);
    }

    public boolean isAtLeast(int maj, int min, int pat) {
        return compareTo(new ServerVersion("", maj, min, pat)) >= 0;
    }

    public boolean isBelow(int maj, int min) {
        return compareTo(new ServerVersion("", maj, min, 0)) < 0;
    }

    // ---- 常用判断 ----

    /** 1.20.4+ 有原生 openAnvil。 */
    public boolean hasNativeAnvil() {
        // 26.x 永远视为有
        if (major >= 26) return true;
        return isAtLeast(1, 20, 4);
    }

    /** 1.13+ 可以用 ProtocolLib 5.x 做铁砧。 */
    public boolean supportsProtocolLibAnvil() {
        if (major >= 26) return true;
        return isAtLeast(1, 13);
    }

    /** 1.13+ Material 是接口，名字统一。 */
    public boolean isFlat() {
        if (major >= 26) return true;
        return isAtLeast(1, 13);
    }

    /** 1.9+ Sound 有 ENTITY_ 前缀。 */
    public boolean hasEntitySounds() {
        if (major >= 26) return true;
        return isAtLeast(1, 9);
    }

    /** 1.13+ 有 SUNFLOWER；1.8 用 GOLD_NUGGET 代替。 */
    public boolean hasSunflower() {
        if (major >= 26) return true;
        return isAtLeast(1, 9);
    }

    @Override
    public String toString() {
        return raw;
    }
}
