package com.relicsritualspaper;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;

/** Simple in-game administration menu for the plugin's global settings. */
public final class SettingsMenu implements Listener, CommandExecutor {
    private static final String TITLE = "§8Relics & Rituals Settings";
    private final RelicsPlugin plugin;

    public SettingsMenu(RelicsPlugin plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Players only.");
            return true;
        }
        if (!player.hasPermission("relics.admin")) {
            player.sendMessage("§cYou do not have permission to use /settings.");
            return true;
        }
        open(player);
        return true;
    }

    private void open(Player player) {
        Inventory inventory = Bukkit.createInventory(null, 27, TITLE);
        inventory.setItem(11, setting(Material.STRUCTURE_BLOCK, "§eRitual structures",
            "structures.enabled", "§7Enable or disable new shrine generation."));
        inventory.setItem(13, setting(Material.CLOCK, "§bCooldown action bar",
            "settings.cooldown-actionbar", "§7Show ability cooldown feedback."));
        inventory.setItem(15, setting(Material.SHIELD, "§aPrevent friendly fire",
            "settings.prevent-friendly-fire", "§7Prevent relic abilities damaging teammates."));
        inventory.setItem(22, item(Material.BARRIER, "§cClose", List.of("§7Close this menu.")));
        player.openInventory(inventory);
    }

    private ItemStack setting(Material material, String name, String path, String description) {
        boolean enabled = plugin.getConfig().getBoolean(path, true);
        return item(material, name, List.of(description, "§7Status: " + (enabled ? "§aEnabled" : "§cDisabled"), "§eClick to toggle"));
    }

    private ItemStack item(Material material, String name, List<String> lore) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.setDisplayName(name);
        meta.setLore(lore);
        stack.setItemMeta(meta);
        return stack;
    }

    @EventHandler
    public void onMenuClick(InventoryClickEvent event) {
        if (!TITLE.equals(event.getView().getTitle())) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!player.hasPermission("relics.admin")) {
            player.closeInventory();
            return;
        }
        int slot = event.getRawSlot();
        String path = switch (slot) {
            case 11 -> "structures.enabled";
            case 13 -> "settings.cooldown-actionbar";
            case 15 -> "settings.prevent-friendly-fire";
            default -> null;
        };
        if (slot == 22) {
            player.closeInventory();
            return;
        }
        if (path == null || event.getRawSlot() >= event.getView().getTopInventory().getSize()) return;
        plugin.getConfig().set(path, !plugin.getConfig().getBoolean(path, true));
        plugin.saveConfig();
        player.sendMessage("§aUpdated §f" + path + "§a.");
        open(player);
    }
}
