package com.riftbound.smp;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Barrel;
import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;

import java.util.*;

/** Exactly three altars. State (location, initialized) persists in data.yml. Placement refuses to overwrite non-natural blocks. */
public final class AltarManager {
    public record AltarDef(String id, String name, String coreId, Material floor, Material centre, String clue, List<String> inscription, List<String> seeds) {}

    private final RiftboundPlugin plugin;
    private final Map<String, AltarDef> defs = new LinkedHashMap<>();

    // [OWNER APPROVAL] Which items are seeded into each altar's barrel when placed.
    public AltarManager(RiftboundPlugin plugin) {
        this.plugin = plugin;
        defs.put("void", new AltarDef("void", "Altar of the Void", "core_void", Material.DEEPSLATE_TILES, Material.CRYING_OBSIDIAN,
            "The first seal lies where stone weeps beneath the earth.",
            List.of("Ancient glyphs line the walls, worn smooth.", "'Read what the last scribe wrote, and the seal will answer.'"),
            List.of("last_journal", "three_seals", "core_void_book", "first_key", "aurelian_broken_seal", "bound_fragment", "rune_void", "rune_binding")));
        defs.put("embers", new AltarDef("embers", "Altar of Embers", "core_embers", Material.BLACKSTONE, Material.MAGMA_BLOCK,
            "The second remembers the fire.",
            List.of("Ash coats everything. Three scorch marks form a sequence on the floor.", "'Feed the fire in the order it was fed before.'"),
            List.of("ashen_records", "kings_confession", "core_embers_book", "riftbound_ash", "echo_of_life", "last_ember", "aurelian_crown_fragment", "rune_embers")));
        defs.put("forgotten", new AltarDef("forgotten", "Altar of the Forgotten", "core_forgotten", Material.POLISHED_BLACKSTONE_BRICKS, Material.SCULK,
            "The third waits where even names disappear.",
            List.of("Twelve blank plaques. Eleven weapons remember. One name is missing.", "'Names, then keepers, then the keepers' proof.'"),
            List.of("twelve_names", "records_fallen", "last_truth", "core_forgotten_book", "forgotten_sigil", "sealkeepers_token", "rune_life")));
    }

    private static final Set<Material> NATURAL = EnumSet.of(
        Material.AIR, Material.CAVE_AIR, Material.VOID_AIR, Material.STONE, Material.DEEPSLATE, Material.DIRT, Material.GRASS_BLOCK,
        Material.COARSE_DIRT, Material.ROOTED_DIRT, Material.GRAVEL, Material.SAND, Material.SANDSTONE, Material.ANDESITE, Material.DIORITE,
        Material.GRANITE, Material.TUFF, Material.CALCITE, Material.DRIPSTONE_BLOCK, Material.POINTED_DRIPSTONE, Material.WATER, Material.SHORT_GRASS, Material.TALL_GRASS,
        Material.COAL_ORE, Material.IRON_ORE, Material.COPPER_ORE, Material.GOLD_ORE, Material.REDSTONE_ORE, Material.LAPIS_ORE,
        Material.DIAMOND_ORE, Material.EMERALD_ORE, Material.DEEPSLATE_COAL_ORE, Material.DEEPSLATE_IRON_ORE, Material.DEEPSLATE_COPPER_ORE,
        Material.DEEPSLATE_GOLD_ORE, Material.DEEPSLATE_REDSTONE_ORE, Material.DEEPSLATE_LAPIS_ORE, Material.DEEPSLATE_DIAMOND_ORE,
        Material.DEEPSLATE_EMERALD_ORE, Material.SNOW, Material.SNOW_BLOCK, Material.CLAY, Material.MOSS_BLOCK, Material.MOSS_CARPET, Material.GLOW_LICHEN,
        Material.AMETHYST_BLOCK, Material.SMOOTH_BASALT, Material.NETHERRACK, Material.BASALT, Material.BLACKSTONE);

    public Collection<AltarDef> all() { return defs.values(); }
    public AltarDef get(String id) { return id == null ? null : defs.get(id.toLowerCase(Locale.ROOT)); }
    public Set<String> ids() { return defs.keySet(); }

    private String p(String id) { return "altars." + id; }

    public boolean initialized(String id) { return plugin.store().cfg().getBoolean(p(id) + ".initialized", false); }

    public Location location(String id) {
        var c = plugin.store().cfg();
        if (!initialized(id)) return null;
        World w = Bukkit.getWorld(c.getString(p(id) + ".world", ""));
        if (w == null) return null;
        return new Location(w, c.getInt(p(id) + ".x"), c.getInt(p(id) + ".y"), c.getInt(p(id) + ".z"));
    }

    public void setLocation(String id, Location l) {
        var c = plugin.store().cfg();
        c.set(p(id) + ".world", l.getWorld().getName());
        c.set(p(id) + ".x", l.getBlockX()); c.set(p(id) + ".y", l.getBlockY()); c.set(p(id) + ".z", l.getBlockZ());
        c.set(p(id) + ".initialized", true);
        plugin.store().save();
    }

    public String altarAt(Block b) {
        for (String id : defs.keySet()) {
            Location l = location(id);
            if (l != null && l.getWorld().equals(b.getWorld()) && l.getBlockX() == b.getX() && l.getBlockY() == b.getY() && l.getBlockZ() == b.getZ()) return id;
        }
        return null;
    }

    public String nearest(Location from, double max) {
        String best = null; double bd = max * max;
        for (String id : defs.keySet()) {
            Location l = location(id);
            if (l == null || !l.getWorld().equals(from.getWorld())) continue;
            double d = l.distanceSquared(from);
            if (d <= bd) { bd = d; best = id; }
        }
        return best;
    }

    /** Returns an error message, or null on success. */
    public String place(String id, Location base) {
        AltarDef d = get(id);
        if (d == null) return "Unknown altar. Valid: " + defs.keySet();
        if (initialized(id)) return d.name() + " already exists. Use 'altar inspect', or 'altar init' to re-register a new location.";
        World w = base.getWorld();
        int cx = base.getBlockX(), cy = base.getBlockY(), cz = base.getBlockZ();
        for (int x = cx - 2; x <= cx + 2; x++) for (int z = cz - 2; z <= cz + 2; z++) for (int y = cy - 1; y <= cy + 3; y++) {
            Material m = w.getBlockAt(x, y, z).getType();
            if (!NATURAL.contains(m))
                return "Refusing to place: " + m + " at " + x + "," + y + "," + z + " is not a natural block (possible player build).";
        }
        for (int x = cx - 2; x <= cx + 2; x++) for (int z = cz - 2; z <= cz + 2; z++) {
            w.getBlockAt(x, cy - 1, z).setType(d.floor());
            for (int y = cy; y <= cy + 3; y++) w.getBlockAt(x, y, z).setType(Material.AIR);
        }
        for (int dx : new int[]{-2, 2}) for (int dz : new int[]{-2, 2}) for (int y = cy; y <= cy + 2; y++) w.getBlockAt(cx + dx, y, cz + dz).setType(d.floor());
        w.getBlockAt(cx, cy, cz).setType(d.centre());
        Block bb = w.getBlockAt(cx + 2, cy, cz);
        bb.setType(Material.BARREL);
        if (bb.getState() instanceof Barrel barrel) {
            for (String s : d.seeds()) { ItemStack it = plugin.items().createAny(s); if (it != null) barrel.getInventory().addItem(it); }
        }
        setLocation(id, new Location(w, cx, cy, cz));
        return null;
    }
}
