package com.riftbound.smp.weapons;

import com.riftbound.smp.CooldownManager;
import com.riftbound.smp.RiftboundPlugin;
import com.riftbound.smp.StackStore;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityResurrectEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

import java.util.*;

public final class WeaponManager implements Listener {
    private final RiftboundPlugin plugin;
    private final CooldownManager cooldowns;
    public final StackStore stacks;
    private final Map<String, Weapon> weapons = new LinkedHashMap<>();
    private final Set<UUID> internalDamage = new HashSet<>();
    private final Set<UUID> testing = new HashSet<>();
    public final NamespacedKey KEY_ID;
    public final NamespacedKey KEY_UID;

    public WeaponManager(RiftboundPlugin plugin, CooldownManager cooldowns, StackStore stacks) {
        this.plugin = plugin; this.cooldowns = cooldowns; this.stacks = stacks;
        KEY_ID = new NamespacedKey(plugin, "weapon_id");
        KEY_UID = new NamespacedKey(plugin, "item_uid");
    }

    public void register(Weapon w) { weapons.put(w.id(), w); }
    public Set<String> ids() { return weapons.keySet(); }
    public Collection<Weapon> all() { return weapons.values(); }
    public Weapon get(String id) { return weapons.get(id.toLowerCase(Locale.ROOT)); }
    public boolean testing(Player p) { return testing.contains(p.getUniqueId()); }
    public void cleanup() { for (Weapon w : weapons.values()) w.cleanup(); }

    public ItemStack create(Weapon w) {
        ItemStack it = new ItemStack(w.material());
        ItemMeta m = it.getItemMeta();
        m.displayName(Component.text(w.displayName(), NamedTextColor.GOLD).decoration(TextDecoration.ITALIC, false));
        String trig = w.ranged() ? "swap-hand (F)" : "right-click";
        m.lore(List.of(
            line("Passive: " + w.passiveText()),
            line("Ability (" + trig + "): " + w.abilityText()),
            line("Ultimate (sneak + " + trig + "): " + w.ultimateText())));
        m.setUnbreakable(true);
        m.getPersistentDataContainer().set(KEY_ID, PersistentDataType.STRING, w.id());
        m.getPersistentDataContainer().set(KEY_UID, PersistentDataType.STRING, UUID.randomUUID().toString());
        it.setItemMeta(m);
        return it;
    }

    private Component line(String s) { return Component.text(s, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false); }

    public Weapon fromItem(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return null;
        String id = it.getItemMeta().getPersistentDataContainer().get(KEY_ID, PersistentDataType.STRING);
        return id == null ? null : weapons.get(id);
    }

    /** Damage that will not re-trigger passives. */
    public void damage(Player src, LivingEntity target, double amount) {
        internalDamage.add(src.getUniqueId());
        try { target.damage(amount, src); } finally { internalDamage.remove(src.getUniqueId()); }
    }

    public List<LivingEntity> along(Player p, double range, double radius) {
        List<LivingEntity> out = new ArrayList<>();
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        for (double t = 1; t <= range; t += 0.5) {
            Location pt = eye.clone().add(dir.clone().multiply(t));
            for (LivingEntity le : pt.getWorld().getNearbyLivingEntities(pt, radius)) {
                if (le != p && !out.contains(le)) out.add(le);
            }
        }
        return out;
    }

    public List<LivingEntity> near(Player p, Location c, double radius) {
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity le : c.getWorld().getNearbyLivingEntities(c, radius)) if (le != p) out.add(le);
        return out;
    }

    /** Real cast: checks cooldown and starts it first so double events cannot grant a free cast. */
    public void cast(Player p, Weapon w, boolean ult) {
        String slot = ult ? "ultimate" : "ability";
        long rem = cooldowns.remainingMs(p.getUniqueId(), w.id(), slot);
        if (rem > 0) {
            p.sendActionBar(Component.text(w.displayName() + " " + slot + " ready in " + (rem / 1000 + 1) + "s", NamedTextColor.RED));
            return;
        }
        if (!w.canCast(p, ult)) return;
        cooldowns.start(p.getUniqueId(), w.id(), slot, ult ? w.ultimateCooldown() : w.abilityCooldown());
        if (ult) w.ultimate(p); else w.ability(p);
    }

    /** Admin test: bypasses cooldowns and never writes progression (weapons check testing(p)). */
    public String runTest(Player p, Weapon w, String what, int hits) {
        testing.add(p.getUniqueId());
        try {
            switch (what) {
                case "ability" -> w.ability(p);
                case "ultimate" -> w.ultimate(p);
                case "passive" -> {
                    LivingEntity t = null; double best = 1e9;
                    for (Entity en : p.getNearbyEntities(6, 6, 6))
                        if (en instanceof LivingEntity le && en != p && en.getLocation().distanceSquared(p.getLocation()) < best) { t = le; best = en.getLocation().distanceSquared(p.getLocation()); }
                    if (t == null) return "Stand within 6 blocks of a mob to test passives.";
                    HitContext ctx = null;
                    for (int n = 0; n < hits; n++) { ctx = new HitContext(8.0); w.onHit(p, t, ctx); }
                    return "Simulated " + hits + " hit(s); last hit damage 8.0 -> " + (ctx == null ? 8.0 : ctx.getDamage());
                }
                default -> { return "Use passive|ability|ultimate"; }
            }
            return "Test cast of " + w.id() + " " + what + " (no cooldown, no progression written).";
        } finally { testing.remove(p.getUniqueId()); }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Player p = e.getPlayer();
        Weapon w = fromItem(p.getInventory().getItemInMainHand());
        if (w == null || w.ranged()) return;
        e.setUseInteractedBlock(Event.Result.DENY);
        e.setUseItemInHand(Event.Result.DENY);
        cast(p, w, p.isSneaking());
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        Weapon w = fromItem(p.getInventory().getItemInMainHand());
        if (w == null || !w.ranged()) return;
        e.setCancelled(true);
        cast(p, w, p.isSneaking());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        Player p; Projectile proj = null;
        if (e.getDamager() instanceof Player pl) p = pl;
        else if (e.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Player pl2) { p = pl2; proj = pr; }
        else return;
        if (!(e.getEntity() instanceof LivingEntity t)) return;
        if (internalDamage.contains(p.getUniqueId())) return;
        Weapon w = fromItem(p.getInventory().getItemInMainHand());
        if (w == null) return;
        HitContext ctx = new HitContext(e.getDamage());
        if (proj == null) w.onHit(p, t, ctx); else w.onProjectileHit(p, t, proj, ctx);
        e.setDamage(ctx.getDamage());
    }

    @EventHandler
    public void onLaunch(ProjectileLaunchEvent e) {
        if (!(e.getEntity().getShooter() instanceof Player p)) return;
        Weapon w = fromItem(p.getInventory().getItemInMainHand());
        if (w != null) w.onLaunch(p, e.getEntity());
    }

    @EventHandler
    public void onDeath(EntityDeathEvent e) {
        Player k = e.getEntity().getKiller();
        if (k == null) return;
        Weapon w = fromItem(k.getInventory().getItemInMainHand());
        if (w != null) w.onKill(k, e.getEntity());
    }

    @EventHandler(ignoreCancelled = true)
    public void onTotem(EntityResurrectEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        Weapon w = fromItem(p.getInventory().getItemInMainHand());
        if (w == null) w = fromItem(p.getInventory().getItemInOffHand());
        if (w != null) w.onTotem(p);
    }
}
