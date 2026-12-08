package com.riftbound.smp.weapons;

import com.riftbound.smp.RiftboundPlugin;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;

/** Plague stacks are per target and transient (they are combat state on mobs/players, not wielder progression). */
public final class Plaguebringer extends Weapon {
    private final Map<UUID, Integer> plague = new HashMap<>();
    private final Map<UUID, Long> infectedUntil = new HashMap<>();

    public Plaguebringer(RiftboundPlugin p, WeaponManager m) { super(p, m); }
    public String id() { return "plaguebringer"; }
    public String displayName() { return "Plaguebringer"; }
    public Material material() { return Material.TRIDENT; }
    public boolean ranged() { return true; }
    public String passiveText() { return "Contagion - hits build Plague stacks; 5 stacks infects"; }
    public String abilityText() { return "Pestilence - poison cloud, Poison + Weakness"; }
    public String ultimateText() { return "Epidemic - activates plague on infected, spreads 1 stack"; }
    @Override public String inspect(Player p) { return "tracked targets=" + plague.size() + ", infected=" + infectedUntil.size(); }

    private boolean infected(LivingEntity t) {
        Long u = infectedUntil.get(t.getUniqueId());
        if (u == null) return false;
        if (u < System.currentTimeMillis() || t.isDead()) { infectedUntil.remove(t.getUniqueId()); return false; }
        return true;
    }

    private void infect(LivingEntity t) {
        plague.remove(t.getUniqueId());
        infectedUntil.put(t.getUniqueId(), System.currentTimeMillis() + i("infection-seconds", 60) * 1000L);
        t.getWorld().spawnParticle(Particle.SPORE_BLOSSOM_AIR, t.getLocation().add(0, 1, 0), 30, 0.4, 0.6, 0.4, 0);
    }

    /** Only called for direct hits; DoT uses mgr.damage which skips passives, so ticks never add stacks. */
    private void addStack(LivingEntity t) {
        if (infected(t)) return;
        int n = plague.merge(t.getUniqueId(), 1, Integer::sum);
        if (n >= 5) infect(t);
    }

    @Override public void onHit(Player p, LivingEntity t, HitContext ctx) { addStack(t); }
    @Override public void onProjectileHit(Player p, LivingEntity t, Projectile proj, HitContext ctx) { addStack(t); }

    @Override
    public void ability(Player p) {
        Location c = p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(5));
        double r = d("cloud-radius", 4.0), dmg = d("cloud-tick-damage", 1.0);
        new BukkitRunnable() {
            int t = 0;
            public void run() {
                t++;
                c.getWorld().spawnParticle(Particle.SPORE_BLOSSOM_AIR, c, 40, r / 2, 0.8, r / 2, 0);
                if (t % 10 == 0) for (LivingEntity le : mgr.near(p, c, r)) {
                    mgr.damage(p, le, dmg);
                    le.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 60, 0));
                    le.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 60, 0));
                }
                if (t >= 100) cancel();
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    @Override
    public void ultimate(Player p) {
        double range = d("ultimate-range", 20.0), spread = d("spread-radius", 5.0), dot = d("ultimate-tick-damage", 1.5);
        List<LivingEntity> infectedNow = new ArrayList<>();
        for (LivingEntity le : mgr.near(p, p.getLocation(), range)) if (infected(le)) infectedNow.add(le);
        Set<UUID> affected = new HashSet<>();
        for (LivingEntity src : infectedNow) affected.add(src.getUniqueId());
        // Spread only from the snapshot of already-infected targets; newly affected ones are never iterated.
        for (LivingEntity src : infectedNow) {
            for (LivingEntity n : mgr.near(p, src.getLocation(), spread)) {
                if (affected.contains(n.getUniqueId()) || infected(n)) continue;
                affected.add(n.getUniqueId());
                plague.merge(n.getUniqueId(), 0, Integer::sum);
                if (plague.get(n.getUniqueId()) == 0) plague.put(n.getUniqueId(), 1); // exactly 1 stack
            }
        }
        new BukkitRunnable() {
            int t = 0;
            public void run() {
                t++;
                for (LivingEntity le : infectedNow) if (le.isValid() && !le.isDead()) {
                    mgr.damage(p, le, dot);
                    le.getWorld().spawnParticle(Particle.SPORE_BLOSSOM_AIR, le.getLocation().add(0, 1, 0), 8, 0.3, 0.5, 0.3, 0);
                }
                if (t >= 5) cancel();
            }
        }.runTaskTimer(plugin, 0L, 20L);
    }
}
