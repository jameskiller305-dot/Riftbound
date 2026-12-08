package com.riftbound.smp.weapons;

import com.riftbound.smp.RiftboundPlugin;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

public final class Solstice extends Weapon {
    public Solstice(RiftboundPlugin p, WeaponManager m) { super(p, m); }
    public String id() { return "solstice"; }
    public String displayName() { return "Solstice"; }
    public Material material() { return Material.NETHERITE_SPEAR; }
    public boolean ranged() { return true; }
    public String passiveText() { return "Solar Core - attacks build Solar Energy that empowers solar abilities"; }
    public String abilityText() { return "Sunpiercer - piercing solar beam"; }
    public String ultimateText() { return "Supernova - charged blazing projectile, area explosion"; }

    private int energy(Player p) { return mgr.stacks.get(key(p, "energy")); }
    @Override public String inspect(Player p) { return "solar energy=" + energy(p) + "/10"; }

    @Override
    public void onHit(Player p, LivingEntity t, HitContext ctx) {
        mgr.stacks.set(key(p, "energy"), Math.min(10, energy(p) + 1));
    }

    @Override
    public void ability(Player p) {
        int e = energy(p);
        double dmg = d("ability-damage", 6.0) + e * d("energy-damage-bonus", 0.6);
        if (!mgr.testing(p)) mgr.stacks.set(key(p, "energy"), 0); // energy is spent to empower the beam
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        double range = d("ability-range", 20.0);
        for (double t = 1; t <= range; t += 0.4)
            p.getWorld().spawnParticle(Particle.END_ROD, eye.clone().add(dir.clone().multiply(t)), 1, 0, 0, 0, 0);
        for (LivingEntity le : mgr.along(p, range, 1.0)) mgr.damage(p, le, dmg);
    }

    @Override
    public void ultimate(Player p) {
        double radius = d("ultimate-radius", 5.0), dmg = d("ultimate-damage", 14.0);
        new BukkitRunnable() {
            int charge = 0; Location pos; Vector dir;
            public void run() {
                if (!p.isOnline() || p.isDead()) { cancel(); return; }
                if (pos == null) {
                    charge++;
                    p.getWorld().spawnParticle(Particle.FLAME, p.getEyeLocation().add(p.getEyeLocation().getDirection()), 8, 0.2, 0.2, 0.2, 0.02);
                    if (charge >= 20) { pos = p.getEyeLocation(); dir = pos.getDirection().normalize(); }
                    return;
                }
                for (int s = 0; s < 2; s++) {
                    pos.add(dir.clone().multiply(0.8));
                    pos.getWorld().spawnParticle(Particle.FLAME, pos, 6, 0.15, 0.15, 0.15, 0.01);
                    boolean hitEntity = !mgr.near(p, pos, 1.3).isEmpty();
                    boolean hitBlock = pos.getBlock().getType().isSolid();
                    if (hitEntity || hitBlock || pos.distance(p.getEyeLocation()) > 45) {
                        pos.getWorld().spawnParticle(Particle.EXPLOSION, pos, 4, 1, 1, 1, 0);
                        // Entity damage + fire on entities only; no block damage or block fire.
                        for (LivingEntity le : mgr.near(p, pos, radius)) { mgr.damage(p, le, dmg); le.setFireTicks(60); }
                        cancel();
                        return;
                    }
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }
}
