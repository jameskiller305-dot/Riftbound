package com.riftbound.smp;

import com.riftbound.smp.weapons.*;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class RiftboundPlugin extends JavaPlugin {
    private DataStore store;
    private CooldownManager cooldowns;
    private StackStore stacks;
    private LifeManager lives;
    private WeaponManager weapons;
    private ItemManager items;
    private AltarManager altars;
    private PuzzleManager puzzles;
    private RevivalManager revival;
    private AuditLog audit;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        store = new DataStore(this);
        audit = new AuditLog(this);
        cooldowns = new CooldownManager(store);
        stacks = new StackStore(store);
        lives = new LifeManager(this, store);
        items = new ItemManager(this);
        altars = new AltarManager(this);
        puzzles = new PuzzleManager(this);
        revival = new RevivalManager(this);
        weapons = new WeaponManager(this, cooldowns, stacks);
        weapons.register(new Voidreaper(this, weapons));
        weapons.register(new Stormbreaker(this, weapons));
        weapons.register(new Bloodmoon(this, weapons));
        weapons.register(new Frostbite(this, weapons));
        weapons.register(new Solstice(this, weapons));
        weapons.register(new Soulcleaver(this, weapons));
        weapons.register(new Riftwalker(this, weapons));
        weapons.register(new Plaguebringer(this, weapons));
        weapons.register(new Eclipse(this, weapons));
        weapons.register(new Cataclysm(this, weapons));
        weapons.register(new Widowmaker(this, weapons));
        var pm = getServer().getPluginManager();
        pm.registerEvents(weapons, this);
        pm.registerEvents(lives, this);
        pm.registerEvents(items, this);
        pm.registerEvents(puzzles, this);
        pm.registerEvents(revival, this);
        lives.start();
        Bukkit.getScheduler().runTaskTimer(this, stacks::flush, 600L, 600L);
        AdminCommand cmd = new AdminCommand(this);
        PluginCommand pc = getCommand("riftbound");
        if (pc != null) { pc.setExecutor(cmd); pc.setTabCompleter(cmd); }
        ReviveCommand rc = new ReviveCommand(this);
        PluginCommand rv = getCommand("revive");
        if (rv != null) { rv.setExecutor(rc); rv.setTabCompleter(rc); }
        getLogger().info("Riftbound SMP enabled. Weapons: " + weapons.ids());
    }

    @Override
    public void onDisable() {
        if (lives != null) lives.clearTeams();
        if (revival != null) revival.cancelAll("the server is stopping.");
        if (weapons != null) weapons.cleanup();
        if (stacks != null) stacks.flush();
        if (store != null) store.save();
    }

    public DataStore store() { return store; }
    public CooldownManager cooldowns() { return cooldowns; }
    public StackStore stacks() { return stacks; }
    public LifeManager lives() { return lives; }
    public WeaponManager weapons() { return weapons; }
    public ItemManager items() { return items; }
    public AltarManager altars() { return altars; }
    public PuzzleManager puzzles() { return puzzles; }
    public RevivalManager revival() { return revival; }
    public AuditLog audit() { return audit; }
}
