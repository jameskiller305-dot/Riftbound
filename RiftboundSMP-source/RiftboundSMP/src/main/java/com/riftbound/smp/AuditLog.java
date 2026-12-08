package com.riftbound.smp;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.time.Instant;

public final class AuditLog {
    private final RiftboundPlugin plugin;
    private final File file;

    public AuditLog(RiftboundPlugin plugin) {
        this.plugin = plugin;
        plugin.getDataFolder().mkdirs();
        this.file = new File(plugin.getDataFolder(), "audit.log");
    }

    public synchronized void log(String actor, String action) {
        String line = Instant.now() + " [" + actor + "] " + action;
        plugin.getLogger().info("AUDIT " + line);
        try (FileWriter w = new FileWriter(file, true)) { w.write(line + System.lineSeparator()); }
        catch (IOException e) { plugin.getLogger().warning("Audit write failed: " + e.getMessage()); }
    }
}
