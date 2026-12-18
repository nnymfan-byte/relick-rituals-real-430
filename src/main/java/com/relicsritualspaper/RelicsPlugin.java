package com.relicsritualspaper;

import org.bukkit.plugin.java.JavaPlugin;

public final class RelicsPlugin extends JavaPlugin {
    private RelicItems relicItems;
    private RelicManager relicManager;
    private WorldFeatures worldFeatures;

    @Override public void onEnable() {
        saveDefaultConfig();
        relicItems = new RelicItems(this);
        relicManager = new RelicManager(this, relicItems);
        CooldownManager cooldowns = new CooldownManager();
        AbilityManager abilities = new AbilityManager(this, cooldowns);
        worldFeatures = new WorldFeatures(this, relicItems, relicManager);
        getServer().getPluginManager().registerEvents(new RelicListener(this, relicItems, relicManager, abilities), this);
        getServer().getPluginManager().registerEvents(worldFeatures, this);
        RelicsCommand command = new RelicsCommand(this, relicManager);
        if (getCommand("relics") != null) {
            getCommand("relics").setExecutor(command);
            getCommand("relics").setTabCompleter(command);
        }
        getLogger().info("Relics & Rituals Paper plugin enabled.");
    }

    @Override public void onDisable() {
        if (relicManager != null) relicManager.save();
    }
}
