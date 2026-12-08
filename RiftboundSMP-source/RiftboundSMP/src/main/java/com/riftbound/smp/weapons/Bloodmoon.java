package com.riftbound.smp.weapons;

import com.riftbound.smp.RiftboundPlugin;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

public final class Bloodmoon extends Weapon {
    private final Map<UUID, Long> empoweredUntil = new HashMap<>();

    public Bloodmoon(RiftboundPlugin p, WeaponManager m) { super(p, m); }
    public String id() { return "bloodmoon"; }
    public String displayName() { return "Bloodmoon"; }
    public Material material() { return Material.NETHERITE_SWORD; }
    public String passiveText() { return "Bloodlust - kills grant Regeneration I and Speed I (5s)"; }
    public String abilityText() { return "Crimson Slash - red slash, briefly applies Wither"; }
    public String ultimateText() { return "Blood Moon - bonus damage and partial lifesteal (8s)"; }

    @Override
    public void onKill(Player p, LivingEntity victim) {
        p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 100, 0));
        p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 100, 0));
    }

    @Override
    public void onHit(Player p, LivingEntity t, HitContext e) {
        if (empoweredUntil.getOrDefault(p.getUniqueId(), 0L) < System.currentTimeMillis()) return;
        e.setDamage(e.getDamage() * d("ultimate-bonus-multiplier", 1.3));
        double heal = e.getFinalDamage() * d("ultimate-lifesteal", 0.3);
        p.setHealth(Math.min(p.getAttribute(Attribute.MAX_HEALTH).getValue(), p.getHealth() + heal));
    }

    @Override
    public void ability(Player p) {
        for (LivingEntity le : mgr.along(p, 12, 1.2)) {
            mgr.damage(p, le, d("ability-damage", 5.0));
            le.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 60, 0));
            le.getWorld().spawnParticle(Particle.CRIMSON_SPORE, le.getLocation().add(0, 1, 0), 20, 0.3, 0.5, 0.3, 0);
        }
    }

    @Override
    public void ultimate(Player p) {
        empoweredUntil.put(p.getUniqueId(), System.currentTimeMillis() + i("ultimate-duration-seconds", 8) * 1000L);
        p.getWorld().spawnParticle(Particle.CRIMSON_SPORE, p.getLocation().add(0, 1, 0), 60, 0.6, 1, 0.6, 0);
    }
}
