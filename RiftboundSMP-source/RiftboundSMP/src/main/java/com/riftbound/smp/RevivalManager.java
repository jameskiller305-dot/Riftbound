package com.riftbound.smp;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;

/**
 * Standard revival (restores exactly 1 life) and the secret mass revival.
 * Ingredients are validated at start, re-validated every pulse, and only consumed at completion.
 * Interruptions (disconnect, death, moving away, missing items) cancel without consuming anything.
 */
public final class RevivalManager implements Listener {
    private static final class Ritual {
        final UUID caster; final UUID target; final String altar; final boolean mass; BukkitRunnable task; int pulse;
        Ritual(UUID c, UUID t, String a, boolean m) { caster = c; target = t; altar = a; mass = m; }
    }

    private final RiftboundPlugin plugin;
    private final Map<UUID, Ritual> byCaster = new HashMap<>();
    private final Set<UUID> targets = new HashSet<>();
    private final Set<String> busyAltars = new HashSet<>();

    public RevivalManager(RiftboundPlugin plugin) { this.plugin = plugin; }

    private ItemManager items() { return plugin.items(); }
    private int cfgI(String k, int d) { return plugin.getConfig().getInt("revival." + k, d); }
    private void say(Player p, String m) { p.sendMessage(Component.text(m, NamedTextColor.LIGHT_PURPLE)); }

    public String status() {
        return "activeRituals=" + byCaster.size() + " busyAltars=" + busyAltars + " massUses=" + plugin.store().cfg().getInt("revival.mass-uses", 0) + "/" + cfgI("mass-max-uses", 1);
    }

    public void cancelAll(String reason) {
        for (Ritual r : new ArrayList<>(byCaster.values())) abort(r, reason);
    }

    public void resetCooldowns() { plugin.store().cfg().set("revival.core-cooldown", null); plugin.store().save(); }
    public void resetMassUses() { plugin.store().cfg().set("revival.mass-uses", 0); plugin.store().save(); }

    private void abort(Ritual r, String reason) {
        if (r.task != null) r.task.cancel();
        byCaster.remove(r.caster); targets.remove(r.target); busyAltars.remove(r.altar);
        Player c = Bukkit.getPlayer(r.caster);
        if (c != null) say(c, "The ritual fails: " + reason + " Nothing was consumed.");
    }

    /** Returns null if the ritual could be validated right now, otherwise the reason it cannot. */
    private String validateStandard(Player c, OfflinePlayer target, String altarId) {
        if (!plugin.lives().isActive()) return "The revival rites only work once Doomsday has begun.";
        AltarManager.AltarDef a = plugin.altars().get(altarId);
        if (a == null) return "You must stand within " + cfgI("max-distance", 5) + " blocks of an initialized altar.";
        if (!items().has(c, a.coreId())) return "You need the genuine " + items().def(a.coreId()).name() + " for this altar.";
        if (items().count(c, "echo_of_life") < cfgI("echo-cost", 1)) return "You need " + cfgI("echo-cost", 1) + " Echo of Life.";
        if (items().count(c, "riftbound_ash") < cfgI("ash-cost", 1)) return "You need " + cfgI("ash-cost", 1) + " Riftbound Ash.";
        int lives = plugin.lives().getLives(target.getUniqueId());
        boolean ok = plugin.getConfig().getBoolean("revival.allow-below-max", false) ? lives < 3 : lives <= 0;
        if (!ok) return target.getName() + " does not need reviving.";
        long until = plugin.store().cfg().getLong("revival.core-cooldown." + a.coreId(), 0L);
        if (until > System.currentTimeMillis()) return "That Core is still recovering (" + ((until - System.currentTimeMillis()) / 60000 + 1) + " min).";
        return null;
    }

    public void startStandard(Player c, String targetName) {
        if (byCaster.containsKey(c.getUniqueId())) { say(c, "You are already performing a ritual."); return; }
        OfflinePlayer t = Bukkit.getOfflinePlayerIfCached(targetName);
        if (t == null) { say(c, "Unknown player."); return; }
        if (t.getUniqueId().equals(c.getUniqueId())) { say(c, "You cannot revive yourself."); return; }
        if (targets.contains(t.getUniqueId())) { say(c, "A ritual for that player is already underway."); return; }
        String altar = plugin.altars().nearest(c.getLocation(), cfgI("max-distance", 5));
        String err = validateStandard(c, t, altar);
        if (err != null) { say(c, err); return; }
        if (busyAltars.contains(altar)) { say(c, "That altar is in use."); return; }
        Ritual r = new Ritual(c.getUniqueId(), t.getUniqueId(), altar, false);
        byCaster.put(c.getUniqueId(), r); targets.add(t.getUniqueId()); busyAltars.add(altar);
        say(c, "The ritual begins. Stay near the altar and keep your ingredients.");
        int pulses = Math.max(1, cfgI("channel-seconds", 9) / 3);
        r.task = new BukkitRunnable() {
            public void run() {
                Player cc = Bukkit.getPlayer(r.caster);
                if (cc == null || cc.isDead()) { abort(r, "the caster is gone."); return; }
                String near = plugin.altars().nearest(cc.getLocation(), cfgI("max-distance", 5));
                if (!r.altar.equals(near)) { abort(r, "you left the altar."); return; }
                String e = validateStandard(cc, t, r.altar);
                if (e != null) { abort(r, e); return; }
                r.pulse++;
                Location l = plugin.altars().location(r.altar);
                if (l != null) l.getWorld().spawnParticle(org.bukkit.Particle.SOUL, l.clone().add(0.5, 1, 0.5), 40, 0.6, 1, 0.6, 0.02);
                say(cc, "Pulse " + r.pulse + "/" + pulses);
                if (r.pulse >= pulses) completeStandard(r, cc, t);
            }
        };
        r.task.runTaskTimer(plugin, 60L, 60L);
    }

    private void completeStandard(Ritual r, Player c, OfflinePlayer t) {
        r.task.cancel();
        byCaster.remove(r.caster); targets.remove(r.target); busyAltars.remove(r.altar);
        // Final validation happened this tick; consume now (never before validation).
        AltarManager.AltarDef a = plugin.altars().get(r.altar);
        if (!items().consume(c, "echo_of_life", cfgI("echo-cost", 1)) || !items().consume(c, "riftbound_ash", cfgI("ash-cost", 1))) {
            say(c, "The ritual fails: ingredients vanished. Nothing further was consumed."); return;
        }
        plugin.lives().setLives(t.getUniqueId(), 1); // exactly 1 life
        plugin.store().cfg().set("revival.core-cooldown." + a.coreId(), System.currentTimeMillis() + cfgI("core-cooldown-minutes", 60) * 60000L);
        plugin.store().save();
        plugin.audit().log(c.getName(), "standard revival of " + t.getName() + " at " + r.altar);
        Bukkit.broadcast(Component.text(t.getName() + " has been pulled back from the Rift.", NamedTextColor.LIGHT_PURPLE));
    }

    // ---- mass revival ----

    private String validateMass(Player c) {
        if (!plugin.lives().isActive()) return "Doomsday has not begun.";
        String near = plugin.altars().nearest(c.getLocation(), cfgI("max-distance", 5));
        if (!"forgotten".equals(near)) return "The hidden ritual must be performed at the Altar of the Forgotten.";
        PuzzleManager pz = plugin.puzzles();
        if (!pz.flag(c.getUniqueId(), "hidden_revival")) return "You have not uncovered the hidden ritual.";
        for (String id : List.of("first_seal", "ember_sequence", "forgotten_names"))
            if (!pz.solvedGlobally(id)) return "All three altars must have been awakened.";
        for (String core : List.of("core_void", "core_embers", "core_forgotten")) if (!items().has(c, core)) return "You need all three genuine Cores.";
        for (String rune : List.of("rune_void", "rune_embers", "rune_life", "rune_binding")) if (!items().has(c, rune)) return "You need all four runes.";
        for (String b : List.of("three_seals", "kings_confession", "last_truth")) if (!items().hasBook(c, b)) return "You lack the lore books the ritual requires.";
        String vessel = plugin.getConfig().getString("revival.mass-vessel", "heart_of_the_rift");
        String sacrifice = plugin.getConfig().getString("revival.mass-sacrifice", "first_core");
        if (!items().has(c, vessel)) return "You need the vessel (" + items().def(vessel).name() + ").";
        if (!items().has(c, sacrifice)) return "You need the irreplaceable sacrifice (" + items().def(sacrifice).name() + ").";
        if (plugin.store().cfg().getInt("revival.mass-uses", 0) >= cfgI("mass-max-uses", 1)) return "The prison can bear no more. The ritual can never be performed again.";
        return null;
    }

    public void startMass(Player c) {
        if (byCaster.containsKey(c.getUniqueId())) { say(c, "You are already performing a ritual."); return; }
        String err = validateMass(c);
        if (err != null) { say(c, err); return; }
        if (busyAltars.contains("forgotten")) { say(c, "That altar is in use."); return; }
        Ritual r = new Ritual(c.getUniqueId(), c.getUniqueId(), "forgotten", true);
        byCaster.put(c.getUniqueId(), r); busyAltars.add("forgotten");
        Bukkit.broadcast(Component.text("The ground trembles. Something ancient stirs at the Altar of the Forgotten.", NamedTextColor.DARK_PURPLE));
        int pulses = Math.max(1, cfgI("mass-channel-seconds", 15) / 3);
        r.task = new BukkitRunnable() {
            public void run() {
                Player cc = Bukkit.getPlayer(r.caster);
                if (cc == null || cc.isDead()) { abort(r, "the caster is gone."); return; }
                String e = validateMass(cc);
                if (e != null) { abort(r, e); return; }
                r.pulse++;
                say(cc, "Pulse " + r.pulse + "/" + pulses);
                if (r.pulse >= pulses) completeMass(r, cc);
            }
        };
        r.task.runTaskTimer(plugin, 60L, 60L);
    }

    private void completeMass(Ritual r, Player c) {
        r.task.cancel();
        byCaster.remove(r.caster); busyAltars.remove(r.altar);
        String vessel = plugin.getConfig().getString("revival.mass-vessel", "heart_of_the_rift");
        String sacrifice = plugin.getConfig().getString("revival.mass-sacrifice", "first_core");
        boolean ok = items().consume(c, sacrifice, 1) && items().consume(c, vessel, 1)
                && items().consume(c, "core_void", 1) && items().consume(c, "core_embers", 1) && items().consume(c, "core_forgotten", 1);
        if (!ok) { say(c, "The ritual collapses: an ingredient vanished mid-ritual."); plugin.audit().log(c.getName(), "mass revival FAILED mid-consume (possible exploit attempt)"); return; }
        var cfg = plugin.store().cfg();
        cfg.set("revival.mass-uses", cfg.getInt("revival.mass-uses", 0) + 1);
        int revived = 0;
        ConfigurationSection sec = cfg.getConfigurationSection("lives");
        if (sec != null) for (String k : sec.getKeys(false)) {
            if (sec.getInt(k) <= 0) { plugin.lives().setLives(UUID.fromString(k), 1); revived++; }
        }
        cfg.set("story.prison-weakened", true); // major story consequence, persisted
        plugin.store().save();
        plugin.audit().log(c.getName(), "MASS REVIVAL performed; revived=" + revived);
        Bukkit.broadcast(Component.text("The Cores crumble to dust. " + revived + " lost soul(s) return, and the prison weakens. Something below is now awake.", NamedTextColor.DARK_PURPLE));
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.getWorld().strikeLightningEffect(p.getLocation());
            p.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 200, 0));
        }
    }

    @EventHandler public void onQuit(PlayerQuitEvent e) { Ritual r = byCaster.get(e.getPlayer().getUniqueId()); if (r != null) abort(r, "the caster disconnected."); }
    @EventHandler public void onDeath(PlayerDeathEvent e) { Ritual r = byCaster.get(e.getPlayer().getUniqueId()); if (r != null) abort(r, "the caster died."); }

    /** Dry run: reports what would block a ritual for the admin, consuming nothing. */
    public String dryRun(Player admin, boolean mass, String targetName) {
        if (mass) { String e = validateMass(admin); return e == null ? "Mass revival would START now." : "Mass revival blocked: " + e; }
        OfflinePlayer t = targetName == null ? null : Bukkit.getOfflinePlayerIfCached(targetName);
        if (t == null) return "Unknown target.";
        String e = validateStandard(admin, t, plugin.altars().nearest(admin.getLocation(), cfgI("max-distance", 5)));
        return e == null ? "Standard revival would START now." : "Standard revival blocked: " + e;
    }
}
