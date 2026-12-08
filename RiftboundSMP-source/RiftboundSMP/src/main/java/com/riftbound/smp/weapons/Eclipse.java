package com.riftbound.smp.weapons;

import com.riftbound.smp.RiftboundPlugin;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;

public final class Eclipse extends Weapon {
    private final Set<ArmorStand> clones = new HashSet<>();

    public Eclipse(RiftboundPlugin p, WeaponManager m) { super(p, m); }
    public String id() { return "eclipse"; }
    public String displayName() { return "Eclipse"; }
    public Material material() { return Material.NETHERITE_SWORD; }
    public String passiveText() { return "Lightless - bonus damage attacking from behind"; }
    public String abilityText() { return "Shadow Clone - decoy and brief invisibility"; }
    public String ultimateText() { return "Total Eclipse - darkness, Speed II for you, Darkness + Slowness on enemies (7s)"; }

    @Override
    public void onHit(Player p, LivingEntity t, HitContext ctx) {
        Vector toTarget = t.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
        Vector facing = t.getLocation().getDirection().setY(0);
        if (toTarget.lengthSquared() < 1e-4 || facing.lengthSquared() < 1e-4) return;
        if (toTarget.normalize().dot(facing.normalize()) > 0.5) { // attacker is behind the target
            ctx.setDamage(ctx.getDamage() * d("backstab-multiplier", 1.5));
            t.getWorld().spawnParticle(Particle.SQUID_INK, t.getLocation().add(0, 1, 0), 10, 0.2, 0.4, 0.2, 0.02);
        }
    }

    @Override
    public void ability(Player p) {
        ArmorStand as = p.getWorld().spawn(p.getLocation(), ArmorStand.class, a -> {
            a.setArms(true); a.setBasePlate(false);
            a.customName(Component.text(p.getName())); a.setCustomNameVisible(true);
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta sm = (SkullMeta) head.getItemMeta();
            sm.setOwningPlayer(p);
            head.setItemMeta(sm);
            a.getEquipment().setHelmet(head);
            a.getEquipment().setItemInMainHand(p.getInventory().getItemInMainHand().clone());
        });
        clones.add(as);
        p.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 100, 0));
        Bukkit.getScheduler().runTaskLater(plugin, () -> { as.remove(); clones.remove(as); }, 100L);
    }

    @Override
    public void ultimate(Player p) {
        double r = d("ultimate-radius", 10.0);
        p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 140, 1)); // Speed II, 7s
        p.getWorld().spawnParticle(Particle.SQUID_INK, p.getLocation().add(0, 1, 0), 120, r / 2, 1, r / 2, 0.02);
        for (LivingEntity le : mgr.near(p, p.getLocation(), r)) {
            le.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 140, 0));
            le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 140, 0));
        }
    }

    @Override public void cleanup() { for (ArmorStand a : clones) a.remove(); clones.clear(); }
}
