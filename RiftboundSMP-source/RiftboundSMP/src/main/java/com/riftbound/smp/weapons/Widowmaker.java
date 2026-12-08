package com.riftbound.smp.weapons;

import com.riftbound.smp.RiftboundPlugin;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.*;

public final class Widowmaker extends Weapon {
    private record Sentence(UUID target, long until) {}
    private final Map<UUID, Sentence> sentences = new HashMap<>();

    public Widowmaker(RiftboundPlugin p, WeaponManager m) { super(p, m); }
    public String id() { return "widowmaker"; }
    public String displayName() { return "Widowmaker"; }
    public Material material() { return Material.CROSSBOW; }
    public boolean ranged() { return true; }
    public String passiveText() { return "Marked Prey - projectile hits mark the target for 5s"; }
    public String abilityText() { return "Shadow Bolt - dark projectile roots the first enemy hit"; }
    public String ultimateText() { return "Death Sentence - marks a visible enemy 6s; projectiles home in and hit harder"; }

    private LivingEntity pick(Player p, double range) {
        RayTraceResult r = p.getWorld().rayTraceEntities(p.getEyeLocation(), p.getEyeLocation().getDirection(), range, 0.8,
                en -> en instanceof LivingEntity && en != p);
        return r != null && r.getHitEntity() instanceof LivingEntity le ? le : null;
    }

    private void root(LivingEntity t, int ticks) {
        t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks, 6));
        t.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, ticks, 128));
    }

    @Override
    public void onProjectileHit(Player p, LivingEntity t, Projectile proj, HitContext ctx) {
        t.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 100, 0)); // Marked Prey, 5s
        Sentence s = sentences.get(p.getUniqueId());
        if (s != null && s.until() > System.currentTimeMillis() && s.target().equals(t.getUniqueId()))
            ctx.setDamage(ctx.getDamage() * d("sentence-damage-multiplier", 1.5));
    }

    @Override
    public void ability(Player p) {
        double range = d("bolt-range", 40.0);
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        for (double t = 1; t <= range; t += 0.6)
            p.getWorld().spawnParticle(Particle.SQUID_INK, eye.clone().add(dir.clone().multiply(t)), 1, 0, 0, 0, 0);
        List<LivingEntity> hit = mgr.along(p, range, 0.8);
        if (hit.isEmpty()) return;
        hit.sort(Comparator.comparingDouble(e -> e.getLocation().distanceSquared(p.getLocation())));
        LivingEntity first = hit.get(0); // first enemy only
        mgr.damage(p, first, d("bolt-damage", 4.0));
        root(first, i("root-ticks", 40));
    }

    @Override
    public void ultimate(Player p) {
        LivingEntity t = pick(p, d("sentence-range", 50.0));
        if (t == null) { p.sendActionBar(Component.text("No visible target")); return; }
        sentences.put(p.getUniqueId(), new Sentence(t.getUniqueId(), System.currentTimeMillis() + 6000L));
        t.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 120, 0));
    }

    @Override
    public void onLaunch(Player p, Projectile proj) {
        Sentence s = sentences.get(p.getUniqueId());
        if (s == null || s.until() < System.currentTimeMillis()) return;
        if (!(org.bukkit.Bukkit.getEntity(s.target()) instanceof LivingEntity target) || target.isDead()) return;
        new BukkitRunnable() {
            int t = 0;
            public void run() {
                t++;
                if (!proj.isValid() || proj.isOnGround() || t > 40 || !target.isValid()) { cancel(); return; }
                Vector v = proj.getVelocity();
                double speed = v.length();
                Vector want = target.getEyeLocation().toVector().subtract(proj.getLocation().toVector()).normalize();
                proj.setVelocity(v.clone().normalize().multiply(0.85).add(want.multiply(0.15)).normalize().multiply(speed)); // slight tracking
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }
}
