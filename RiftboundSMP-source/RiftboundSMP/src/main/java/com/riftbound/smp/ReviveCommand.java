package com.riftbound.smp;

import org.bukkit.command.*;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public final class ReviveCommand implements CommandExecutor, TabCompleter {
    private final RiftboundPlugin plugin;
    public ReviveCommand(RiftboundPlugin plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender s, Command c, String l, String[] a) {
        if (!(s instanceof Player p)) { s.sendMessage("Players only."); return true; }
        if (a.length != 1) { s.sendMessage("/revive <player> | /revive mass"); return true; }
        if (a[0].equalsIgnoreCase("mass")) plugin.revival().startMass(p);
        else plugin.revival().startStandard(p, a[0]);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] a) {
        List<String> out = new ArrayList<>();
        if (a.length == 1) {
            if ("mass".startsWith(a[0].toLowerCase())) out.add("mass");
            for (Player p : org.bukkit.Bukkit.getOnlinePlayers()) if (p.getName().toLowerCase().startsWith(a[0].toLowerCase())) out.add(p.getName());
        }
        return out;
    }
}
