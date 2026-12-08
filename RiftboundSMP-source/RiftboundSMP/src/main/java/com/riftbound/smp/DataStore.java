package com.riftbound.smp;

import org.bukkit.configuration.file.YamlConfiguration;
import java.io.File;
import java.io.IOException;

/** Single YAML-backed persistent store (lives, cooldowns, doomsday state). */
public final class DataStore {
    private final RiftboundPlugin plugin;
    private final File file;
    private final YamlConfiguration cfg;

    public DataStore(RiftboundPlugin plugin) {
        this.plugin = plugin;
        plugin.getDataFolder().mkdirs();
        this.file = new File(plugin.getDataFolder(), "data.yml");
        this.cfg = YamlConfiguration.loadConfiguration(file);
    }

    public YamlConfiguration cfg() { return cfg; }

    public synchronized void save() {
        try { cfg.save(file); }
        catch (IOException e) { plugin.getLogger().severe("Could not save data.yml: " + e.getMessage()); }
    }
}
