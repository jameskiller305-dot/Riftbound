package com.riftbound.smp.weapons;

import com.riftbound.smp.RiftboundPlugin;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.attribute.Attribute;
import org.bukkit.util.Vector;

import java.util.*;

public final class Voidreaper extends Weapon {

    public Voidreaper(RiftboundPlugin p, WeaponManager m) { super(p, m); }
    public String id() { return "voidreaper"; }
    public String displayName() { return "Voidreaper"; }
    public Material material() { return Material.NETHERITE_SWORD; }
    public String passiveText() { return "Soul Drain - every 3rd hit steals 2 hearts, heals you 1 heart"; }
    public String abilityText() { return "Void Rift - dark slash, Slowness II (2s)"; }
    public String ultimateText() { return "Singularity - black hole pulls, then explodes"; }

    @Override
    public void onHit(Player p, LivingEntity t, HitContext e) {
        int n = mgr.stacks.add(key(p, "hits"), 1);
        if (n % 3 != 0) return;
        mgr.damage(p, t, 4.0); // 2 hearts
        double max = p.getAttribute(Attribute.MAX_HEALTH).getValue();
        p.setHealth(Math.min(max, p.getHealth() + 2.0)); // 1 heart
        t.getWorld().spawnParticle(Particle.SOUL, t.getLocation().add(0, 1, 0), 15, 0.3, 0.5, 0.3, 0.02);
    }

    @Override public String inspect(Player p) { return "soul-drain hits=" + mgr.stacks.get(key(p, "hits")); }

    @Override
    public void ability(Player p) {
        double range = d("ability-range", 14.0), dmg = d("ability-damage", 6.0);
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        for (double t = 1; t <= range; t += 0.5)
            p.getWorld().spawnParticle(Particle.SQUID_INK, eye.clone().add(dir.clone().multiply(t)), 2, 0.1, 0.1, 0.1, 0.0);
        for (LivingEntity le : mgr.along(p, range, 1.2)) {
            mgr.damage(p, le, dmg);
            le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 1)); // Slowness II, 2s
        }
    }

    @Override
    public void ultimate(Player p) {
        double radius = d("ultimate-radius", 7.0), dmg = d("ultimate-damage", 14.0);
        Location center = p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(6));
        new BukkitRunnable() {
            int ticks = 0;
            public void run() {
                ticks++;
                center.getWorld().spawnParticle(Particle.PORTAL, center, 40, 1, 1, 1, 0.5);
                for (LivingEntity le : mgr.near(p, center, radius)) {
                    Vector pull = center.toVector().subtract(le.getLocation().toVector());
                    if (pull.lengthSquared() > 0.04) le.setVelocity(pull.normalize().multiply(0.45));
                }
                if (ticks >= 50) {
                    center.getWorld().spawnParticle(Particle.EXPLOSION, center, 3, 0.5, 0.5, 0.5, 0);
                    // Entity damage only; no block damage, so player builds are untouched.
                    for (LivingEntity le : mgr.near(p, center, radius)) mgr.damage(p, le, dmg);
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 0L, 2L);
    }
}
