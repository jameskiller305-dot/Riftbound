package com.riftbound.smp.weapons;

/** Mutable damage holder so passives can be tested without constructing Bukkit events. */
public final class HitContext {
    private double damage;
    public HitContext(double damage) { this.damage = damage; }
    public double getDamage() { return damage; }
    public void setDamage(double d) { this.damage = d; }
    public double getFinalDamage() { return damage; }
}
