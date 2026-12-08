package com.riftbound.smp.weapons;

import com.riftbound.smp.RiftboundPlugin;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

public final class Frostbite extends Weapon {
    private final Map<UUID, Integer> chill = new HashMap<>(); // per target, transient

    public Frostbite(RiftboundPlugin p, WeaponManager m) { super(p, m); }
    public String id() { return "frostbite"; }
    public String displayName() { return "Frostbite"; }
    public Material material() { return Material.NETHERITE_SWORD; }
    public String passiveText() { return "Chilling Strikes - hits slow; 4 hits briefly freeze"; }
    public String abilityText() { return "Glacial Prison - traps the targeted enemy in ice (2s)"; }
    public String ultimateText() { return "Absolute Zero - freezing shockwave, heavy Slowness"; }

    private void freeze(LivingEntity t, int ticks) {
        t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks, 6));
        t.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, ticks, 128));
        t.setFreezeTicks(Math.max(t.getFreezeTicks(), ticks + 100));
        t.getWorld().spawnParticle(Particle.SNOWFLAKE, t.getLocation().add(0, 1, 0), 30, 0.4, 0.8, 0.4, 0.02);
    }

    @Override
    public void onHit(Player p, LivingEntity t, HitContext e) {
        int c = chill.merge(t.getUniqueId(), 1, Integer::sum);
        if (c >= 4) { chill.remove(t.getUniqueId()); freeze(t, 30); }
        else t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 0));
    }

    @Override
    public void ability(Player p) {
        var r = p.getWorld().rayTraceEntities(p.getEyeLocation(), p.getEyeLocation().getDirection(), 16, 1.0,
                en -> en instanceof LivingEntity && en != p);
        if (r == null || !(r.getHitEntity() instanceof LivingEntity t)) { p.sendActionBar(net.kyori.adventure.text.Component.text("No target")); return; }
        // Effect-based prison (no ice blocks placed) so player builds are never altered.
        freeze(t, 40);
    }

    @Override
    public void ultimate(Player p) {
        double r = d("ultimate-radius", 8.0);
        p.getWorld().spawnParticle(Particle.SNOWFLAKE, p.getLocation().add(0, 1, 0), 200, r / 2, 1, r / 2, 0.05);
        for (LivingEntity le : mgr.near(p, p.getLocation(), r)) {
            mgr.damage(p, le, d("ultimate-damage", 8.0));
            le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 100, 3));
        }
    }
}
