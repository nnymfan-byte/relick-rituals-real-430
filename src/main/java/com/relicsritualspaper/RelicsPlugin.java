package com.relicsritualspaper;

import org.bukkit.plugin.java.JavaPlugin;

public final class RelicsPlugin extends JavaPlugin {
    private RelicItems relicItems;
    private RelicManager relicManager;
    private WorldFeatures worldFeatures;
    private RelicDatabase database;

    @Override public void onEnable() {
        saveDefaultConfig();
        relicItems = new RelicItems(this);
        try { database = new RelicDatabase(this); }
        catch (java.sql.SQLException ex) { getLogger().severe("Could not open relic database: "+ex.getMessage()); getServer().getPluginManager().disablePlugin(this); return; }
        relicManager = new RelicManager(this, relicItems, database);
        CooldownManager cooldowns = new CooldownManager(database);
        AbilityManager abilities = new AbilityManager(this, cooldowns);
        worldFeatures = new WorldFeatures(this, relicItems, relicManager);
        getServer().getPluginManager().registerEvents(new RelicListener(this, relicItems, relicManager, abilities), this);
        getServer().getPluginManager().registerEvents(worldFeatures, this);
        RelicsCommand command = new RelicsCommand(this, relicManager, worldFeatures);
        if (getCommand("relics") != null) {
            getCommand("relics").setExecutor(command);
            getCommand("relics").setTabCompleter(command);
        }
        SettingsMenu settingsMenu = new SettingsMenu(this);
        getServer().getPluginManager().registerEvents(settingsMenu, this);
        if (getCommand("settings") != null) getCommand("settings").setExecutor(settingsMenu);
        getLogger().info("Relics & Rituals Paper plugin enabled.");
    }

    @Override public void onDisable() {
        if (worldFeatures != null) worldFeatures.shutdown();
        if (relicManager != null) relicManager.save();
        if (database != null) database.close();
    }
}
