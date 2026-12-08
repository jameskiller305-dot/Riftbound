package com.riftbound.smp;

import org.bukkit.configuration.ConfigurationSection;

import java.util.HashMap;
import java.util.Map;

/** Persistent per-player counters (hit stacks, charges, souls). Keys use ':' (never '.'). Flushed periodically and on disable. */
public final class StackStore {
    private final DataStore store;
    private final Map<String, Integer> map = new HashMap<>();
    private boolean dirty;

    public StackStore(DataStore store) {
        this.store = store;
        ConfigurationSection s = store.cfg().getConfigurationSection("stacks");
        if (s != null) for (String k : s.getKeys(false)) map.put(k, s.getInt(k));
    }

    public int get(String key) { return map.getOrDefault(key, 0); }
    public void set(String key, int v) { if (v <= 0) map.remove(key); else map.put(key, v); dirty = true; }
    public int add(String key, int d) { int v = get(key) + d; set(key, v); return v; }
    public void removeWithSuffix(String suffix) { map.keySet().removeIf(k -> k.endsWith(suffix)); dirty = true; }

    public Map<String, Integer> snapshot() { return new HashMap<>(map); }

    public synchronized void flush() {
        if (!dirty) return;
        store.cfg().set("stacks", null);
        for (Map.Entry<String, Integer> e : map.entrySet()) store.cfg().set("stacks." + e.getKey(), e.getValue());
        store.save();
        dirty = false;
    }
}
