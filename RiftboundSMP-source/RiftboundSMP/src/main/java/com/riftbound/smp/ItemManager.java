package com.riftbound.smp;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Snowball;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

/** Relics, progression items, runes, Cores and lore books. All are PDC-tagged; none can be placed or crafted with. */
public final class ItemManager implements Listener {
    public enum Cat { RELIC, PROGRESSION, RUNE, CORE }
    public record Def(String id, Cat cat, Material mat, String name, NamedTextColor color, String lore) {}

    private final RiftboundPlugin plugin;
    private final Map<String, Def> defs = new LinkedHashMap<>();
    public final NamespacedKey KEY_ITEM, KEY_UID, KEY_BOOK, KEY_SHARD;

    public ItemManager(RiftboundPlugin plugin) {
        this.plugin = plugin;
        KEY_ITEM = new NamespacedKey(plugin, "rb_item");
        KEY_UID = new NamespacedKey(plugin, "rb_uid");
        KEY_BOOK = new NamespacedKey(plugin, "rb_book");
        KEY_SHARD = new NamespacedKey(plugin, "rb_shard");
        NamedTextColor R = NamedTextColor.AQUA, P = NamedTextColor.LIGHT_PURPLE, G = NamedTextColor.GOLD, W = NamedTextColor.WHITE, C = NamedTextColor.RED;
        // Relics (right-click to use)
        add("aurelians_signet", Cat.RELIC, Material.GOLD_INGOT, "Aurelian's Signet", G, "Temporarily grants Glowing and particles.");
        add("shattered_hourglass", Cat.RELIC, Material.CLOCK, "Shattered Hourglass", R, "Freezes or heavily slows nearby living entities.");
        add("veil_lantern", Cat.RELIC, Material.SOUL_LANTERN, "Veil Lantern", R, "Makes nearby living entities glow.");
        add("memory_dust", Cat.RELIC, Material.GLOWSTONE_DUST, "Memory Dust", G, "Restores health and hunger.");
        add("rift_shard", Cat.RELIC, Material.AMETHYST_SHARD, "Rift Shard", P, "Launches a projectile in your look direction.");
        add("voidglass", Cat.RELIC, Material.TINTED_GLASS, "Voidglass", P, "Grants Resistance II for a configurable duration.");
        add("ashen_fragment", Cat.RELIC, Material.CHARCOAL, "Ashen Fragment", C, "Damages and ignites nearby living entities.");
        add("binding_chain_link", Cat.RELIC, Material.IRON_CHAIN, "Binding Chain Link", W, "Applies Slowness to nearby living entities.");
        // Progression / lore items (no active effect)
        add("first_core", Cat.PROGRESSION, Material.NETHER_STAR, "First Core", P, "Artifact of the earliest revival experiment.\nDistinct from the three main Cores.");
        add("aurelian_broken_seal", Cat.PROGRESSION, Material.NETHERITE_SCRAP, "Aurelian's Broken Seal", G, "Damaged remnant of the original sealing system.");
        add("heart_of_the_rift", Cat.PROGRESSION, Material.HEART_OF_THE_SEA, "Heart of the Rift", P, "Rare artifact connected to the secret ritual.");
        add("echo_of_life", Cat.PROGRESSION, Material.ECHO_SHARD, "Echo of Life", R, "Remnant of life energy.");
        add("riftbound_ash", Cat.PROGRESSION, Material.GRAY_DYE, "Riftbound Ash", W, "Material from ancient Rift experiments.");
        add("last_ember", Cat.PROGRESSION, Material.BLAZE_POWDER, "The Last Ember", C, "Remnant associated with the second seal.");
        add("first_key", Cat.PROGRESSION, Material.TRIPWIRE_HOOK, "First Key", G, "Opens or reveals an ancient sealed chamber.");
        add("sealkeepers_token", Cat.PROGRESSION, Material.GOLD_NUGGET, "Sealkeeper's Token", G, "Connected to the original guardians.");
        add("forgotten_sigil", Cat.PROGRESSION, Material.FIREWORK_STAR, "Forgotten Sigil", P, "Unlocks a hidden clue or chamber.");
        add("aurelian_crown_fragment", Cat.PROGRESSION, Material.RAW_GOLD, "Aurelian's Crown Fragment", G, "Reveals Aurelian's role in the story.");
        add("bound_fragment", Cat.PROGRESSION, Material.IRON_NUGGET, "Bound Fragment", W, "Piece of the original containment system.");
        // Runes (exactly four)
        add("rune_void", Cat.RUNE, Material.PURPLE_DYE, "Rune of the Void", P, "Darkness and the first seal.");
        add("rune_embers", Cat.RUNE, Material.ORANGE_DYE, "Rune of Embers", C, "Fire, sacrifice, and ritual sequences.");
        add("rune_life", Cat.RUNE, Material.LIME_DYE, "Rune of Life", NamedTextColor.GREEN, "Revival and life energy.");
        add("rune_binding", Cat.RUNE, Material.LIGHT_GRAY_DYE, "Rune of Binding", W, "Containment and the original prison.");
        // The three Cores (genuine = PDC id + issued uid)
        add("core_void", Cat.CORE, Material.ENDER_EYE, "Core of the Void", P, "Anchors the first seal.");
        add("core_embers", Cat.CORE, Material.FIRE_CHARGE, "Core of Embers", C, "Anchors the second seal.");
        add("core_forgotten", Cat.CORE, Material.PRISMARINE_SHARD, "Core of the Forgotten", R, "Anchors the third seal.");
    }

    private void add(String id, Cat c, Material m, String name, NamedTextColor col, String lore) { defs.put(id, new Def(id, c, m, name, col, lore)); }

    public Collection<Def> defs() { return defs.values(); }
    public Def def(String id) { return defs.get(id); }
    public boolean isItemId(String id) { return defs.containsKey(id); }
    public Set<String> relicIds() { Set<String> s = new LinkedHashSet<>(); for (Def d : defs.values()) if (d.cat() == Cat.RELIC) s.add(d.id()); return s; }

    private Component plain(String s, NamedTextColor c) { return Component.text(s, c).decoration(TextDecoration.ITALIC, false); }

    public ItemStack create(String id) {
        Def d = defs.get(id);
        if (d == null) return null;
        ItemStack it = new ItemStack(d.mat());
        ItemMeta m = it.getItemMeta();
        m.displayName(plain(d.name(), d.color()));
        List<Component> lore = new ArrayList<>();
        for (String l : d.lore().split("\n")) lore.add(plain(l, NamedTextColor.GRAY));
        m.lore(lore);
        String uid = UUID.randomUUID().toString();
        m.getPersistentDataContainer().set(KEY_ITEM, PersistentDataType.STRING, id);
        m.getPersistentDataContainer().set(KEY_UID, PersistentDataType.STRING, uid);
        it.setItemMeta(m);
        if (d.cat() == Cat.CORE) { // register as genuine
            List<String> issued = new ArrayList<>(plugin.store().cfg().getStringList("cores.issued"));
            issued.add(uid);
            plugin.store().cfg().set("cores.issued", issued);
            plugin.store().save();
        }
        return it;
    }

    public ItemStack createBook(String id) {
        LoreBooks.BookDef b = LoreBooks.get(id);
        if (b == null) return null;
        ItemStack it = new ItemStack(Material.WRITTEN_BOOK);
        BookMeta m = (BookMeta) it.getItemMeta();
        m.title(Component.text(b.title()));
        m.author(Component.text("Unknown"));
        List<Component> pages = new ArrayList<>();
        for (String p : b.pages()) pages.add(Component.text(p));
        m.pages(pages);
        m.getPersistentDataContainer().set(KEY_BOOK, PersistentDataType.STRING, id);
        it.setItemMeta(m);
        return it;
    }

    public ItemStack createAny(String id) { ItemStack s = create(id); return s != null ? s : createBook(id); }
    public boolean exists(String id) { return defs.containsKey(id) || LoreBooks.get(id) != null; }

    public String identify(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return null;
        return it.getItemMeta().getPersistentDataContainer().get(KEY_ITEM, PersistentDataType.STRING);
    }
    public String bookId(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return null;
        return it.getItemMeta().getPersistentDataContainer().get(KEY_BOOK, PersistentDataType.STRING);
    }

    public boolean isGenuine(ItemStack it) {
        String id = identify(it);
        if (id == null || defs.get(id).cat() != Cat.CORE) return false;
        String uid = it.getItemMeta().getPersistentDataContainer().get(KEY_UID, PersistentDataType.STRING);
        return uid != null && plugin.store().cfg().getStringList("cores.issued").contains(uid);
    }

    public int count(Player p, String id) {
        int n = 0;
        for (ItemStack s : p.getInventory().getContents()) {
            if (s != null && id.equals(identify(s)) && (defs.get(id).cat() != Cat.CORE || isGenuine(s))) n += s.getAmount();
        }
        return n;
    }
    public boolean has(Player p, String id) { return count(p, id) > 0; }

    /** Removes n matching items; caller must have validated count() first. */
    public boolean consume(Player p, String id, int n) {
        if (count(p, id) < n) return false;
        ItemStack[] c = p.getInventory().getContents();
        for (int i = 0; i < c.length && n > 0; i++) {
            ItemStack s = c[i];
            if (s == null || !id.equals(identify(s))) continue;
            if (defs.get(id).cat() == Cat.CORE && !isGenuine(s)) continue;
            int take = Math.min(n, s.getAmount());
            if (take >= s.getAmount()) p.getInventory().setItem(i, null); else s.setAmount(s.getAmount() - take);
            n -= take;
        }
        return n == 0;
    }

    public boolean hasBook(Player p, String id) {
        for (ItemStack s : p.getInventory().getContents()) if (s != null && id.equals(bookId(s))) return true;
        return false;
    }

    public void markBook(Player p, String id) {
        String path = "discoveries." + p.getUniqueId() + ".books." + id;
        if (!plugin.store().cfg().getBoolean(path, false)) { plugin.store().cfg().set(path, true); plugin.store().save(); }
    }

    public void give(Player p, ItemStack it) {
        Map<Integer, ItemStack> left = p.getInventory().addItem(it);
        for (ItemStack l : left.values()) p.getWorld().dropItemNaturally(p.getLocation(), l);
    }

    // ---- listeners ----

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Action a = e.getAction();
        if (a != Action.RIGHT_CLICK_AIR && a != Action.RIGHT_CLICK_BLOCK) return;
        Player p = e.getPlayer();
        ItemStack it = p.getInventory().getItemInMainHand();
        String bid = bookId(it);
        if (bid != null) { markBook(p, bid); return; } // reading a lore book records the discovery
        String id = identify(it);
        if (id == null) return;
        e.setUseItemInHand(Event.Result.DENY); // custom items never trigger vanilla item behavior
        Def d = defs.get(id);
        if (d.cat() != Cat.RELIC) return;
        CooldownManager cd = plugin.cooldowns();
        long rem = cd.remainingMs(p.getUniqueId(), "relic_" + id, "use");
        if (rem > 0) { p.sendActionBar(Component.text(d.name() + " ready in " + (rem / 1000 + 1) + "s", NamedTextColor.RED)); return; }
        cd.start(p.getUniqueId(), "relic_" + id, "use", plugin.getConfig().getInt("relics.cooldown-seconds", 45));
        useRelic(p, id);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) { if (identify(e.getItemInHand()) != null) e.setCancelled(true); }

    @EventHandler
    public void onCraft(PrepareItemCraftEvent e) {
        for (ItemStack s : e.getInventory().getMatrix()) if (s != null && (identify(s) != null || bookId(s) != null)) { e.getInventory().setResult(null); return; }
    }

    @EventHandler
    public void onShardHit(ProjectileHitEvent e) {
        Projectile pr = e.getEntity();
        if (!pr.getPersistentDataContainer().has(KEY_SHARD, PersistentDataType.BYTE)) return;
        if (e.getHitEntity() instanceof LivingEntity le && pr.getShooter() instanceof Player p && le != p)
            le.damage(plugin.getConfig().getDouble("relics.rift-shard-damage", 6.0), p);
        pr.remove();
    }

    private double rd(String k, double def) { return plugin.getConfig().getDouble("relics." + k, def); }

    private void useRelic(Player p, String id) {
        var loc = p.getLocation();
        switch (id) {
            case "aurelians_signet" -> {
                p.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, (int) rd("signet-ticks", 200), 0));
                p.getWorld().spawnParticle(Particle.END_ROD, loc.add(0, 1, 0), 60, 0.5, 0.8, 0.5, 0.05);
            }
            case "shattered_hourglass" -> {
                double r = rd("hourglass-radius", 8);
                for (LivingEntity le : p.getWorld().getNearbyLivingEntities(loc, r)) if (le != p) {
                    le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, (int) rd("hourglass-ticks", 80), 5));
                    le.setFreezeTicks(80);
                }
            }
            case "veil_lantern" -> {
                for (LivingEntity le : p.getWorld().getNearbyLivingEntities(loc, rd("lantern-radius", 20)))
                    if (le != p) le.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 200, 0));
            }
            case "memory_dust" -> {
                double max = p.getAttribute(Attribute.MAX_HEALTH).getValue();
                p.setHealth(Math.min(max, p.getHealth() + rd("dust-heal", 10)));
                p.setFoodLevel(Math.min(20, p.getFoodLevel() + (int) rd("dust-food", 10)));
                p.setSaturation(Math.min(20f, p.getSaturation() + 5f));
            }
            case "rift_shard" -> {
                Snowball sb = p.launchProjectile(Snowball.class, p.getEyeLocation().getDirection().multiply(2.2));
                sb.getPersistentDataContainer().set(KEY_SHARD, PersistentDataType.BYTE, (byte) 1);
            }
            case "voidglass" -> p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, (int) rd("voidglass-ticks", 200), 1));
            case "ashen_fragment" -> {
                for (LivingEntity le : p.getWorld().getNearbyLivingEntities(loc, rd("ash-radius", 6))) if (le != p) {
                    le.damage(rd("ash-damage", 4), p);
                    le.setFireTicks(80); // entity ignition only, no block fire
                }
            }
            case "binding_chain_link" -> {
                for (LivingEntity le : p.getWorld().getNearbyLivingEntities(loc, rd("chain-radius", 8)))
                    if (le != p) le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 100, 1));
            }
            default -> {}
        }
    }
}
