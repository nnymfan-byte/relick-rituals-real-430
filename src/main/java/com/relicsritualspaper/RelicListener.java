package com.relicsritualspaper;

import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public final class RelicListener implements Listener {
    private final RelicsPlugin plugin;private final RelicItems items;private final RelicManager relics;private final AbilityManager abilities;
    public RelicListener(RelicsPlugin plugin,RelicItems items,RelicManager relics,AbilityManager abilities){this.plugin=plugin;this.items=items;this.relics=relics;this.abilities=abilities;}
    @EventHandler public void onJoin(PlayerJoinEvent e){relics.reconcile(e.getPlayer());}
    @EventHandler public void onDeath(PlayerDeathEvent e){
        java.util.Iterator<ItemStack> iterator=e.getDrops().iterator();
        boolean secured=false;
        while(iterator.hasNext()){
            ItemStack item=iterator.next();
            if(items.isRelic(item)){
                java.util.UUID bound=items.getOwner(item);
                RecoveryMailbox.store(plugin,bound!=null?bound:e.getEntity().getUniqueId(),item);
                iterator.remove();
                secured=true;
            }
        }
        if(secured)e.getEntity().sendMessage("§eYour bound relic was secured. Use /relics recover after respawning.");
    }

    @EventHandler public void onDrop(PlayerDropItemEvent e){
        if(items.isRelic(e.getItemDrop().getItemStack())) {
            e.setCancelled(true);
            e.getPlayer().sendMessage("§cYou cannot drop your bound relic.");
        }
    }
    @EventHandler public void onMode(PlayerGameModeChangeEvent e){
        if(e.getNewGameMode()!=GameMode.CREATIVE)plugin.getServer().getScheduler().runTask(plugin,()->relics.reconcile(e.getPlayer()));
    }
    @EventHandler public void onInteract(PlayerInteractEvent e){
        if(e.getHand()!=EquipmentSlot.HAND||(e.getAction()!=Action.RIGHT_CLICK_AIR&&e.getAction()!=Action.RIGHT_CLICK_BLOCK))return;
        Player p=e.getPlayer();if(!p.hasPermission("relics.use")||p.isDead()||p.getGameMode()==GameMode.SPECTATOR)return;
        RelicType type=items.getType(e.getItem());if(type==null)return;
        java.util.UUID boundOwner=items.getOwner(e.getItem());
        if(boundOwner!=null&&!boundOwner.equals(p.getUniqueId())){p.sendMessage("§cThis relic is bound to another player.");return;}
        if(p.getGameMode()!=GameMode.CREATIVE){RelicType owned=relics.owned(p);if(owned!=null&&owned!=type){p.sendMessage("§cThis is not your registered relic.");return;}}
        e.setCancelled(true);abilities.activate(p,type,p.isSneaking());
    }
    @EventHandler public void onPickup(EntityPickupItemEvent e){
        if(!(e.getEntity() instanceof Player p)||p.getGameMode()==GameMode.CREATIVE)return;
        RelicType type=items.getType(e.getItem().getItemStack());if(type==null)return;
        java.util.UUID bound=items.getOwner(e.getItem().getItemStack());
        if(bound!=null&&!bound.equals(p.getUniqueId())){e.setCancelled(true);return;}
        RelicType owned=relics.owned(p);
        if(owned!=null){
            boolean alreadyCarrying=false;
            for(ItemStack carried:p.getInventory().getContents())if(items.isRelic(carried)){alreadyCarrying=true;break;}
            if(owned!=type||alreadyCarrying){e.setCancelled(true);p.sendMessage("§cYou already own "+owned.displayName()+".");}
        }
    }
    @EventHandler public void onClick(InventoryClickEvent e){
        if(!(e.getWhoClicked() instanceof Player p)||p.getGameMode()==GameMode.CREATIVE)return;
        ItemStack cursor=e.getCursor(),clicked=e.getCurrentItem();
        boolean top=e.getClickedInventory()!=null&&e.getClickedInventory()!=p.getInventory();
        boolean hotbarRelic=e.getHotbarButton()>=0&&items.isRelic(p.getInventory().getItem(e.getHotbarButton()));
        boolean movingIntoContainer=e.isShiftClick()&&items.isRelic(clicked)&&e.getView().getTopInventory().getSize()>0;
        boolean foreignRelic=items.isRelic(clicked)&&items.getOwner(clicked)!=null&&!p.getUniqueId().equals(items.getOwner(clicked));
        if(foreignRelic||(top&&(items.isRelic(cursor)||hotbarRelic))||movingIntoContainer){
            e.setCancelled(true);p.sendMessage("§cBound relics cannot be transferred or stored this way.");
        }
    }
    @EventHandler public void onDrag(InventoryDragEvent e){
        if(!(e.getWhoClicked() instanceof Player p)||p.getGameMode()==GameMode.CREATIVE||!items.isRelic(e.getOldCursor()))return;
        if(e.getRawSlots().stream().anyMatch(slot->slot<e.getView().getTopInventory().getSize())){
            e.setCancelled(true);p.sendMessage("§cRelics cannot be stored in containers.");
        }
    }
}