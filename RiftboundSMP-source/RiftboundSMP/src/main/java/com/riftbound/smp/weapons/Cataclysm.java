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
import org.bukkit.util.Vector;

/** Never modifies blocks: all effects are entity damage, velocity and particles. */
public final class Cataclysm extends Weapon {
    public Cataclysm(RiftboundPlugin p, WeaponManager m) { super(p, m); }
    public String id() { return "cataclysm"; }
    public String displayName() { return "Cataclysm"; }
    public Material material() { return Material.MACE; }
    public String passiveText() { return "Impact Force - mace smashes build Impact stacks (bonus smash damage)"; }
    public String abilityText() { return "Seismic Slam - ground shockwave that launches enemies"; }
    public String ultimateText() { return "World Ender - launch skyward, slam down with a massive shockwave"; }
    @Override public String inspect(Player p) { return "impact=" + mgr.stacks.get(key(p, "impact")) + "/5"; }

    @Override
    public void onHit(Player p, LivingEntity t, HitContext ctx) {
        if (p.getFallDistance() < 1.5f) return; // only smash attacks count
        int n = mgr.stacks.get(key(p, "impact"));
        ctx.setDamage(ctx.getDamage() * (1.0 + n * d("impact-bonus-per-stack", 0.05)));
        mgr.stacks.set(key(p, "impact"), Math.min(5, n + 1));
    }

    private void shock(Player p, Location c, double radius, double dmg, double power) {
        c.getWorld().spawnParticle(Particle.EXPLOSION, c, 6, radius / 3, 0.3, radius / 3, 0);
        c.getWorld().spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, c, 60, radius / 2, 0.2, radius / 2, 0.05);
        for (LivingEntity le : mgr.near(p, c, radius)) {
            mgr.damage(p, le, dmg);
            Vector out = le.getLocation().toVector().subtract(c.toVector()).setY(0);
            Vector v = out.lengthSquared() > 0.01 ? out.normalize().multiply(power * 0.5) : new Vector();
            le.setVelocity(v.setY(power));
        }
    }

    @Override
    public void ability(Player p) { shock(p, p.getLocation(), d("slam-radius", 6.0), d("slam-damage", 6.0), 0.9); }

    @Override
    public void ultimate(Player p) {
        double radius = d("ultimate-radius", 10.0), dmg = d("ultimate-damage", 14.0);
        p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 120, 4)); // negates the fall damage of the slam
        p.setVelocity(new Vector(0, 1.7, 0));
        new BukkitRunnable() {
            int t = 0; boolean diving = false;
            public void run() {
                t++;
                if (!p.isOnline() || p.isDead()) { cancel(); return; }
                if (!diving && t >= 14) { diving = true; p.setVelocity(new Vector(0, -2.6, 0)); }
                if (diving) {
                    p.setFallDistance(0);
                    p.getWorld().spawnParticle(Particle.FLAME, p.getLocation(), 6, 0.2, 0.2, 0.2, 0.02);
                    if (p.isOnGround() || t >= 80) { shock(p, p.getLocation(), radius, dmg, 1.3); cancel(); }
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }
}
