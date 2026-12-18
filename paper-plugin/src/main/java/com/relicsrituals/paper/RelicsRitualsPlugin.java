package com.relicsrituals.paper;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.command.*;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.*;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.*;

public final class RelicsRitualsPlugin extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {
    private NamespacedKey relicKey;
    private final Map<UUID, Map<String, Long>> cooldowns = new HashMap<>();
    private final Map<String, Location> altars = new LinkedHashMap<>();
    private PaperRitualManager ritualManager;

    @Override public void onEnable() {
        saveDefaultConfig();
        relicKey = new NamespacedKey(this, "relic_type");
        ritualManager = new PaperRitualManager(this);
        Objects.requireNonNull(getCommand("relic")).setExecutor(this);
        Objects.requireNonNull(getCommand("relic")).setTabCompleter(this);
        Objects.requireNonNull(getCommand("relicfx")).setExecutor(this);
        getServer().getPluginManager().registerEvents(this, this);
        loadAltars();
        getLogger().info("Relics & Rituals Paper enabled: 11 relics / 22 abilities.");
    }
    @Override public void onDisable() { saveAltars(); }

    private ItemStack createRelic(RelicType type) {
        ItemStack item = new ItemStack(type.icon);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ChatColor.LIGHT_PURPLE + "" + ChatColor.BOLD + type.display);
        meta.setLore(List.of(ChatColor.GRAY + "Relics & Rituals", ChatColor.YELLOW + "Hold in your offhand",
                ChatColor.GRAY + "Left click: primary ability", ChatColor.GRAY + "Sneak + left/right click: secondary"));
        meta.getPersistentDataContainer().set(relicKey, PersistentDataType.STRING, type.name());
        meta.addEnchant(Enchantment.UNBREAKING, 1, true);
        meta.setUnbreakable(true);
        item.setItemMeta(meta);
        return item;
    }
    private RelicType relic(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        String raw = item.getItemMeta().getPersistentDataContainer().get(relicKey, PersistentDataType.STRING);
        if (raw == null) return null;
        try { return RelicType.valueOf(raw); } catch (IllegalArgumentException ex) { return null; }
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] a) {
        // Client keybind bridge: R sends /relicfx r, Z sends /relicfx z.
        if (command.getName().equalsIgnoreCase("relicfx")) {
            if (!(sender instanceof Player p)) { sender.sendMessage("Player only."); return true; }
            if (a.length != 1) { p.sendMessage(ChatColor.RED + "Usage: /relicfx <r|z>"); return true; }
            String key = a[0].toLowerCase(Locale.ROOT);
            int slot = switch (key) {
                case "r", "primary", "1" -> 0;
                case "z", "secondary", "2" -> 1;
                default -> -1;
            };
            if (slot < 0) { p.sendMessage(ChatColor.RED + "Use /relicfx r (primary) or /relicfx z (secondary)."); return true; }
            RelicType held = relic(p.getInventory().getItemInOffHand());
            if (held == null) { p.sendActionBar(ChatColor.RED + "Hold a Relic in your offhand."); return true; }
            if (!p.isDead()) useAbility(p, held, slot);
            return true;
        }
        if (a.length == 0 || a[0].equalsIgnoreCase("help")) {
            sender.sendMessage(ChatColor.LIGHT_PURPLE + "Relics & Rituals commands:");
            sender.sendMessage("/relic ping | info | give <player> <relic> | test <player> <relic>");
            sender.sendMessage("/relic locate [relic] | ritual setup <relic> <initial|recovery> | ritual list");
            sender.sendMessage("Hold a Relic in your offhand. Left click = primary; sneak + click = secondary.");
            return true;
        }
        switch (a[0].toLowerCase()) {
            case "ping" -> sender.sendMessage(ChatColor.GREEN + "Relics & Rituals is loaded!");
            case "info" -> {
                if (!(sender instanceof Player p)) { sender.sendMessage("Player only."); return true; }
                RelicType type = relic(p.getInventory().getItemInOffHand());
                sender.sendMessage(type == null ? ChatColor.RED + "Hold a Relic in your offhand." : ChatColor.LIGHT_PURPLE + type.display + " — " + abilityNames(type));
            }
            case "give", "test" -> {
                if (a.length == 2 && sender instanceof Player p && p.getGameMode() == GameMode.CREATIVE) {
                    RelicType type = RelicType.parse(a[1]); if (type == null) return badRelic(sender);
                    p.getInventory().addItem(createRelic(type)); sender.sendMessage(ChatColor.GREEN + "Given " + type.display + "."); return true;
                }
                if (a.length != 3 || !sender.hasPermission("relics.admin")) return usage(sender, "/relic " + a[0] + " <player> <relic> (Creative self: /relic " + a[0] + " <relic>)");
                Player target = Bukkit.getPlayerExact(a[1]); RelicType type = RelicType.parse(a[2]);
                if (target == null) { sender.sendMessage(ChatColor.RED + "Player not online."); return true; }
                if (type == null) return badRelic(sender);
                target.getInventory().addItem(createRelic(type)); sender.sendMessage(ChatColor.GREEN + "Relic given to " + target.getName() + ".");
            }
            case "locate" -> {
                RelicType filter = a.length > 1 ? RelicType.parse(a[1]) : null;
                if (a.length > 1 && filter == null) return badRelic(sender);
                int count = 0;
                for (var entry : altars.entrySet()) {
                    if (filter != null && !entry.getKey().startsWith(filter.name() + "_")) continue;
                    Location l = entry.getValue();
                    if (sender instanceof Player p && !p.getWorld().equals(l.getWorld())) continue;
                    sender.sendMessage(ChatColor.GOLD + entry.getKey() + ChatColor.GRAY + " @ " + l.getWorld().getName() + " " + l.getBlockX() + " " + l.getBlockY() + " " + l.getBlockZ()); count++;
                }
                if (count == 0) sender.sendMessage(ChatColor.RED + "No configured altars found in this world.");
            }
            case "ritual" -> {
                if (!sender.hasPermission("relics.admin")) { sender.sendMessage(ChatColor.RED + "You need relics.admin."); return true; }
                if (a.length == 2 && a[1].equalsIgnoreCase("list")) {
                    if (altars.isEmpty()) sender.sendMessage("No altars configured.");
                    altars.forEach((id,l) -> sender.sendMessage(ChatColor.GOLD + id + ChatColor.GRAY + " @ " + l.getWorld().getName() + " " + l.getBlockX() + " " + l.getBlockY() + " " + l.getBlockZ()));
                    return true;
                }
                if (a.length == 4 && a[1].equalsIgnoreCase("setup") && sender instanceof Player p) {
                    RelicType type = RelicType.parse(a[2]); String kind = a[3].toLowerCase();
                    if (type == null) return badRelic(sender);
                    if (!kind.equals("initial") && !kind.equals("recovery")) return usage(sender, "/relic ritual setup <relic> <initial|recovery>");
                    Block target = p.getTargetBlockExact(6);
                    if (target == null) { sender.sendMessage(ChatColor.RED + "Look at the block that should activate the altar."); return true; }
                    String id = type.name() + "_" + kind.toUpperCase(); altars.put(id, target.getLocation());
                    ritualManager.buildAltar(target.getLocation()); saveAltars();
                    sender.sendMessage(ChatColor.GREEN + "Configured " + id + " at " + target.getX() + " " + target.getY() + " " + target.getZ()); return true;
                }
                return usage(sender, "/relic ritual setup <relic> <initial|recovery> OR /relic ritual list");
            }
            case "cooldowns" -> sender.sendMessage("Cooldowns are displayed when an ability is used.");
            case "stats" -> sender.sendMessage("Relics & Rituals stats are not yet persisted in this Paper port.");
            default -> sender.sendMessage(ChatColor.RED + "Unknown subcommand. Use /relic help.");
        }
        return true;
    }
    private boolean usage(CommandSender s,String text){s.sendMessage(ChatColor.RED+text);return true;}
    private boolean badRelic(CommandSender s){s.sendMessage(ChatColor.RED+"Unknown relic. Choose: "+String.join(", ",Arrays.stream(RelicType.values()).map(RelicType::key).toList()));return true;}
    private String abilityNames(RelicType t) {
        return switch(t) {
            case VOID -> "Void Dash / Void Step"; case STORM -> "Thunder Strike / Storm Surge";
            case BLOOD -> "Blood Mark / Blood Rush"; case GRAVITY -> "Gravity Pull / Gravity Burst";
            case PHANTOM -> "Phantom Clone / Vanish"; case FROST -> "Frost Trap / Ice Wall";
            case EMBER -> "Flame Burst / Fire Trail"; case ECHO -> "Sonic Pulse / Echo Scan";
            case AEGIS -> "Energy Shield / Counter"; case NATURE -> "Root Trap / Vine Whip";
            case TIME -> "Time Stop / Time Dash";
        };
    }
    @Override public List<String> onTabComplete(CommandSender sender,Command command,String alias,String[] a) {
        if(a.length==1)return starts(List.of("help","ping","info","give","test","locate","ritual","cooldowns","stats"),a[0]);
        if(a[0].equalsIgnoreCase("give")||a[0].equalsIgnoreCase("test")){
            if(a.length==2&&sender instanceof Player p&&p.getGameMode()==GameMode.CREATIVE)return relics(a[1]);
            if(a.length==2)return starts(Bukkit.getOnlinePlayers().stream().map(Player::getName).toList(),a[1]);
            if(a.length==3)return relics(a[2]);
        }
        if(a[0].equalsIgnoreCase("locate")&&a.length==2)return relics(a[1]);
        if(a[0].equalsIgnoreCase("ritual")){if(a.length==2)return starts(List.of("setup","list"),a[1]);if(a.length==3&&a[1].equalsIgnoreCase("setup"))return relics(a[2]);if(a.length==4&&a[1].equalsIgnoreCase("setup"))return starts(List.of("initial","recovery"),a[3]);}
        return List.of();
    }
    private List<String> relics(String s){return starts(Arrays.stream(RelicType.values()).map(RelicType::key).toList(),s);}
    private List<String> starts(List<String> list,String prefix){return list.stream().filter(x->x.toLowerCase().startsWith(prefix.toLowerCase())).toList();}

    @EventHandler public void onAbility(PlayerAnimationEvent event) {
        Player p=event.getPlayer(); RelicType type=relic(p.getInventory().getItemInOffHand());
        if(type!=null&&!p.isDead())useAbility(p,type,p.isSneaking()?1:0);
    }
    @EventHandler public void onInteract(PlayerInteractEvent e) {
        if(e.getHand()!=EquipmentSlot.HAND||(e.getAction()!=Action.RIGHT_CLICK_AIR&&e.getAction()!=Action.RIGHT_CLICK_BLOCK))return;
        Player p=e.getPlayer();
        if(e.getClickedBlock()!=null){
            Location clicked=e.getClickedBlock().getLocation();
            for(var entry:altars.entrySet()) if(entry.getValue().getWorld().equals(clicked.getWorld()) && entry.getValue().getBlockX()==clicked.getBlockX() && entry.getValue().getBlockY()==clicked.getBlockY() && entry.getValue().getBlockZ()==clicked.getBlockZ()){
                e.setCancelled(true); ritualManager.activate(p,entry.getKey(),entry.getValue()); return;
            }
        }
        RelicType type=relic(p.getInventory().getItemInOffHand());if(type==null)return;
        if(p.isSneaking()){useAbility(p,type,1);e.setCancelled(true);}
    }
    private void useAbility(Player p,RelicType type,int slot) {
        String id=type.name()+"_"+slot;long now=System.currentTimeMillis();
        Map<String,Long> map=cooldowns.computeIfAbsent(p.getUniqueId(),k->new HashMap<>());
        long ready=map.getOrDefault(id,0L);
        if(now<ready){p.sendActionBar(ChatColor.RED+"Cooldown: "+String.format(Locale.US,"%.1f",(ready-now)/1000.0)+"s");return;}
        if(executeAbility(p,type,slot)){map.put(id,now+(long)(getConfig().getDouble("abilities.cooldown-seconds",10)*1000));p.sendActionBar(ChatColor.LIGHT_PURPLE+abilityLabel(type,slot)+"!");}
    }
    private String abilityLabel(RelicType t,int slot){String[] pair=abilityNames(t).split(" / ");return pair[Math.min(slot,pair.length-1)];}

    private boolean executeAbility(Player p,RelicType t,int slot) {
        World w=p.getWorld();Location at=p.getLocation();Location center=at.clone().add(0,1,0);
        double range=getConfig().getDouble("abilities.range",20);
        List<LivingEntity> nearby=w.getNearbyEntities(at,range,range,range).stream().filter(e->e instanceof LivingEntity&&e!=p).map(e->(LivingEntity)e).toList();
        switch(t) {
            case VOID -> {
                if(slot==0){Vector v=p.getLocation().getDirection().normalize().multiply(1.8);v.setY(Math.max(v.getY(),.15));p.setVelocity(v);p.setFallDistance(0);w.spawnParticle(Particle.PORTAL,center,35,.4,.4,.4,.1);}
                else {Block b=p.getTargetBlockExact((int)range);if(b==null)return false;Location dest=b.getLocation().add(.5,1,.5);if(!dest.getBlock().isPassable()||!dest.clone().add(0,1,0).getBlock().isPassable())return false;p.teleport(dest);p.setFallDistance(0);w.spawnParticle(Particle.REVERSE_PORTAL,center,25,.4,.4,.4,.1);}
            }
            case STORM -> {
                if(slot==0){Block b=p.getTargetBlockExact((int)range);if(b==null)return false;w.strikeLightningEffect(b.getLocation().add(.5,0,.5));for(Entity e:w.getNearbyEntities(b.getLocation(),2,2,2))if(e instanceof LivingEntity le&&le!=p)le.damage(5,p);}
                else {for(LivingEntity e:nearby){e.damage(4,p);Vector v=e.getLocation().toVector().subtract(at.toVector());if(v.lengthSquared()>0)e.setVelocity(v.normalize().multiply(1.4).setY(.4));}w.spawnParticle(Particle.ELECTRIC_SPARK,center,60,2,1,2,.1);}
            }
            case BLOOD -> {if(slot==0){LivingEntity target=target(p,range);if(target==null)return false;target.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING,500,0));target.damage(1,p);}else{p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH,240,1));p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED,240,0));}}
            case GRAVITY -> {for(LivingEntity e:nearby){Vector d=at.toVector().subtract(e.getLocation().toVector());if(d.lengthSquared()==0)continue;d.normalize();if(slot==1)d.multiply(-1);e.setVelocity(d.multiply(slot==0?1.1:1.5).setY(.25));}w.spawnParticle(Particle.END_ROD,center,50,2,2,2,.1);}
            case PHANTOM -> {if(slot==0){ArmorStand clone=w.spawn(at,ArmorStand.class,as->{as.setVisible(false);as.setCustomName(ChatColor.DARK_AQUA+p.getName()+"'s Phantom");as.setCustomNameVisible(true);as.setGravity(false);as.setInvulnerable(true);as.setMarker(true);as.addScoreboardTag("relics_phantom");});Bukkit.getScheduler().runTaskLater(this,clone::remove,100L);}else{p.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY,120,0));p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED,120,1));}}
            case FROST -> {if(slot==0){LivingEntity target=target(p,range);if(target==null)return false;target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,100,5));w.spawnParticle(Particle.SNOWFLAKE,target.getLocation().add(0,1,0),35,.5,.5,.5);}else{Block b=p.getTargetBlockExact(5);if(b==null)return false;Location c=b.getLocation();for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){Block f=c.clone().add(x,0,z).getBlock();if(f.isPassable())f.setType(Material.ICE);}Bukkit.getScheduler().runTaskLater(this,()->{for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){Block f=c.clone().add(x,0,z).getBlock();if(f.getType()==Material.ICE)f.setType(Material.AIR);}},160L);}}
            case EMBER -> {if(slot==0){for(LivingEntity e:nearby)if(e.getLocation().distance(at)<5){e.setFireTicks(80);e.damage(4,p);}w.spawnParticle(Particle.FLAME,center,60,2,1,2,.04);}else{for(int i=1;i<=4;i++){Location point=at.clone().add(p.getLocation().getDirection().multiply(i));Block b=point.getBlock();if(b.isPassable())b.setType(Material.FIRE);}}}
            case ECHO -> {if(slot==0){for(LivingEntity e:nearby)if(e.getLocation().distance(at)<6){e.damage(3,p);Vector v=e.getLocation().toVector().subtract(at.toVector());if(v.lengthSquared()>0)e.setVelocity(v.normalize().multiply(1.5).setY(.5));}w.playSound(at,Sound.ENTITY_WARDEN_SONIC_BOOM,1,1);}else{for(LivingEntity e:nearby)e.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING,120,0));w.spawnParticle(Particle.SCULK_SOUL,center,45,range/3,2,range/3);}}
            case AEGIS -> {if(slot==0){p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE,160,2));p.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION,160,2));}else{p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE,60,3));for(LivingEntity e:nearby)if(e.getLocation().distance(at)<3)e.damage(3,p);}}
            case NATURE -> {if(slot==0){LivingEntity e=target(p,range);if(e==null)return false;e.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,100,4));e.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING,100,0));}else{LivingEntity e=target(p,range);if(e==null)return false;e.damage(4,p);e.setVelocity(p.getLocation().getDirection().multiply(1.2));}}
            case TIME -> {if(slot==0){for(LivingEntity e:nearby)e.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,80,8));p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED,80,1));}else{Vector v=p.getLocation().getDirection().multiply(2.2);v.setY(Math.max(v.getY(),.2));p.setVelocity(v);p.setFallDistance(0);}}
        }
        w.playSound(at,Sound.ENTITY_ENDERMAN_TELEPORT,.7f,1.2f);return true;
    }
    private LivingEntity target(Player p,double range) {
        RayTraceResult result=p.getWorld().rayTraceEntities(p.getEyeLocation(),p.getLocation().getDirection(),range,.8,e->e instanceof LivingEntity&&e!=p);
        return result!=null&&result.getHitEntity() instanceof LivingEntity le?le:null;
    }

    @EventHandler public void onDrop(PlayerDropItemEvent e){if(getConfig().getBoolean("settings.prevent-drop",true)&&relic(e.getItemDrop().getItemStack())!=null)e.setCancelled(true);}
    @EventHandler public void onDeath(PlayerDeathEvent e){ritualManager.onDeath(e);e.getDrops().removeIf(item->relic(item)!=null);}
    @EventHandler public void onQuit(PlayerQuitEvent e){ritualManager.onQuit(e.getPlayer());}

    public RelicType relicType(ItemStack item){return relic(item);}
    public void grantRelic(Player player, RelicType type){player.getInventory().addItem(createRelic(type));}
    @EventHandler public void onPickup(EntityPickupItemEvent e){if(relic(e.getItem().getItemStack())!=null)e.setCancelled(true);}

    private void loadAltars() {
        var section=getConfig().getConfigurationSection("altars");if(section==null)return;
        for(String id:section.getKeys(false)){String path="altars."+id+".";World world=Bukkit.getWorld(getConfig().getString(path+"world","world"));if(world!=null)altars.put(id,new Location(world,getConfig().getInt(path+"x"),getConfig().getInt(path+"y"),getConfig().getInt(path+"z")));}
    }
    private void saveAltars(){for(var entry:altars.entrySet()){Location l=entry.getValue();String path="altars."+entry.getKey()+".";getConfig().set(path+"world",l.getWorld().getName());getConfig().set(path+"x",l.getBlockX());getConfig().set(path+"y",l.getBlockY());getConfig().set(path+"z",l.getBlockZ());}saveConfig();}
}