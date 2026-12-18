package com.relicsritualspaper;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Biome;
import org.bukkit.block.Chest;
import org.bukkit.block.Container;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.NamespacedKey;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.util.*;

/**
 * Exploration layer: deterministic shrines in newly generated chunks, loot,
 * ritual altars and a short rune-sequence Trial. All world edits run on main thread.
 */
public final class WorldFeatures implements Listener {
    private final RelicsPlugin plugin;
    private final RelicItems items;
    private final RelicManager relics;
    private final File file;
    private final YamlConfiguration data;
    private final Map<String, Shrine> shrines = new HashMap<>();
    private final Map<UUID, TrialRun> trials = new HashMap<>();
    private final NamespacedKey shrineKey;

    private static final Material[][] PALETTES = {
        {Material.BLACKSTONE,Material.POLISHED_BLACKSTONE_BRICKS,Material.MAGMA_BLOCK,Material.NETHER_BRICKS},
        {Material.PRISMARINE_BRICKS,Material.DARK_PRISMARINE,Material.SEA_LANTERN,Material.PRISMARINE},
        {Material.COPPER_BLOCK,Material.CUT_COPPER,Material.LIGHTNING_ROD,Material.EXPOSED_COPPER},
        {Material.STONE_BRICKS,Material.MOSSY_STONE_BRICKS,Material.COBBLESTONE,Material.ANDESITE},
        {Material.PACKED_ICE,Material.BLUE_ICE,Material.SNOW_BLOCK,Material.ICE},
        {Material.DEEPSLATE_BRICKS,Material.CRYING_OBSIDIAN,Material.PURPUR_BLOCK,Material.OBSIDIAN},
        {Material.QUARTZ_BRICKS,Material.SMOOTH_QUARTZ,Material.GOLD_BLOCK,Material.SEA_LANTERN},
        {Material.MOSS_BLOCK,Material.MOSSY_COBBLESTONE,Material.OAK_LOG,Material.FLOWERING_AZALEA_LEAVES}
    };
    private static final Material[] RUNES = {Material.AMETHYST_BLOCK,Material.CRYING_OBSIDIAN,Material.GLOWSTONE};

    public WorldFeatures(RelicsPlugin plugin, RelicItems items, RelicManager relics) {
        this.plugin=plugin; this.items=items; this.relics=relics;
        this.file=new File(plugin.getDataFolder(),"structures.yml");
        this.data=YamlConfiguration.loadConfiguration(file);
        this.shrineKey=new NamespacedKey(plugin,"ritual_shrine");
        for(String key:data.getKeys(false)) {
            String world=data.getString(key+".world");
            int x=data.getInt(key+".x"), y=data.getInt(key+".y"), z=data.getInt(key+".z");
            RelicType type=RelicType.fromId(data.getString(key+".relic",""));
            if(world!=null&&type!=null) {
                Shrine s=new Shrine(key,type,new Location(Bukkit.getWorld(world),x,y,z));
                if(s.location.getWorld()!=null) shrines.put(key,s);
            }
        }
    }

    @EventHandler public void onChunk(ChunkLoadEvent event) {
        if(!event.isNewChunk() || !plugin.getConfig().getBoolean("structures.enabled",true)) return;
        Chunk c=event.getChunk();
        if(c.getWorld().getEnvironment()==World.Environment.THE_END)return;
        long seed=c.getWorld().getSeed() ^ ((long)c.getX()*341873128712L) ^ ((long)c.getZ()*132897987541L);
        Random random=new Random(seed);
        if(random.nextInt(Math.max(1,plugin.getConfig().getInt("structures.one-in-chunks",360)))!=0) return;
        int x=(c.getX()<<4)+3+random.nextInt(10), z=(c.getZ()<<4)+3+random.nextInt(10);
        Biome biome=c.getWorld().getBiome(x,c.getWorld().getHighestBlockYAt(x,z),z);
        RelicType type=chooseRelic(biome,random);
        if(type==null) return;
        int y=c.getWorld().getHighestBlockYAt(x,z);
        int minimumY=plugin.getConfig().getInt("structures.minimum-y",45);
        while(y>minimumY && c.getWorld().getBlockAt(x,y-1,z).isLiquid()) y--;
        if(y<minimumY || y>plugin.getConfig().getInt("structures.maximum-y",190)) return;
        Block ground=c.getWorld().getBlockAt(x,y-1,z);
        if(!ground.getType().isSolid() || ground.isLiquid()) return;
        Location origin=new Location(c.getWorld(),x,y,z);
        String key=c.getWorld().getName()+":"+x+":"+y+":"+z;
        for(Shrine old:shrines.values()) if(old.location.getWorld().equals(c.getWorld()) && old.location.distanceSquared(origin)<plugin.getConfig().getInt("structures.minimum-distance",180)*plugin.getConfig().getInt("structures.minimum-distance",180)) return;
        buildShrine(origin,type,random);
        Shrine shrine=new Shrine(key,type,origin);
        shrines.put(key,shrine);
        data.set(key+".world",c.getWorld().getName());data.set(key+".x",x);data.set(key+".y",y);data.set(key+".z",z);data.set(key+".relic",type.id());
        save();
        plugin.getLogger().info("Generated "+type.displayName()+" shrine at "+x+", "+y+", "+z+" in "+c.getWorld().getName());
    }

    private RelicType chooseRelic(Biome b,Random r) {
        String n=b.name();
        List<RelicType> possible=new ArrayList<>();
        if(n.contains("DESERT")||n.contains("SAVANNA")||n.contains("BADLANDS")||n.contains("NETHER")) possible.add(RelicType.INFERNO_CORE);
        if(n.contains("OCEAN")||n.contains("RIVER")||n.contains("BEACH")||n.contains("SWAMP")) possible.add(RelicType.TIDAL_HEART);
        if(n.contains("MOUNTAIN")||n.contains("PEAK")||n.contains("HILL")||n.contains("STONY")) possible.add(RelicType.STORM_SIGIL);
        if(n.contains("FOREST")||n.contains("PLAINS")||n.contains("TAIGA")||n.contains("CAVE")) possible.add(RelicType.EARTHEN_HEART);
        if(n.contains("SNOW")||n.contains("ICE")||n.contains("FROZEN")||n.contains("GROVE")) possible.add(RelicType.FROST_CROWN);
        if(n.contains("DARK")||n.contains("DEEP")||n.contains("DRIPSTONE")||n.contains("MUSHROOM")) possible.add(RelicType.SHADOW_ESSENCE);
        if(n.contains("CHERRY")||n.contains("MEADOW")||n.contains("FLOWER")||n.contains("JUNGLE")) possible.add(RelicType.CELESTIAL_LIGHT);
        if(n.contains("OLD_GROWTH")||n.contains("BIRCH")||n.contains("JUNGLE")||n.contains("GROVE")) possible.add(RelicType.NATURES_SOUL);
        if(possible.isEmpty()) possible.addAll(Arrays.asList(RelicType.values()));
        return possible.get(r.nextInt(possible.size()));
    }

    private void buildShrine(Location o,RelicType type,Random random) {
        World w=o.getWorld(); int x=o.getBlockX(),y=o.getBlockY(),z=o.getBlockZ();
        Material[] p=PALETTES[type.ordinal()];
        // Each relic family has a different footprint, not just a recoloured copy.
        buildFootprint(w,x,y,z,type,p,random);
        for(int[] corner:new int[][]{{-3,-3},{-3,3},{3,-3},{3,3}}) {
            for(int h=0;h<3;h++) w.getBlockAt(x+corner[0],y+h,z+corner[1]).setType(p[h%2]);
            w.getBlockAt(x+corner[0],y+3,z+corner[1]).setType(p[2]);
        }
        decorateShrine(w,x,y,z,type,p,random);
        buildHiddenChamber(w,x,y,z,type,p,random);
        if(type.ordinal()%4==1) {
            w.getBlockAt(x-1,y+1,z-1).setType(p[1]);
            w.getBlockAt(x-2,y+2,z-2).setType(p[1]);
            w.getBlockAt(x-3,y+3,z-3).setType(Material.GOLD_BLOCK);
            // Clear headroom through the Shadow crypt roof so its ascent is actually traversable.
            w.getBlockAt(x-2,y+4,z-2).setType(Material.AIR);
            w.getBlockAt(x-3,y+4,z-3).setType(Material.AIR);
            w.getBlockAt(x-3,y+5,z-3).setType(Material.AIR);
        }
        w.getBlockAt(x,y,z).setType(Material.LODESTONE);
        w.getBlockAt(x-2,y,z).setType(RUNES[0]);
        w.getBlockAt(x+2,y,z).setType(RUNES[1]);
        w.getBlockAt(x,y,z+2).setType(RUNES[2]);
        w.getBlockAt(x,y,z-2).setType(RUNES[0]);
        w.getBlockAt(x,y+1,z).setType(p[2]);
        Block chestBlock=w.getBlockAt(x+1,y,z+1);chestBlock.setType(Material.CHEST);
        if(chestBlock.getState() instanceof Chest chest) {
            chest.getBlockInventory().addItem(new ItemStack(ritualMaterial(type),4+random.nextInt(3)));
            ItemStack clue=new ItemStack(Material.WRITTEN_BOOK);
            if(clue.getItemMeta() instanceof BookMeta book) {
                book.setTitle(type.displayName()+" Chronicle");
                book.setAuthor("The First Keepers");
                String clueText=switch(type.ordinal()%4) {
                    case 1 -> "The shrine's highest golden stone marks the end of the ascent. Reach it without leaving the sanctuary.";
                    case 2 -> "The three runes speak in reverse. Touch them in this order: "+sequenceText(reverse(sequenceFor(type)))+".";
                    case 3 -> "The memory has four beats. Repeat this pattern at the rune stones: "+sequenceText(memorySequenceFor(type))+".";
                    default -> "The rune order is written in the old cycle: "+sequenceText(sequenceFor(type))+".";
                };
                book.addPage("The "+type.displayName()+" shrine remembers an old ritual.\n\n"+clueText+"\n\nA hollow note echoes below the floor. Search for a concealed hatch and the buried offering chamber. Complete the Trial before the timer expires.");
                clue.setItemMeta(book);
            }
            chest.getBlockInventory().addItem(clue);
            chest.getBlockInventory().addItem(new ItemStack(Material.GOLD_INGOT,1+random.nextInt(3)));
            chest.update();
        }
        w.spawnParticle(Particle.END_ROD,o.clone().add(0,1,0),18,.8,.6,.8,.02);
    }


    private void buildFootprint(World w,int x,int y,int z,RelicType type,Material[] p,Random random) {
        for(int dx=-4;dx<=4;dx++) for(int dz=-4;dz<=4;dz++) {
            int ax=Math.abs(dx), az=Math.abs(dz);
            boolean core=ax<=2&&az<=2;
            boolean rim=switch(type) {
                case INFERNO_CORE -> ax+az==6 || (ax==4&&az==0) || (az==4&&ax==0);
                case TIDAL_HEART -> (ax==4&&az<=1)||(az==4&&ax<=1);
                case STORM_SIGIL -> (ax==4&&az==4)||(ax==4&&az==0)||(az==4&&ax==0);
                case EARTHEN_HEART -> dx*dx+dz*dz>=12&&dx*dx+dz*dz<=20;
                case FROST_CROWN -> ax==4||az==4||ax==az;
                case SHADOW_ESSENCE -> ax==4||az==4;
                case CELESTIAL_LIGHT -> Math.max(ax,az)==4&&ax+az<=6;
                case NATURES_SOUL -> (ax==4&&az<=2)||(az==4&&ax<=2)||(ax==3&&az==3&&random.nextBoolean());
            };
            if(core||rim) {
                Material floor=rim&&random.nextDouble()<.28?p[0]:p[1];
                w.getBlockAt(x+dx,y,z+dz).setType(floor);
            }
        }
        if(type==RelicType.SHADOW_ESSENCE) {
            // A roofed crypt with a single entrance on its north side.
            for(int dx=-4;dx<=4;dx++) for(int dz=-4;dz<=4;dz++) {
                if(Math.abs(dx)==4||Math.abs(dz)==4) {
                    if(!(dz==-4&&Math.abs(dx)<=1)) for(int h=1;h<=3;h++)w.getBlockAt(x+dx,y+h,z+dz).setType(p[h%2]);
                }
                if(Math.abs(dx)<=4&&Math.abs(dz)<=4)w.getBlockAt(x+dx,y+4,z+dz).setType(p[0]);
            }
            for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)w.getBlockAt(x+dx,y+4,z+dz).setType(Material.AIR);
        } else if(type==RelicType.TIDAL_HEART) {
            // Four shallow channels make the sanctuary read as a tidal cross.
            for(int i=-3;i<=3;i++) {
                if(i!=0) {
                    w.getBlockAt(x+i,y+1,z).setType(Material.WATER);
                    w.getBlockAt(x,y+1,z+i).setType(Material.WATER);
                }
            }
        } else if(type==RelicType.INFERNO_CORE) {
            for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++)
                if(Math.abs(dx)+Math.abs(dz)==3)w.getBlockAt(x+dx,y+1,z+dz).setType(Material.MAGMA_BLOCK);
        } else if(type==RelicType.FROST_CROWN) {
            for(int[] pos:new int[][]{{-4,0},{4,0},{0,-4},{0,4}})
                for(int h=1;h<=3;h++)w.getBlockAt(x+pos[0],y+h,z+pos[1]).setType(h%2==0?Material.BLUE_ICE:Material.PACKED_ICE);
        } else if(type==RelicType.CELESTIAL_LIGHT) {
            for(int[] pos:new int[][]{{-4,-2},{-4,2},{4,-2},{4,2}})
                for(int h=1;h<=3;h++)w.getBlockAt(x+pos[0],y+h,z+pos[1]).setType(h==3?Material.SEA_LANTERN:Material.QUARTZ_PILLAR);
        } else if(type==RelicType.NATURES_SOUL) {
            for(int[] pos:new int[][]{{-4,0},{4,0},{0,-4},{0,4}}) {
                w.getBlockAt(x+pos[0],y+1,z+pos[1]).setType(Material.OAK_LOG);
                w.getBlockAt(x+pos[0],y+2,z+pos[1]).setType(Material.OAK_LEAVES);
            }
        } else if(type==RelicType.STORM_SIGIL) {
            for(int[] pos:new int[][]{{-4,0},{4,0},{0,-4},{0,4}}) {
                w.getBlockAt(x+pos[0],y+1,z+pos[1]).setType(Material.CUT_COPPER);
                w.getBlockAt(x+pos[0],y+2,z+pos[1]).setType(Material.LIGHTNING_ROD);
            }
        } else if(type==RelicType.EARTHEN_HEART) {
            for(int[] pos:new int[][]{{-4,-2},{-4,2},{4,-2},{4,2}})
                w.getBlockAt(x+pos[0],y+1,z+pos[1]).setType(Material.MOSS_BLOCK);
        }
    }

    private void buildHiddenChamber(World w,int x,int y,int z,RelicType type,Material[] p,Random random) {
        // A small buried bonus chamber is connected to the surface by a concealed trapdoor.
        int shaftX=x+2,shaftZ=z+2;
        for(int dx=-3;dx<=3;dx++) for(int dz=-3;dz<=3;dz++) {
            w.getBlockAt(x+dx,y-9,z+dz).setType(p[1]);
            for(int dy=-8;dy<=-4;dy++) {
                boolean wall=Math.abs(dx)==3||Math.abs(dz)==3;
                w.getBlockAt(x+dx,y+dy,z+dz).setType(wall?p[0]:Material.AIR);
            }
            if(!(dx==2&&dz==2))w.getBlockAt(x+dx,y-3,z+dz).setType(p[0]);
            else w.getBlockAt(x+dx,y-3,z+dz).setType(Material.AIR);
        }
        for(int yy=y-1;yy>=y-8;yy--)w.getBlockAt(shaftX,yy,shaftZ).setType(Material.SCAFFOLDING);
        w.getBlockAt(shaftX,y,shaftZ).setType(Material.SPRUCE_TRAPDOOR);
        Block reward=w.getBlockAt(x-2,y-8,z+2);
        reward.setType(Material.CHEST);
        if(reward.getState() instanceof Chest chest) {
            chest.getBlockInventory().addItem(new ItemStack(ritualMaterial(type),1+random.nextInt(3)));
            chest.getBlockInventory().addItem(new ItemStack(Material.GOLD_INGOT,2+random.nextInt(4)));
            Material bonus=switch(type) {
                case INFERNO_CORE -> Material.FIRE_CHARGE;
                case TIDAL_HEART -> Material.HEART_OF_THE_SEA;
                case STORM_SIGIL -> Material.COPPER_INGOT;
                case EARTHEN_HEART -> Material.EMERALD;
                case FROST_CROWN -> Material.PACKED_ICE;
                case SHADOW_ESSENCE -> Material.ENDER_PEARL;
                case CELESTIAL_LIGHT -> Material.GLOWSTONE;
                case NATURES_SOUL -> Material.GOLDEN_CARROT;
            };
            chest.getBlockInventory().addItem(new ItemStack(bonus,1+random.nextInt(2)));
            chest.update();
        }
    }

    private void decorateShrine(World w,int x,int y,int z,RelicType type,Material[] p,Random random) {
        switch(type) {
            case INFERNO_CORE -> {
                for(int dx:new int[]{-3,3}) {
                    w.getBlockAt(x+dx,y+1,z).setType(Material.SOUL_CAMPFIRE);
                    w.getBlockAt(x+dx,y+2,z).setType(Material.IRON_BARS);
                }
                w.getBlockAt(x,y+1,z-3).setType(Material.MAGMA_BLOCK);
                w.getBlockAt(x,y+1,z+3).setType(Material.MAGMA_BLOCK);
            }
            case TIDAL_HEART -> {
                for(int[] pos:new int[][]{{-3,0},{3,0},{0,-3},{0,3}}) {
                    w.getBlockAt(x+pos[0],y+1,z+pos[1]).setType(Material.SEA_LANTERN);
                    w.getBlockAt(x+pos[0],y+2,z+pos[1]).setType(Material.WATER);
                }
                w.getBlockAt(x-3,y+2,z-3).setType(Material.PRISMARINE_BRICKS);
                w.getBlockAt(x+3,y+2,z+3).setType(Material.PRISMARINE_BRICKS);
            }
            case STORM_SIGIL -> {
                for(int[] pos:new int[][]{{-3,-3},{-3,3},{3,-3},{3,3}}) {
                    w.getBlockAt(x+pos[0],y+4,z+pos[1]).setType(Material.LIGHTNING_ROD);
                    w.getBlockAt(x+pos[0],y+5,z+pos[1]).setType(Material.COPPER_BULB);
                }
            }
            case EARTHEN_HEART -> {
                for(int i=0;i<8;i++) {
                    double a=Math.PI*2*i/8.0;
                    int bx=x+(int)Math.round(Math.cos(a)*5), bz=z+(int)Math.round(Math.sin(a)*5);
                    w.getBlockAt(bx,y,bz).setType(i%2==0?Material.MOSSY_COBBLESTONE:Material.MOSS_BLOCK);
                    if(i%2==0) w.getBlockAt(bx,y+1,bz).setType(Material.MOSS_CARPET);
                }
            }
            case FROST_CROWN -> {
                for(int[] pos:new int[][]{{-3,-3},{-3,3},{3,-3},{3,3}}) {
                    for(int h=0;h<2+random.nextInt(3);h++) w.getBlockAt(x+pos[0],y+4+h,z+pos[1]).setType(h%2==0?Material.PACKED_ICE:Material.BLUE_ICE);
                }
                w.getBlockAt(x,y+2,z-3).setType(Material.SNOW_BLOCK);
                w.getBlockAt(x,y+2,z+3).setType(Material.SNOW_BLOCK);
            }
            case SHADOW_ESSENCE -> {
                for(int[] pos:new int[][]{{-3,0},{3,0},{0,-3},{0,3}}) {
                    for(int h=0;h<3;h++) w.getBlockAt(x+pos[0],y+1+h,z+pos[1]).setType(Material.CRYING_OBSIDIAN);
                    w.getBlockAt(x+pos[0],y+4,z+pos[1]).setType(Material.SOUL_LANTERN);
                }
            }
            case CELESTIAL_LIGHT -> {
                for(int dx:new int[]{-2,2}) for(int dz:new int[]{-2,2}) {
                    w.getBlockAt(x+dx,y+1,z+dz).setType(Material.GOLD_BLOCK);
                    w.getBlockAt(x+dx,y+2,z+dz).setType(Material.QUARTZ_PILLAR);
                    w.getBlockAt(x+dx,y+3,z+dz).setType(Material.SEA_LANTERN);
                }
                w.getBlockAt(x,y+2,z-3).setType(Material.BEACON);
            }
            case NATURES_SOUL -> {
                for(int dx=-2;dx<=2;dx++) for(int dz=-2;dz<=2;dz++)
                    if(Math.abs(dx)+Math.abs(dz)<=3) w.getBlockAt(x+dx,y+4,z+dz).setType(Material.OAK_LEAVES);
                for(int[] pos:new int[][]{{-3,0},{3,0},{0,-3},{0,3}}) {
                    w.getBlockAt(x+pos[0],y+1,z+pos[1]).setType(Material.OAK_LOG);
                    w.getBlockAt(x+pos[0],y+2,z+pos[1]).setType(Material.FLOWERING_AZALEA_LEAVES);
                }
            }
        }
    }

    private Material ritualMaterial(RelicType t) {
        return switch(t) {
            case INFERNO_CORE -> Material.BLAZE_POWDER;
            case TIDAL_HEART -> Material.PRISMARINE_CRYSTALS;
            case STORM_SIGIL -> Material.AMETHYST_SHARD;
            case EARTHEN_HEART -> Material.IRON_INGOT;
            case FROST_CROWN -> Material.SNOWBALL;
            case SHADOW_ESSENCE -> Material.ENDER_PEARL;
            case CELESTIAL_LIGHT -> Material.GLOWSTONE_DUST;
            case NATURES_SOUL -> Material.BONE_MEAL;
        };
    }

    @EventHandler public void onInteract(PlayerInteractEvent e) {
        if(e.getAction()!=Action.RIGHT_CLICK_BLOCK || e.getClickedBlock()==null || e.getHand()!=EquipmentSlot.HAND) return;
        Player p=e.getPlayer(); Block b=e.getClickedBlock();
        if(b.getType()!=Material.LODESTONE && !isRune(b.getType())) return;
        Shrine shrine=findShrine(b.getLocation());
        if(shrine==null) return;
        e.setCancelled(true);
        if(b.getType()==Material.LODESTONE) begin(p,shrine);
        else progress(p,shrine,b);
    }

    public void locate(Player player, RelicType filter) {
        Shrine nearest=null;
        double best=Double.MAX_VALUE;
        for(Shrine shrine:shrines.values()) {
            if(!shrine.location.getWorld().equals(player.getWorld())) continue;
            if(filter!=null&&shrine.type!=filter) continue;
            double distance=player.getLocation().distanceSquared(shrine.location);
            if(distance<best){best=distance;nearest=shrine;}
        }
        if(nearest==null) {
            player.sendMessage(filter==null
                ? "§cNo ritual shrine has been discovered in this world yet."
                : "§cNo "+filter.displayName()+" shrine has been discovered in this world yet.");
            return;
        }
        Location at=nearest.location;
        player.sendMessage("§6✦ Nearest ritual shrine: "+nearest.type.color()+nearest.type.displayName());
        player.sendMessage("§eCoordinates: §f"+at.getBlockX()+", "+at.getBlockY()+", "+at.getBlockZ());
        player.sendMessage("§7Distance: §f"+Math.round(Math.sqrt(best))+" blocks §8| §7World: §f"+at.getWorld().getName());
    }

    private Shrine findShrine(Location loc) {
        for(Shrine s:shrines.values()) if(s.location.getWorld().equals(loc.getWorld()) && s.location.distanceSquared(loc)<=30) return s;
        return null;
    }
    private boolean isRune(Material m){return m==RUNES[0]||m==RUNES[1]||m==RUNES[2];}

    private void begin(Player p,Shrine s) {
        if(p.getGameMode()!=GameMode.CREATIVE && relics.owned(p)!=null) {p.sendMessage("§cYou already have a relic.");return;}
        if(trials.containsKey(p.getUniqueId())) {p.sendMessage("§cYou already have an active Trial.");return;}
        Material ingredient=ritualMaterial(s.type);
        int needed=plugin.getConfig().getInt("rituals.ingredient-count",4);
        if(count(p,ingredient)<needed) {p.sendMessage("§cThe altar requires "+needed+" "+ingredient.name().toLowerCase().replace('_',' ')+". Search the shrine chest and nearby world for offerings.");return;}
        remove(p,ingredient,needed);
        TrialMode mode=switch(s.type.ordinal()%4){case 1->TrialMode.PARKOUR;case 2->TrialMode.ECHO;case 3->TrialMode.MEMORY;default->TrialMode.RUNES;};
        int[] sequence=switch(mode){case PARKOUR->new int[0];case ECHO->reverse(sequenceFor(s.type));case MEMORY->memorySequenceFor(s.type);default->sequenceFor(s.type);};
        Location target=mode==TrialMode.PARKOUR?s.location.clone().add(-3,3,-3):null;
        TrialRun run=new TrialRun(s,mode,sequence,target,ingredient,needed);
        trials.put(p.getUniqueId(),run);
        if(mode==TrialMode.PARKOUR){
            p.sendTitle("§6ASCENT TRIAL","§7Reach the golden summit",10,50,10);
            p.sendMessage("§eClimb the ancient steps and touch the golden summit.");
        }else if(mode==TrialMode.ECHO){
            p.sendTitle("§6ECHO TRIAL","§7Repeat the reversed rune cycle",10,50,10);
            p.sendMessage("§eFirst rune: §f"+sequenceName(run.sequence[0]));
        }else if(mode==TrialMode.MEMORY){
            p.sendTitle("§6MEMORY TRIAL","§7Repeat the four-beat pattern",10,50,10);
            p.sendMessage("§eRemember the four marks from the Chronicle.");
        }else{
            p.sendTitle("§6RUNE TRIAL","§7Touch the three runes in order",10,50,10);
            p.sendMessage("§eThe first rune is §f"+sequenceName(run.sequence[0])+"§e. Follow the ancient cycle!");
        }
        p.playSound(p.getLocation(),Sound.BLOCK_BEACON_ACTIVATE,1,1);
        run.timeout=plugin.getServer().getScheduler().runTaskLater(plugin,()->{
            if(trials.remove(p.getUniqueId())!=null) p.sendMessage("§cThe Trial timed out. The offering was consumed.");
        },plugin.getConfig().getLong("trials.time-limit-seconds",75)*20L);
    }

    private int[] sequenceFor(RelicType t) {
        int shift=t.ordinal()%3;
        return new int[]{shift,(shift+1)%3,(shift+2)%3};
    }
    private int[] memorySequenceFor(RelicType t) {
        int shift=t.ordinal()%3;
        return new int[]{shift,(shift+2)%3,(shift+1)%3,shift};
    }
    private int[] reverse(int[] source) {
        int[] result=new int[source.length];
        for(int i=0;i<source.length;i++)result[i]=source[source.length-1-i];
        return result;
    }
    private String sequenceText(int[] sequence) {
        StringJoiner joiner=new StringJoiner(" → ");
        for(int rune:sequence)joiner.add(sequenceName(rune));
        return joiner.toString();
    }
    private String sequenceName(int i){return switch(i){case 0->"AMETHYST";case 1->"VOID";default->"LIGHT";};}

    private void progress(Player p,Shrine s,Block b) {
        TrialRun run=trials.get(p.getUniqueId());
        if(run==null||!run.shrine.key.equals(s.key)||run.mode==TrialMode.PARKOUR) return;
        int rune=b.getType()==RUNES[0]?0:b.getType()==RUNES[1]?1:2;
        if(rune!=run.sequence[run.progress]) {
            run.progress=0;p.sendMessage("§cWrong rune. The sequence has reset.");
            p.playSound(p.getLocation(),Sound.BLOCK_NOTE_BLOCK_BASS,1,.6f);return;
        }
        run.progress++;p.playSound(p.getLocation(),Sound.BLOCK_NOTE_BLOCK_CHIME,1,1.2f);
        p.sendActionBar("§6Trial: §f"+run.progress+"/"+run.sequence.length+" runes");
        if(run.progress>=run.sequence.length) complete(p,run);
    }

    @EventHandler public void onMove(PlayerMoveEvent e) {
        if(e.getTo()==null||(e.getFrom().getBlockX()==e.getTo().getBlockX()&&e.getFrom().getBlockY()==e.getTo().getBlockY()&&e.getFrom().getBlockZ()==e.getTo().getBlockZ()))return;
        TrialRun run=trials.get(e.getPlayer().getUniqueId());
        if(run==null||run.mode!=TrialMode.PARKOUR||run.target==null)return;
        Block standing=e.getTo().getBlock().getRelative(BlockFace.DOWN);
        if(e.getPlayer().isOnGround()&&e.getFrom().distanceSquared(run.target.clone().add(0,1,0))<16&&standing.getType()==Material.GOLD_BLOCK&&standing.getLocation().equals(run.target.getBlock().getLocation()))complete(e.getPlayer(),run);
    }

    @EventHandler public void onQuit(PlayerQuitEvent e) {
        TrialRun run=trials.remove(e.getPlayer().getUniqueId());
        if(run!=null) {
            if(run.timeout!=null)run.timeout.cancel();
            Map<Integer,ItemStack> overflow=e.getPlayer().getInventory().addItem(new ItemStack(run.offering,run.amount));
            overflow.values().forEach(item->e.getPlayer().getWorld().dropItemNaturally(e.getPlayer().getLocation(),item));
            e.getPlayer().sendMessage("§eYour Trial was cancelled when you disconnected. Your offering was returned.");
        }
    }

    public void shutdown() {
        for(Map.Entry<UUID,TrialRun> entry:trials.entrySet()) {
            TrialRun run=entry.getValue();
            if(run.timeout!=null)run.timeout.cancel();
            Player player=Bukkit.getPlayer(entry.getKey());
            if(player!=null) {
                Map<Integer,ItemStack> overflow=player.getInventory().addItem(new ItemStack(run.offering,run.amount));
                overflow.values().forEach(item->player.getWorld().dropItemNaturally(player.getLocation(),item));
                player.sendMessage("§eThe server is restarting. Your unfinished Trial offering was returned.");
            }
        }
        trials.clear();
    }

    private void complete(Player p,TrialRun run) {
        if(p.getInventory().firstEmpty()<0) {
            p.sendMessage("§eYour Trial is complete, but your inventory is full. Make one free slot and repeat the final step to claim the relic.");
            if(run.mode!=TrialMode.PARKOUR)run.progress=Math.max(0,run.sequence.length-1);
            return;
        }
        trials.remove(p.getUniqueId());
        if(run.timeout!=null)run.timeout.cancel();
        if(!relics.give(p,run.shrine.type))return;
        p.sendTitle("§aRELIC CLAIMED",run.shrine.type.color()+run.shrine.type.displayName(),10,70,20);
        p.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING,p.getLocation().add(0,1,0),80,1,1,1,.2);
        p.playSound(p.getLocation(),Sound.UI_TOAST_CHALLENGE_COMPLETE,1,1);
    }

    @EventHandler public void onPlace(BlockPlaceEvent e) {
        if(isProtectedShrineBlock(e.getBlockPlaced())) {
            e.setCancelled(true);
            e.getPlayer().sendMessage("§cYou cannot alter an ancient Trial shrine.");
        }
    }

    @EventHandler public void onEntityExplode(EntityExplodeEvent e) {
        e.blockList().removeIf(this::isProtectedShrineBlock);
    }

    @EventHandler public void onBlockExplode(BlockExplodeEvent e) {
        e.blockList().removeIf(this::isProtectedShrineBlock);
    }

    private boolean isProtectedShrineBlock(Block block) {
        Location loc=block.getLocation();
        for(Shrine shrine:shrines.values()) {
            if(!shrine.location.getWorld().equals(loc.getWorld()))continue;
            int dx=Math.abs(loc.getBlockX()-shrine.location.getBlockX());
            int dz=Math.abs(loc.getBlockZ()-shrine.location.getBlockZ());
            int dy=loc.getBlockY()-shrine.location.getBlockY();
            if(dx<=4&&dz<=4&&dy>=-9&&dy<=7)return true;
        }
        return false;
    }

    @EventHandler public void onBreak(BlockBreakEvent e) {
        if(!isProtectedShrineBlock(e.getBlock()))return;
        e.setCancelled(true);
        e.getPlayer().sendMessage("§cThe ancient shrine and its buried chamber are protected from mining.");
    }
    private int count(Player p,Material m){int n=0;for(ItemStack i:p.getInventory().getContents())if(i!=null&&i.getType()==m)n+=i.getAmount();return n;}
    private void remove(Player p,Material m,int amount){for(ItemStack i:p.getInventory().getContents()){if(i==null||i.getType()!=m)continue;int take=Math.min(amount,i.getAmount());i.setAmount(i.getAmount()-take);amount-=take;if(amount<=0)break;}}
    private void save(){try{data.save(file);}catch(IOException ex){plugin.getLogger().severe("Could not save structures.yml: "+ex.getMessage());}}

    private static final class Shrine {
        final String key;final RelicType type;final Location location;
        Shrine(String key,RelicType type,Location location){this.key=key;this.type=type;this.location=location;}
    }
    private enum TrialMode { RUNES, PARKOUR, ECHO, MEMORY }
    private static final class TrialRun {
        final Shrine shrine;final TrialMode mode;final int[] sequence;final Location target;final Material offering;final int amount;int progress=0;BukkitTask timeout;
        TrialRun(Shrine shrine,TrialMode mode,int[] sequence,Location target,Material offering,int amount){this.shrine=shrine;this.mode=mode;this.sequence=sequence;this.target=target;this.offering=offering;this.amount=amount;}
    }
}
