package com.riftbound.smp.weapons;

import com.riftbound.smp.RiftboundPlugin;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.*;

public final class Riftwalker extends Weapon {
    public Riftwalker(RiftboundPlugin p, WeaponManager m) { super(p, m); }
    public String id() { return "riftwalker"; }
    public String displayName() { return "Riftwalker"; }
    public Material material() { return Material.NETHERITE_SWORD; }
    public String passiveText() { return "Phase Shift - every 6th hit grants a burst of Speed"; }
    public String abilityText() { return "Rift Step - short teleport, blinding afterimage"; }
    public String ultimateText() { return "Dimensional Collapse - marks and teleport-strikes nearby enemies"; }

    @Override public String inspect(Player p) { return "phase-shift hits=" + mgr.stacks.get(key(p, "hits")) + " (burst every 6th)"; }

    @Override
    public void onHit(Player p, LivingEntity t, HitContext ctx) {
        int n = mgr.stacks.add(key(p, "hits"), 1);
        if (n >= 6) { mgr.stacks.set(key(p, "hits"), 0); p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 60, 1)); }
    }

    @Override
    public void ability(Player p) {
        Location start = p.getLocation();
        Vector dir = p.getEyeLocation().getDirection().normalize();
        double max = d("step-distance", 8.0);
        RayTraceResult r = p.getWorld().rayTraceBlocks(p.getEyeLocation(), dir, max, FluidCollisionMode.NEVER, true);
        double dist = r == null ? max : Math.max(0, r.getHitPosition().distance(p.getEyeLocation().toVector()) - 1.0);
        Location dest = null;
        for (double s = dist; s > 0.4; s -= 0.5) {
            Location c = start.clone().add(dir.clone().multiply(s));
            if (c.getBlock().isPassable() && c.clone().add(0, 1, 0).getBlock().isPassable()) { dest = c; break; }
        }
        if (dest == null) { p.sendActionBar(net.kyori.adventure.text.Component.text("No room to step")); return; }
        p.getWorld().spawnParticle(Particle.WITCH, start.clone().add(0, 1, 0), 40, 0.3, 0.8, 0.3, 0.05); // afterimage
        for (LivingEntity le : mgr.near(p, start, 4)) le.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 40, 0));
        p.teleport(dest);
        p.setFallDistance(0);
    }

    @Override
    public void ultimate(Player p) {
        double radius = d("ultimate-radius", 12.0), dmg = d("ultimate-damage", 8.0);
        int max = i("ultimate-max-targets", 6);
        List<LivingEntity> targets = new ArrayList<>(mgr.near(p, p.getLocation(), radius));
        targets.sort(Comparator.comparingDouble(e -> e.getLocation().distanceSquared(p.getLocation())));
        if (targets.size() > max) targets = new ArrayList<>(targets.subList(0, max));
        for (LivingEntity t : targets) t.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 120, 0)); // mark
        final Location origin = p.getLocation();
        final List<LivingEntity> list = targets;
        new BukkitRunnable() {
            int idx = 0;
            public void run() {
                if (!p.isOnline() || p.isDead()) { cancel(); return; }
                if (idx >= list.size()) { p.teleport(origin); cancel(); return; }
                LivingEntity t = list.get(idx++);
                if (t.isDead() || !t.isValid() || !t.getWorld().equals(p.getWorld())) return;
                Location behind = t.getLocation().subtract(t.getLocation().getDirection().setY(0).normalize().multiply(1.2));
                if (!behind.getBlock().isPassable()) behind = t.getLocation();
                p.getWorld().spawnParticle(Particle.PORTAL, p.getLocation().add(0, 1, 0), 30, 0.3, 0.8, 0.3, 0.3);
                p.teleport(behind.setDirection(t.getLocation().toVector().subtract(behind.toVector())));
                mgr.damage(p, t, dmg);
            }
        }.runTaskTimer(plugin, 0L, 6L);
    }
}
