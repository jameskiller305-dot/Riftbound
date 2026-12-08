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

import java.util.*;

public final class Stormbreaker extends Weapon {

    public Stormbreaker(RiftboundPlugin p, WeaponManager m) { super(p, m); }
    public String id() { return "stormbreaker"; }
    public String displayName() { return "Stormbreaker"; }
    public Material material() { return Material.NETHERITE_AXE; }
    public String passiveText() { return "Static Charge - at 5 stacks the next hit calls lightning"; }
    public String abilityText() { return "Thunder Dash - dash forward; hitting an enemy calls lightning"; }
    public String ultimateText() { return "Wrath of the Storm - lightning around you, brief stun"; }

    private void strike(Player p, LivingEntity t) {
        // Visual-only lightning + direct damage: no fire, no block damage.
        t.getWorld().strikeLightningEffect(t.getLocation());
        mgr.damage(p, t, d("lightning-damage", 7.0));
    }

    @Override
    public void onHit(Player p, LivingEntity t, HitContext e) {
        int c = mgr.stacks.get(key(p, "charge"));
        if (c >= 5) { mgr.stacks.set(key(p, "charge"), 0); strike(p, t); }
        else mgr.stacks.set(key(p, "charge"), c + 1);
    }

    @Override public String inspect(Player p) { return "static charge=" + mgr.stacks.get(key(p, "charge")) + "/5"; }

    @Override
    public void ability(Player p) {
        p.setVelocity(p.getEyeLocation().getDirection().normalize().multiply(d("dash-strength", 1.9)));
        Set<LivingEntity> done = new HashSet<>();
        new BukkitRunnable() {
            int t = 0;
            public void run() {
                t++;
                p.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, p.getLocation().add(0, 1, 0), 10, 0.3, 0.5, 0.3, 0.05);
                for (LivingEntity le : mgr.near(p, p.getLocation().add(0, 1, 0), 1.8)) {
                    if (done.add(le)) strike(p, le);
                }
                if (t >= 8) cancel();
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    @Override
    public void ultimate(Player p) {
        double r = d("ultimate-radius", 8.0);
        int strikes = i("ultimate-strikes", 6);
        Random rnd = new Random();
        for (int s = 0; s < strikes; s++) {
            double a = rnd.nextDouble() * Math.PI * 2, dist = 2 + rnd.nextDouble() * (r - 2);
            Location l = p.getLocation().add(Math.cos(a) * dist, 0, Math.sin(a) * dist);
            p.getWorld().strikeLightningEffect(l);
        }
        for (LivingEntity le : mgr.near(p, p.getLocation(), r)) {
            mgr.damage(p, le, d("lightning-damage", 7.0) * 1.5);
            // Brief stun: heavy slowness + blocked jumping for 1.5s.
            le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 30, 6));
            le.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 30, 128));
        }
    }
}
