package com.riftbound.smp.weapons;

import com.riftbound.smp.RiftboundPlugin;
import org.bukkit.Material;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;

public abstract class Weapon {
    protected final RiftboundPlugin plugin;
    protected final WeaponManager mgr;

    protected Weapon(RiftboundPlugin plugin, WeaponManager mgr) { this.plugin = plugin; this.mgr = mgr; }

    public abstract String id();
    public abstract String displayName();
    public abstract Material material();
    public abstract String passiveText();
    public abstract String abilityText();
    public abstract String ultimateText();

    /** Ranged weapons (spear, trident, crossbow) use swap-hand (F) instead of right-click so normal use still works. */
    public boolean ranged() { return false; }
    public boolean canCast(Player p, boolean ultimate) { return true; }
    public String inspect(Player p) { return "no stacks"; }
    public void onHit(Player p, LivingEntity target, HitContext ctx) {}
    public void onProjectileHit(Player p, LivingEntity target, Projectile proj, HitContext ctx) {}
    public void onLaunch(Player p, Projectile proj) {}
    public void onKill(Player p, LivingEntity victim) {}
    public void onTotem(Player p) {}
    public void cleanup() {}
    public abstract void ability(Player p);
    public abstract void ultimate(Player p);

    protected String key(Player p, String s) { return id() + ":" + s + ":" + p.getUniqueId(); }
    protected double d(String key, double def) { return plugin.getConfig().getDouble("weapons." + id() + "." + key, def); }
    protected int i(String key, int def) { return plugin.getConfig().getInt("weapons." + id() + "." + key, def); }
    public long abilityCooldown() { return i("ability-cooldown", 12); }
    public long ultimateCooldown() { return i("ultimate-cooldown", 90); }
}
