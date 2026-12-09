package com.riftbound.smp;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import net.kyori.adventure.text.format.TextDecoration;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Doomsday three-life system. Inactive until Doomsday is started. */
public final class LifeManager implements Listener {
    private final RiftboundPlugin plugin;
    private final DataStore store;
    private final Map<UUID, Long> lastDeathMs = new HashMap<>();
    private int minuteCounter = 0;

    public LifeManager(RiftboundPlugin plugin, DataStore store) { this.plugin = plugin; this.store = store; }

    public boolean isActive() { return store.cfg().getBoolean("doomsday.active", false); }

    public void setActive(boolean on) {
        store.cfg().set("doomsday.active", on);
        store.save();
        for (Player p : Bukkit.getOnlinePlayers()) refresh(p);
    }

    public int getLives(UUID id) {
        return store.cfg().getInt("lives." + id, plugin.getConfig().getInt("lives.starting", 3));
    }

    public void setLives(UUID id, int lives) {
        store.cfg().set("lives." + id, Math.max(0, Math.min(3, lives)));
        store.save();
        Player p = Bukkit.getPlayer(id);
        if (p != null) refresh(p);
    }

    public String stage(int lives) {
        return switch (lives) { case 3 -> "Awakened"; case 2 -> "Fractured"; case 1 -> "Forsaken"; default -> "Riftbanished"; };
    }

    private TextColor color(int lives) {
        return switch (lives) { case 2 -> NamedTextColor.YELLOW; case 1 -> NamedTextColor.DARK_RED; case 0 -> NamedTextColor.DARK_GRAY; default -> NamedTextColor.WHITE; };
    }

    /** Rift sigil: filled diamonds = lives left, hollow = lives lost. 0 lives = skull. */
    private Component sigil(int lives) {
        if (lives <= 0) return Component.text("\u2620", NamedTextColor.DARK_GRAY, TextDecoration.BOLD);
        TextColor c = color(lives);
        Component out = Component.text("\u00AB", NamedTextColor.DARK_GRAY);
        for (int i = 1; i <= 3; i++)
            out = out.append(i <= lives ? Component.text("\u25C6", c, TextDecoration.BOLD)
                                        : Component.text("\u25C7", NamedTextColor.DARK_GRAY));
        return out.append(Component.text("\u00BB ", NamedTextColor.DARK_GRAY));
    }

    /** Scoreboard team per life count so the sigil shows over the head (nametag), not just in tab. */
    private Team team(int lives) {
        Scoreboard sb = Bukkit.getScoreboardManager().getMainScoreboard();
        String name = "rb_life_" + lives;
        Team t = sb.getTeam(name);
        if (t == null) t = sb.registerNewTeam(name);
        t.prefix(sigil(lives));
        t.color(lives == 2 ? NamedTextColor.YELLOW : lives == 1 ? NamedTextColor.DARK_RED
                : lives <= 0 ? NamedTextColor.DARK_GRAY : NamedTextColor.WHITE);
        return t;
    }

    private void leaveTeams(Player p) {
        Scoreboard sb = Bukkit.getScoreboardManager().getMainScoreboard();
        for (int i = 0; i <= 3; i++) {
            Team t = sb.getTeam("rb_life_" + i);
            if (t != null && t.hasEntry(p.getName())) t.removeEntry(p.getName());
        }
    }

    public void clearTeams() {
        Scoreboard sb = Bukkit.getScoreboardManager().getMainScoreboard();
        for (int i = 0; i <= 3; i++) { Team t = sb.getTeam("rb_life_" + i); if (t != null) t.unregister(); }
    }

    public void refresh(Player p) {
        if (!isActive()) { p.playerListName(null); p.displayName(null); leaveTeams(p); return; }
        int l = getLives(p.getUniqueId());
        Component name = Component.text(p.getName(), color(l));
        p.playerListName(sigil(l).append(name));   // tab list
        p.displayName(name);
        leaveTeams(p);
        team(Math.max(0, Math.min(3, l))).addEntry(p.getName()); // nametag
        if (l == 0 && p.getGameMode() != GameMode.SPECTATOR) p.setGameMode(GameMode.SPECTATOR);
        if (l > 0 && store.cfg().getBoolean("banished." + p.getUniqueId(), false)) { // revived while offline or online
            store.cfg().set("banished." + p.getUniqueId(), null); store.save();
            p.setGameMode(GameMode.SURVIVAL);
        }
    }

    public void start() {
        // Every second: particles for Fractured players. Every minute: location reveals.
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!isActive()) return;
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (getLives(p.getUniqueId()) == 2)
                    p.getWorld().spawnParticle(Particle.PORTAL, p.getLocation().add(0, 1, 0), 12, 0.4, 0.8, 0.4, 0.1);
            }
        }, 20L, 20L);
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!isActive()) return;
            minuteCounter++;
            int fr = plugin.getConfig().getInt("lives.reveal-fractured-minutes", 10);
            int fo = plugin.getConfig().getInt("lives.reveal-forsaken-minutes", 5);
            for (Player p : Bukkit.getOnlinePlayers()) {
                int l = getLives(p.getUniqueId());
                boolean reveal = (l == 2 && minuteCounter % fr == 0) || (l == 1 && minuteCounter % fo == 0);
                if (reveal) {
                    Location loc = p.getLocation();
                    Bukkit.broadcast(Component.text(p.getName() + " (" + stage(l) + ") is at "
                            + loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ()
                            + " in " + loc.getWorld().getName(), color(l)));
                }
            }
        }, 1200L, 1200L);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent e) {
        if (!isActive()) return;
        Player p = e.getPlayer();
        long now = System.currentTimeMillis();
        Long last = lastDeathMs.get(p.getUniqueId());
        if (last != null && now - last < 2000L) return; // duplicate processing guard
        lastDeathMs.put(p.getUniqueId(), now);
        int l = getLives(p.getUniqueId());
        if (l <= 0) return;
        setLives(p.getUniqueId(), l - 1); // PvP and environmental deaths both count
        if (l - 1 == 0) { store.cfg().set("banished." + p.getUniqueId(), true); store.save(); }
        // TODO (not implemented): bounty for the killer of a Forsaken player.
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        Bukkit.getScheduler().runTask(plugin, () -> refresh(e.getPlayer()));
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) { refresh(e.getPlayer()); }

    /** Forsaken: Strength I + Speed I while in combat. */
    @EventHandler(ignoreCancelled = true)
    public void onCombat(EntityDamageByEntityEvent e) {
        if (!isActive()) return;
        if (e.getEntity() instanceof Player v) forsaken(v);
        if (e.getDamager() instanceof Player d) forsaken(d);
    }

    private void forsaken(Player p) {
        if (getLives(p.getUniqueId()) != 1) return;
        p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 200, 0, true, true));
        p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 200, 0, true, true));
    }
}
