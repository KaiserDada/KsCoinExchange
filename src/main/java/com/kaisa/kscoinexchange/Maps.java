package com.kaisa.kscoinexchange;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Java 8 兼容的 Maps.of() 替代（Map.of 是 Java 9+）。
 */
public final class Maps {

    private Maps() {
    }

    public static Map<String, String> of() {
        return Collections.emptyMap();
    }

    public static Map<String, String> of(String k1, String v1) {
        Map<String, String> m = new LinkedHashMap<>(2);
        m.put(k1, v1);
        return m;
    }

    public static Map<String, String> of(String k1, String v1, String k2, String v2) {
        Map<String, String> m = new LinkedHashMap<>(4);
        m.put(k1, v1);
        m.put(k2, v2);
        return m;
    }

    public static Map<String, String> of(String k1, String v1, String k2, String v2, String k3, String v3) {
        Map<String, String> m = new LinkedHashMap<>(4);
        m.put(k1, v1);
        m.put(k2, v2);
        m.put(k3, v3);
        return m;
    }

    public static Map<String, String> of(String k1, String v1, String k2, String v2, String k3, String v3, String k4, String v4) {
        Map<String, String> m = new LinkedHashMap<>(6);
        m.put(k1, v1);
        m.put(k2, v2);
        m.put(k3, v3);
        m.put(k4, v4);
        return m;
    }

    public static Map<String, String> of(String k1, String v1, String k2, String v2, String k3, String v3, String k4, String v4, String k5, String v5) {
        Map<String, String> m = new LinkedHashMap<>(8);
        m.put(k1, v1);
        m.put(k2, v2);
        m.put(k3, v3);
        m.put(k4, v4);
        m.put(k5, v5);
        return m;
    }

    /** 可变 map（Java 9 的 Map.of 是不可变的，这里统一给可变，避免 UnsupportedOperationException）。 */
    public static Map<String, String> mutable() {
        return new HashMap<>();
    }
}
