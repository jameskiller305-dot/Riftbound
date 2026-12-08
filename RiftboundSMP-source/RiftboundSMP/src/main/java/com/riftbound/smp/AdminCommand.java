package com.riftbound.smp;

import com.riftbound.smp.weapons.Weapon;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.*;
import java.util.stream.Collectors;

public final class AdminCommand implements CommandExecutor, TabCompleter {
    private static final String PERM = "riftbound.admin";
    private static final List<String> SUBS = List.of("give", "test", "cooldown", "stacks", "doomsday", "lives", "altar", "core", "ritual", "puzzle", "book", "hint", "reload");
    private final RiftboundPlugin plugin;
    public AdminCommand(RiftboundPlugin plugin) { this.plugin = plugin; }

    private void usage(CommandSender s) {
        s.sendMessage("/rb give <id|all> [player]   (weapons, relics, items, runes, cores, books)");
        s.sendMessage("/rb test <weapon> <passive|ability|ultimate> [hits]   (no cooldown, no progression written)");
        s.sendMessage("/rb cooldown <inspect|reset> <player> [weapon]");
        s.sendMessage("/rb stacks <inspect|reset> <player>");
        s.sendMessage("/rb doomsday <start|stop|status|test>");
        s.sendMessage("/rb lives <get|set|add> <player> [n]");
        s.sendMessage("/rb altar <place|init|inspect|list> [void|embers|forgotten]");
        s.sendMessage("/rb core status");
        s.sendMessage("/rb ritual <status|reset|reset-cooldowns|reset-mass|test> [mass|player]");
        s.sendMessage("/rb puzzle <inspect|reset|reset-global> <player|puzzle> [puzzle]");
        s.sendMessage("/rb book progress <player>");
        s.sendMessage("/rb hint <player> <void|embers|forgotten>");
        s.sendMessage("/rb reload");
    }

    private OfflinePlayer target(CommandSender s, String name) {
        OfflinePlayer t = Bukkit.getOfflinePlayerIfCached(name);
        if (t == null) s.sendMessage("Unknown player: " + name);
        return t;
    }

    private List<ItemStack> resolve(String id) {
        List<ItemStack> out = new ArrayList<>();
        if (id.equalsIgnoreCase("all")) {
            for (Weapon w : plugin.weapons().all()) out.add(plugin.weapons().create(w));
            for (var d : plugin.items().defs()) out.add(plugin.items().create(d.id()));
            for (String b : LoreBooks.ids()) out.add(plugin.items().createBook(b));
            return out;
        }
        Weapon w = plugin.weapons().get(id);
        if (w != null) { out.add(plugin.weapons().create(w)); return out; }
        ItemStack it = plugin.items().createAny(id.toLowerCase(Locale.ROOT));
        if (it != null) out.add(it);
        return out;
    }

    @Override
    public boolean onCommand(CommandSender s, Command c, String l, String[] a) {
        if (!s.hasPermission(PERM)) { s.sendMessage("You lack permission " + PERM); return true; }
        if (a.length == 0) { usage(s); return true; }
        String actor = s.getName();
        try {
            switch (a[0].toLowerCase(Locale.ROOT)) {
                case "give" -> {
                    if (a.length < 2) { usage(s); return true; }
                    Player t = a.length > 2 ? Bukkit.getPlayerExact(a[2]) : (s instanceof Player p ? p : null);
                    if (t == null) { s.sendMessage("Target player not found/online."); return true; }
                    List<ItemStack> items = resolve(a[1]);
                    if (items.isEmpty()) { s.sendMessage("Unknown id '" + a[1] + "'. Tab-complete lists valid ids."); return true; }
                    for (ItemStack it : items) plugin.items().give(t, it);
                    plugin.audit().log(actor, "give " + a[1] + " -> " + t.getName());
                    s.sendMessage("Given " + items.size() + " item(s).");
                }
                case "test" -> {
                    if (!(s instanceof Player p)) { s.sendMessage("Players only."); return true; }
                    if (a.length < 3) { usage(s); return true; }
                    Weapon w = plugin.weapons().get(a[1]);
                    if (w == null) { s.sendMessage("Unknown weapon."); return true; }
                    int hits = a.length > 3 ? Math.max(1, Math.min(12, Integer.parseInt(a[3]))) : 6;
                    s.sendMessage(plugin.weapons().runTest(p, w, a[2].toLowerCase(Locale.ROOT), hits));
                }
                case "cooldown" -> {
                    if (a.length < 3) { usage(s); return true; }
                    OfflinePlayer t = target(s, a[2]); if (t == null) return true;
                    if (a[1].equalsIgnoreCase("reset")) {
                        if (a.length > 3) plugin.cooldowns().reset(t.getUniqueId(), a[3].toLowerCase(Locale.ROOT)); else plugin.cooldowns().reset(t.getUniqueId());
                        plugin.audit().log(actor, "cooldown reset " + a[2] + (a.length > 3 ? " " + a[3] : ""));
                        s.sendMessage("Cooldowns reset.");
                    } else if (a[1].equalsIgnoreCase("inspect")) {
                        for (String id : plugin.weapons().ids()) for (String slot : List.of("ability", "ultimate")) {
                            long ms = plugin.cooldowns().remainingMs(t.getUniqueId(), id, slot);
                            if (ms > 0) s.sendMessage(id + " " + slot + ": " + ms / 1000 + "s");
                        }
                        s.sendMessage("(only active cooldowns shown)");
                    } else usage(s);
                }
                case "stacks" -> {
                    if (a.length < 3) { usage(s); return true; }
                    OfflinePlayer t = target(s, a[2]); if (t == null) return true;
                    String suffix = ":" + t.getUniqueId();
                    if (a[1].equalsIgnoreCase("reset")) {
                        plugin.stacks().removeWithSuffix(suffix); plugin.stacks().flush();
                        plugin.audit().log(actor, "stacks reset " + a[2]); s.sendMessage("Stacks/charges/souls cleared.");
                    } else {
                        for (Map.Entry<String, Integer> e : plugin.stacks().snapshot().entrySet())
                            if (e.getKey().endsWith(suffix)) s.sendMessage(e.getKey().replace(suffix, "") + " = " + e.getValue());
                    }
                }
                case "doomsday" -> {
                    if (a.length < 2) { usage(s); return true; }
                    switch (a[1].toLowerCase(Locale.ROOT)) {
                        case "start" -> { plugin.lives().setActive(true); plugin.audit().log(actor, "doomsday start"); s.sendMessage("Doomsday started: life tracking is live."); }
                        case "stop" -> { plugin.lives().setActive(false); plugin.audit().log(actor, "doomsday stop"); s.sendMessage("Doomsday stopped."); }
                        case "status" -> s.sendMessage("Doomsday active: " + plugin.lives().isActive());
                        case "test" -> s.sendMessage("DRY RUN (nothing changed): start would set active=true, refresh names for "
                                + Bukkit.getOnlinePlayers().size() + " online player(s), start life tracking at "
                                + plugin.getConfig().getInt("lives.starting", 3) + " lives. Currently active: " + plugin.lives().isActive());
                        default -> usage(s);
                    }
                }
                case "lives" -> {
                    if (a.length < 3) { usage(s); return true; }
                    OfflinePlayer t = target(s, a[2]); if (t == null) return true;
                    UUID id = t.getUniqueId();
                    if (a[1].equalsIgnoreCase("get")) { int n = plugin.lives().getLives(id); s.sendMessage(a[2] + ": " + n + " (" + plugin.lives().stage(n) + ")"); }
                    else if (a.length > 3) {
                        int n = Integer.parseInt(a[3]);
                        if (a[1].equalsIgnoreCase("set")) plugin.lives().setLives(id, n);
                        else if (a[1].equalsIgnoreCase("add")) plugin.lives().setLives(id, plugin.lives().getLives(id) + n);
                        else { usage(s); return true; }
                        plugin.audit().log(actor, "lives " + a[1] + " " + a[2] + " " + n);
                        s.sendMessage("Lives now " + plugin.lives().getLives(id));
                    } else usage(s);
                }
                case "altar" -> {
                    if (a.length < 2) { usage(s); return true; }
                    String sub = a[1].toLowerCase(Locale.ROOT);
                    if (sub.equals("list")) { for (String id : plugin.altars().ids()) s.sendMessage(id + ": " + (plugin.altars().initialized(id) ? fmt(plugin.altars().location(id)) : "not placed")); return true; }
                    if (a.length < 3) { usage(s); return true; }
                    String id = a[2].toLowerCase(Locale.ROOT);
                    if (plugin.altars().get(id) == null) { s.sendMessage("Valid altars: " + plugin.altars().ids()); return true; }
                    if (sub.equals("inspect")) {
                        s.sendMessage(plugin.altars().get(id).name() + ": " + (plugin.altars().initialized(id) ? fmt(plugin.altars().location(id)) : "not placed")
                            + " | core claimed by: " + plugin.store().cfg().getString("puzzles.solved." + puzzleFor(id), "nobody"));
                        return true;
                    }
                    if (!(s instanceof Player p)) { s.sendMessage("Players only."); return true; }
                    if (sub.equals("place")) {
                        String err = plugin.altars().place(id, p.getLocation());
                        if (err != null) { s.sendMessage(err); return true; }
                        plugin.audit().log(actor, "altar place " + id + " at " + fmt(p.getLocation())); s.sendMessage("Altar placed at your feet (build it underground to keep it hidden).");
                    } else if (sub.equals("init")) {
                        plugin.altars().setLocation(id, p.getLocation().subtract(0, 0, 0));
                        plugin.audit().log(actor, "altar init " + id + " at " + fmt(p.getLocation())); s.sendMessage("Altar registered at your block (no structure built). Stand on the block the player will right-click.");
                    } else usage(s);
                }
                case "core" -> {
                    for (var a2 : plugin.altars().all()) {
                        String pz = puzzleFor(a2.id());
                        s.sendMessage(a2.coreId() + ": altar " + (plugin.altars().initialized(a2.id()) ? "placed" : "missing") + ", claimed by " + plugin.store().cfg().getString("puzzles.solved." + pz, "nobody"));
                    }
                    s.sendMessage("Mass revival uses: " + plugin.store().cfg().getInt("revival.mass-uses", 0) + "/" + plugin.getConfig().getInt("revival.mass-max-uses", 1));
                }
                case "ritual" -> {
                    if (a.length < 2) { usage(s); return true; }
                    switch (a[1].toLowerCase(Locale.ROOT)) {
                        case "status" -> s.sendMessage(plugin.revival().status());
                        case "reset" -> { plugin.revival().cancelAll("an administrator reset it."); plugin.audit().log(actor, "ritual reset"); s.sendMessage("Active rituals cancelled (nothing was consumed)."); }
                        case "reset-cooldowns" -> { plugin.revival().resetCooldowns(); plugin.audit().log(actor, "ritual reset-cooldowns"); s.sendMessage("Core cooldowns cleared."); }
                        case "reset-mass" -> { plugin.revival().resetMassUses(); plugin.audit().log(actor, "ritual reset-mass"); s.sendMessage("Mass revival use counter reset."); }
                        case "test" -> {
                            if (!(s instanceof Player p)) { s.sendMessage("Players only."); return true; }
                            boolean mass = a.length > 2 && a[2].equalsIgnoreCase("mass");
                            s.sendMessage(plugin.revival().dryRun(p, mass, a.length > 2 ? a[2] : null));
                        }
                        default -> usage(s);
                    }
                }
                case "puzzle" -> {
                    if (a.length < 2) { usage(s); return true; }
                    if (a[1].equalsIgnoreCase("reset-global")) {
                        if (a.length < 3) { usage(s); return true; }
                        plugin.puzzles().resetGlobal(a[2]); plugin.audit().log(actor, "puzzle reset-global " + a[2]); s.sendMessage("Global claim cleared."); return true;
                    }
                    if (a.length < 3) { usage(s); return true; }
                    OfflinePlayer t = target(s, a[2]); if (t == null) return true;
                    if (a[1].equalsIgnoreCase("reset")) {
                        plugin.puzzles().resetPlayer(t.getUniqueId(), a.length > 3 ? a[3] : null);
                        plugin.audit().log(actor, "puzzle reset " + a[2] + (a.length > 3 ? " " + a[3] : "")); s.sendMessage("Puzzle progress reset.");
                    } else {
                        s.sendMessage(plugin.puzzles().describe(t.getUniqueId()));
                        s.sendMessage("Global: " + plugin.puzzles().describeGlobal());
                    }
                }
                case "book" -> {
                    if (a.length < 3) { usage(s); return true; }
                    OfflinePlayer t = target(s, a[2]); if (t == null) return true;
                    s.sendMessage(plugin.puzzles().describeBooks(t.getUniqueId()));
                }
                case "hint" -> {
                    if (a.length < 3) { usage(s); return true; }
                    Player t = Bukkit.getPlayerExact(a[1]);
                    if (t == null || plugin.altars().get(a[2]) == null) { s.sendMessage("Player offline or altar invalid."); return true; }
                    plugin.puzzles().sendHint(t, a[2]); plugin.audit().log(actor, "hint " + a[1] + " " + a[2]); s.sendMessage("Hint sent.");
                }
                case "reload" -> { plugin.reloadConfig(); plugin.audit().log(actor, "reload"); s.sendMessage("Config reloaded."); }
                default -> usage(s);
            }
        } catch (NumberFormatException ex) {
            s.sendMessage("Expected a number: " + ex.getMessage());
        }
        return true;
    }

    private String puzzleFor(String altar) { return switch (altar) { case "void" -> "first_seal"; case "embers" -> "ember_sequence"; default -> "forgotten_names"; }; }
    private String fmt(org.bukkit.Location l) { return l == null ? "(world not loaded)" : l.getWorld().getName() + " " + l.getBlockX() + "," + l.getBlockY() + "," + l.getBlockZ(); }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] a) {
        if (!s.hasPermission(PERM)) return List.of();
        List<String> opts = new ArrayList<>();
        List<String> players = Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList());
        if (a.length == 1) opts = SUBS;
        else switch (a[0].toLowerCase(Locale.ROOT)) {
            case "give" -> {
                if (a.length == 2) {
                    List<String> g = new ArrayList<>(plugin.weapons().ids()); g.add("all");
                    for (var d : plugin.items().defs()) g.add(d.id());
                    g.addAll(LoreBooks.ids());
                    opts = g;
                }
                else if (a.length == 3) opts = players;
            }
            case "test" -> opts = a.length == 2 ? new ArrayList<>(plugin.weapons().ids()) : a.length == 3 ? List.of("passive", "ability", "ultimate") : List.of();
            case "cooldown" -> opts = a.length == 2 ? List.of("inspect", "reset") : a.length == 3 ? players : a.length == 4 ? new ArrayList<>(plugin.weapons().ids()) : List.of();
            case "stacks" -> opts = a.length == 2 ? List.of("inspect", "reset") : a.length == 3 ? players : List.of();
            case "doomsday" -> opts = a.length == 2 ? List.of("start", "stop", "status", "test") : List.of();
            case "lives" -> opts = a.length == 2 ? List.of("get", "set", "add") : a.length == 3 ? players : List.of();
            case "altar" -> opts = a.length == 2 ? List.of("place", "init", "inspect", "list") : a.length == 3 ? new ArrayList<>(plugin.altars().ids()) : List.of();
            case "core" -> opts = a.length == 2 ? List.of("status") : List.of();
            case "ritual" -> opts = a.length == 2 ? List.of("status", "reset", "reset-cooldowns", "reset-mass", "test") : a.length == 3 ? List.of("mass") : List.of();
            case "puzzle" -> opts = a.length == 2 ? List.of("inspect", "reset", "reset-global") : a.length == 3 ? (a[1].equalsIgnoreCase("reset-global") ? PuzzleManager.IDS : players) : a.length == 4 ? PuzzleManager.IDS : List.of();
            case "book" -> opts = a.length == 2 ? List.of("progress") : a.length == 3 ? players : List.of();
            case "hint" -> opts = a.length == 2 ? players : a.length == 3 ? new ArrayList<>(plugin.altars().ids()) : List.of();
            default -> {}
        }
        String last = a[a.length - 1].toLowerCase(Locale.ROOT);
        return opts.stream().filter(o -> o.toLowerCase(Locale.ROOT).startsWith(last)).collect(Collectors.toList());
    }
}
