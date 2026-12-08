package com.riftbound.smp.weapons;

import com.riftbound.smp.RiftboundPlugin;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

public final class Soulcleaver extends Weapon {
    public Soulcleaver(RiftboundPlugin p, WeaponManager m) { super(p, m); }
    public String id() { return "soulcleaver"; }
    public String displayName() { return "Soulcleaver"; }
    public Material material() { return Material.NETHERITE_AXE; }
    public String passiveText() { return "Soul Harvest - kills grant Souls (max 5), +1% damage each; Totem Passive: Soul Reprieve"; }
    public String abilityText() { return "Soul Rend - consumes 1 Soul, spectral slash that weakens"; }
    public String ultimateText() { return "Reaper's Judgment - consumes all Souls, scales with Souls"; }

    /** Souls persist through death and restarts (StackStore). Test mode reports 5 and never writes. */
    private int souls(Player p) { return mgr.testing(p) ? 5 : mgr.stacks.get(key(p, "souls")); }
    private void setSouls(Player p, int n) { if (mgr.testing(p)) return; mgr.stacks.set(key(p, "souls"), n); mgr.stacks.flush(); }
    @Override public String inspect(Player p) { return "souls=" + mgr.stacks.get(key(p, "souls")) + "/5"; }

    @Override
    public boolean canCast(Player p, boolean ultimate) {
        if (souls(p) >= 1) return true;
        p.sendActionBar(Component.text("Soulcleaver needs at least 1 Soul"));
        return false;
    }

    @Override public void onKill(Player p, LivingEntity v) { setSouls(p, Math.min(5, souls(p) + 1)); }

    @Override
    public void onHit(Player p, LivingEntity t, HitContext ctx) {
        ctx.setDamage(ctx.getDamage() * (1.0 + 0.01 * Math.min(5, souls(p)))); // max +5%
    }

    @Override
    public void ability(Player p) {
        setSouls(p, souls(p) - 1);
        for (LivingEntity le : mgr.along(p, 10, 1.2)) {
            mgr.damage(p, le, d("ability-damage", 6.0));
            le.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 100, 0));
            le.getWorld().spawnParticle(Particle.SOUL, le.getLocation().add(0, 1, 0), 15, 0.3, 0.5, 0.3, 0.02);
        }
    }

    @Override
    public void ultimate(Player p) {
        int n = souls(p);
        setSouls(p, 0);
        double radius = 4 + n, dmg = d("ultimate-base-damage", 6.0) + n * d("ultimate-damage-per-soul", 3.0);
        p.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, p.getLocation().add(0, 1, 0), 40 + n * 20, radius / 2, 1, radius / 2, 0.05);
        for (LivingEntity le : mgr.near(p, p.getLocation(), radius)) {
            mgr.damage(p, le, dmg);
            Vector out = le.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
            if (out.lengthSquared() > 0.01) le.setVelocity(out.normalize().multiply(0.3 * n).setY(0.3));
        }
    }

    /** Soul Reprieve: attacker gets Slowness II; wielder gets a short defensive/recovery buff (applied next tick, after the totem's own effects). */
    @Override
    public void onTotem(Player p) {
        if (p.getLastDamageCause() instanceof EntityDamageByEntityEvent ev) {
            Entity d = ev.getDamager();
            if (d instanceof Projectile pr && pr.getShooter() instanceof Entity sh) d = sh;
            if (d instanceof LivingEntity le && d != p) le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 100, 1));
        }
        Bukkit.getScheduler().runTask(plugin, () -> {
            p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 100, 0));
            p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 100, 1));
        });
    }
}
