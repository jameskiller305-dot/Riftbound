package com.riftbound.smp;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.*;

/** Altar puzzles. Personal discoveries and the global "first solver gets the Core" flags persist in data.yml. */
public final class PuzzleManager implements Listener {
    public static final List<String> IDS = List.of("first_seal", "ember_sequence", "forgotten_names", "binding_runes", "aurelian_secret", "hidden_revival");
    private static final String[] EMBER_SEQ = {"riftbound_ash", "echo_of_life", "last_ember"};

    private final RiftboundPlugin plugin;
    private final Map<UUID, Integer> emberProgress = new HashMap<>(); // in-progress sequence only; completion persists

    public PuzzleManager(RiftboundPlugin plugin) { this.plugin = plugin; }

    private DataStore s() { return plugin.store(); }
    private ItemManager items() { return plugin.items(); }
    private void say(Player p, String m, NamedTextColor c) { p.sendMessage(Component.text(m, c)); }

    public boolean flag(UUID id, String puzzle) { return s().cfg().getBoolean("puzzles." + id + "." + puzzle, false); }
    private void setFlag(UUID id, String puzzle, boolean v) { s().cfg().set("puzzles." + id + "." + puzzle, v ? true : null); s().save(); }
    public boolean solvedGlobally(String puzzle) { return s().cfg().contains("puzzles.solved." + puzzle); }

    public void resetPlayer(UUID id, String puzzleOrNull) {
        if (puzzleOrNull == null) s().cfg().set("puzzles." + id, null);
        else { s().cfg().set("puzzles." + id + "." + puzzleOrNull, null); if (puzzleOrNull.equals("forgotten_names")) s().cfg().set("puzzles." + id + ".forgotten_stage", null); }
        emberProgress.remove(id);
        s().save();
    }

    /** Clears the global "Core already claimed" flag so a Core reward can be issued again (admin only). */
    public void resetGlobal(String puzzle) { s().cfg().set("puzzles.solved." + puzzle, null); s().save(); }

    public String describe(UUID id) {
        StringBuilder sb = new StringBuilder();
        for (String pz : IDS) sb.append(pz).append("=").append(flag(id, pz)).append(" ");
        sb.append("forgotten_stage=").append(s().cfg().getInt("puzzles." + id + ".forgotten_stage", 0));
        return sb.toString();
    }

    public String describeGlobal() {
        StringBuilder sb = new StringBuilder();
        for (String pz : List.of("first_seal", "ember_sequence", "forgotten_names"))
            sb.append(pz).append("=").append(s().cfg().getString("puzzles.solved." + pz, "unsolved")).append(" ");
        return sb.toString();
    }

    public String describeBooks(UUID id) {
        StringBuilder sb = new StringBuilder();
        for (String b : LoreBooks.ids()) sb.append(b).append("=").append(s().cfg().getBoolean("discoveries." + id + ".books." + b, false) ? "found" : "-").append(" ");
        return sb.toString();
    }

    public void sendHint(Player p, String altarId) {
        AltarManager.AltarDef d = plugin.altars().get(altarId);
        if (d != null) say(p, "A whisper: \"" + d.clue() + "\"", NamedTextColor.GRAY);
    }

    @EventHandler public void onQuit(PlayerQuitEvent e) { emberProgress.remove(e.getPlayer().getUniqueId()); }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null) return;
        String altar = plugin.altars().altarAt(e.getClickedBlock());
        if (altar == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        switch (altar) {
            case "void" -> voidAltar(p);
            case "embers" -> embersAltar(p);
            case "forgotten" -> forgottenAltar(p);
        }
        discoveries(p);
    }

    private void inscription(Player p, String altar) {
        for (String l : plugin.altars().get(altar).inscription()) say(p, l, NamedTextColor.DARK_GRAY);
    }

    private void solve(Player p, String puzzle, String coreId) {
        setFlag(p.getUniqueId(), puzzle, true);
        String path = "puzzles.solved." + puzzle;
        if (s().cfg().contains(path)) { say(p, "The seal was already broken by another. The Core is gone from this place.", NamedTextColor.GRAY); return; }
        s().cfg().set(path, p.getUniqueId().toString()); // claim first, then grant: no duplicate Core rewards
        s().save();
        items().give(p, items().create(coreId));
        p.getWorld().spawnParticle(Particle.END_ROD, p.getLocation().add(0, 1, 0), 80, 0.6, 1, 0.6, 0.05);
        say(p, "The altar yields its Core.", NamedTextColor.GOLD);
        plugin.audit().log(p.getName(), "puzzle solved " + puzzle + " -> " + coreId);
    }

    private void voidAltar(Player p) {
        if (flag(p.getUniqueId(), "first_seal")) { say(p, "The first seal is already broken for you.", NamedTextColor.GRAY); return; }
        if (!items().hasBook(p, "last_journal")) { inscription(p, "void"); return; }
        say(p, "The journal's final clue matches the glyphs. The first seal answers.", NamedTextColor.LIGHT_PURPLE);
        solve(p, "first_seal", "core_void");
    }

    private void embersAltar(Player p) {
        UUID id = p.getUniqueId();
        if (flag(id, "ember_sequence")) { say(p, "The embers are quiet. You have already solved this.", NamedTextColor.GRAY); return; }
        if (!items().hasBook(p, "ashen_records")) { inscription(p, "embers"); return; }
        String held = items().identify(p.getInventory().getItemInMainHand());
        int idx = emberProgress.getOrDefault(id, 0);
        if (held == null || !Arrays.asList(EMBER_SEQ).contains(held)) {
            say(p, "Ritual sequence: " + idx + "/3. Offer items in the order the Records describe (hold one and click).", NamedTextColor.GRAY);
            return;
        }
        if (held.equals(EMBER_SEQ[idx])) {
            idx++;
            p.getWorld().spawnParticle(Particle.FLAME, p.getLocation().add(0, 1, 0), 30, 0.4, 0.6, 0.4, 0.02);
            if (idx >= 3) { emberProgress.remove(id); say(p, "The embers flare and settle. The sequence is complete.", NamedTextColor.RED); solve(p, "ember_sequence", "core_embers"); }
            else { emberProgress.put(id, idx); say(p, "The altar stirs (" + idx + "/3).", NamedTextColor.RED); }
        } else {
            emberProgress.remove(id);
            p.getWorld().spawnParticle(Particle.SMOKE, p.getLocation().add(0, 1, 0), 30, 0.4, 0.6, 0.4, 0.02);
            say(p, "The embers die. The sequence is broken; begin again.", NamedTextColor.DARK_GRAY);
        }
    }

    private void forgottenAltar(Player p) {
        UUID id = p.getUniqueId();
        if (flag(id, "forgotten_names")) { say(p, "The names are already restored for you.", NamedTextColor.GRAY); return; }
        String stagePath = "puzzles." + id + ".forgotten_stage";
        int stage = s().cfg().getInt(stagePath, 0);
        String held = items().identify(p.getInventory().getItemInMainHand());
        switch (stage) {
            case 0 -> {
                if ("forgotten_sigil".equals(held)) { s().cfg().set(stagePath, 1); s().save(); say(p, "The sigil glows. A hidden inscription appears: the names must be read.", NamedTextColor.AQUA); }
                else inscription(p, "forgotten");
            }
            case 1 -> {
                if (items().hasBook(p, "twelve_names")) { s().cfg().set(stagePath, 2); s().save(); say(p, "You read the erased names aloud. The altar waits for the keepers' proof.", NamedTextColor.AQUA); }
                else say(p, "The plaques are blank. You need a record of the names.", NamedTextColor.GRAY);
            }
            default -> {
                if ("sealkeepers_token".equals(held)) { say(p, "The token fits. The final seal opens.", NamedTextColor.AQUA); solve(p, "forgotten_names", "core_forgotten"); }
                else say(p, "Offer the keepers' proof (hold it and click).", NamedTextColor.GRAY);
            }
        }
    }

    /** Cross-altar discoveries, checked on every altar interaction. Nothing is consumed. */
    private void discoveries(Player p) {
        UUID id = p.getUniqueId();
        ItemManager it = items();
        if (!flag(id, "binding_runes") && it.has(p, "rune_void") && it.has(p, "rune_embers") && it.has(p, "rune_life") && it.has(p, "rune_binding")) {
            setFlag(id, "binding_runes", true);
            say(p, "The four runes resonate. You see it: the altars are bars, and something is held behind them. The original prison.", NamedTextColor.LIGHT_PURPLE);
        }
        if (!flag(id, "aurelian_secret") && it.has(p, "aurelian_broken_seal") && it.has(p, "aurelian_crown_fragment") && it.has(p, "forgotten_sigil") && it.has(p, "sealkeepers_token")) {
            setFlag(id, "aurelian_secret", true);
            say(p, "The four relics of the king's guilt align. Aurelian did not seal the prison. He opened it.", NamedTextColor.GOLD);
        }
        if (!flag(id, "hidden_revival") && flag(id, "binding_runes") && flag(id, "aurelian_secret") && it.hasBook(p, "last_truth")
                && it.has(p, "core_void") && it.has(p, "core_embers") && it.has(p, "core_forgotten") && it.has(p, "heart_of_the_rift")) {
            setFlag(id, "hidden_revival", true);
            say(p, "Everything fits. You understand the hidden ritual. Use /revive mass at the Altar of the Forgotten. It cannot be undone.", NamedTextColor.DARK_PURPLE);
        }
    }
}
