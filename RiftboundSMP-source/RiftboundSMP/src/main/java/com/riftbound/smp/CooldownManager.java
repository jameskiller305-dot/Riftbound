package com.riftbound.smp;

import java.util.UUID;

/** Centralized, persistent cooldowns. Stored as absolute epoch-millis expiry. */
public final class CooldownManager {
    private final DataStore store;
    public CooldownManager(DataStore store) { this.store = store; }

    private String path(UUID p, String weapon, String slot) { return "cooldowns." + p + "." + weapon + "." + slot; }

    public long remainingMs(UUID p, String weapon, String slot) {
        long exp = store.cfg().getLong(path(p, weapon, slot), 0L);
        return Math.max(0L, exp - System.currentTimeMillis());
    }

    public void start(UUID p, String weapon, String slot, long seconds) {
        store.cfg().set(path(p, weapon, slot), System.currentTimeMillis() + seconds * 1000L);
        store.save();
    }

    public void reset(UUID p, String weapon) {
        store.cfg().set("cooldowns." + p + "." + weapon, null);
        store.save();
    }

    public void reset(UUID p) {
        store.cfg().set("cooldowns." + p, null);
        store.save();
    }
}
