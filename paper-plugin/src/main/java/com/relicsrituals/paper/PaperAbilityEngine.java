package com.relicsrituals.paper;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.potion.*;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.*;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import java.util.*;

public final class PaperAbilityEngine implements Listener {
    private final RelicsRitualsPlugin plugin;
    private final Map<UUID,Integer> bloodHits = new HashMap<>();
    private final Map<UUID,Long> bloodDrainEnds = new HashMap<>();
    private final Map<UUID,Double> bloodCaps = new HashMap<>();
    private final Map<UUID,Long> bloodCapEnds = new HashMap<>();
    private final Map<UUID,Double> bloodOriginalMax = new HashMap<>();
    private final Map<UUID,Long> playerFreezeEnds = new HashMap<>();
    private final Map<UUID,Map<String,Long>> cooldowns = new HashMap<>();
    private final Map<UUID,List<BlockDisplay>> gravityRocks = new HashMap<>();
    private final Map<UUID,Integer> gravityOrbitTasks = new HashMap<>();

    public PaperAbilityEngine(RelicsRitualsPlugin plugin){this.plugin=plugin;}
    public int cooldown(RelicType t,int slot){
        return switch(t){
            case VOID -> slot==0?10:20; case STORM -> slot==0?20:10;
            case BLOOD -> slot==0?10:20; case GRAVITY -> slot==0?10:20;
            case PHANTOM -> slot==0?15:20; case FROST -> slot==0?15:10;
            case EMBER -> slot==0?15:20; case ECHO -> slot==0?10:15;
            case AEGIS -> 20; case NATURE -> slot==0?20:60;
            case TIME -> slot==0?30:50;
        };
    }
    public boolean cast(Player p,RelicType t,int slot){
        String id=t.name()+slot; long now=System.currentTimeMillis();
        long ready=cooldowns.computeIfAbsent(p.getUniqueId(),k->new HashMap<>()).getOrDefault(id,0L);
        if(now<ready){p.sendActionBar(ChatColor.RED+"Cooldown : "+((ready-now+999)/1000)+"s");return false;}
        boolean ok=execute(p,t,slot);
        if(ok){cooldowns.get(p.getUniqueId()).put(id,now+cooldown(t,slot)*1000L);RelicCastAnimations.play(plugin,p,t,slot);p.sendActionBar(ChatColor.LIGHT_PURPLE+(slot==0?"R":"Z")+" — "+t.display);}
        return ok;
    }
    private LivingEntity target(Player p,double range){
        RayTraceResult r=p.getWorld().rayTraceEntities(p.getEyeLocation(),p.getEyeLocation().getDirection(),range,.8,e->e instanceof LivingEntity&&e!=p);
        return r!=null&&r.getHitEntity() instanceof LivingEntity l?l:null;
    }
    private List<LivingEntity> around(Location c,double radius,Player except){
        return c.getWorld().getNearbyEntities(c,radius,radius,radius).stream().filter(e->e instanceof LivingEntity&&e!=except).map(e->(LivingEntity)e).filter(e->e.getLocation().distanceSquared(c)<=radius*radius).toList();
    }
    private void particles(Location l,Particle p,int n,double spread){l.getWorld().spawnParticle(p,l,n,spread,spread,spread,.03);}
    private void freeze(LivingEntity e,int ticks){
        e.setVelocity(new Vector(0,0,0));
        e.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,ticks,10,true,true,true));
        e.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS,ticks,5,true,true,true));
        if(e instanceof Player player){
            UUID id=player.getUniqueId();
            playerFreezeEnds.put(id,System.currentTimeMillis()+ticks*50L);
            Bukkit.getScheduler().runTaskTimer(plugin,new BukkitRunnable(){int left=ticks;public void run(){
                if(!player.isOnline()||left--<=0){playerFreezeEnds.remove(id);cancel();return;}
                player.setVelocity(new Vector(0,0,0));
            }},0L,1L);
        }else if(e instanceof Mob m){
            boolean old=m.hasAI();m.setAI(false);
            BukkitRunnable hold=new BukkitRunnable(){int left=ticks;public void run(){
                if(!m.isValid()||left--<=0){if(m.isValid())m.setAI(old);cancel();return;}
                m.setVelocity(new Vector(0,0,0));
            }};
            hold.runTaskTimer(plugin,0L,1L);
        }
    }
    public boolean launchGravityRocks(Player p){
        UUID id=p.getUniqueId();
        List<BlockDisplay> rocks=gravityRocks.remove(id);
        if(rocks==null||rocks.isEmpty())return false;
        Integer task=gravityOrbitTasks.remove(id);
        if(task!=null)Bukkit.getScheduler().cancelTask(task);
        Vector direction=p.getEyeLocation().getDirection().normalize();
        for(BlockDisplay display:rocks){
            if(!display.isValid())continue;
            BlockData data=display.getBlock();
            Location launch=display.getLocation();
            display.remove();
            FallingBlock projectile=p.getWorld().spawnFallingBlock(launch,data);
            projectile.setDropItem(false);projectile.setHurtEntities(true);
            projectile.setDamagePerBlock(1.0f);projectile.setMaxDamage(2);
            projectile.setVelocity(direction.clone().multiply(1.35).add(new Vector(0,.12,0)));
            Bukkit.getScheduler().runTaskLater(plugin,()->{if(projectile.isValid())projectile.remove();},80);
        }
        p.getWorld().playSound(p.getLocation(),Sound.ENTITY_ARROW_SHOOT,1f,.7f);
        return true;
    }

    private boolean execute(Player p,RelicType t,int slot){
        World w=p.getWorld(); Location origin=p.getLocation(); Location eye=p.getEyeLocation();
        switch(t){
            case VOID -> {
                if(slot==0){
                    Vector dir=eye.getDirection().normalize(); Location dest=origin.clone();
                    for(int i=1;i<=15;i++){Location test=origin.clone().add(dir.clone().multiply(i));if(!test.getBlock().isPassable()||!test.clone().add(0,1,0).getBlock().isPassable())break;dest=test;}
                    if(dest.distanceSquared(origin)<1)return false;p.teleport(dest);p.setFallDistance(0);p.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY,100,0,false,false,true));particles(origin,Particle.PORTAL,45,.7);particles(dest,Particle.REVERSE_PORTAL,45,.7);
                }else{
                    Block b=p.getTargetBlockExact(20);if(b==null)return false;Location c=b.getLocation().add(.5,.5,.5);
                    w.playSound(c,Sound.BLOCK_PORTAL_AMBIENT,1,.5f);new BukkitRunnable(){int ticks=0;public void run(){if(ticks++>=200){cancel();return;}w.spawnParticle(Particle.REVERSE_PORTAL,c,30,1,1,1,.08);for(LivingEntity e:around(c,6,p)){Vector v=c.toVector().subtract(e.getLocation().toVector());if(v.lengthSquared()>0)e.setVelocity(v.normalize().multiply(.65));}}}.runTaskTimer(plugin,0,1);
                }
            }
            case STORM -> {
                if(slot==0){Block b=p.getTargetBlockExact(30);if(b==null)return false;Location c=b.getLocation().add(.5,0,.5);for(int i=0;i<5;i++){double a=Math.PI*2*i/5;Location strike=c.clone().add(Math.cos(a)*1.8,0,Math.sin(a)*1.8);w.strikeLightningEffect(strike);for(LivingEntity e:around(strike,1.6,p))e.damage(8,p);}particles(c,Particle.ELECTRIC_SPARK,90,2); }
                else{
                    Vector forward=eye.getDirection().normalize();Location start=origin.clone();List<Location> trail=new ArrayList<>();
                    for(int i=1;i<=15;i++){double f=i/15.0;Location point=start.clone().add(forward.clone().multiply(i)).add(0,Math.sin(f*Math.PI)*4,0);trail.add(point);p.getWorld().spawnParticle(Particle.ELECTRIC_SPARK,point,12,.35,.35,.35,.02);}
                    Location end=trail.get(trail.size()-1);p.teleport(end);p.setFallDistance(0);
                    new BukkitRunnable(){int age=0;Set<UUID> stunned=new HashSet<>();public void run(){if(age++>=400){cancel();return;}for(Location point:trail){w.spawnParticle(Particle.ELECTRIC_SPARK,point,2,.25,.25,.25,0);for(LivingEntity e:around(point,1,p))if(stunned.add(e.getUniqueId())){e.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,60,10));e.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST,60,250));}}}}.runTaskTimer(plugin,0,1);
                }
            }
            case BLOOD -> {
                if(slot==0){bloodDrainEnds.put(p.getUniqueId(),System.currentTimeMillis()+10000);p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH,200,0));p.sendMessage(ChatColor.RED+"Blood Drain actif : chaque 4 coups te rend 1 cœur pendant 10 secondes.");}
                else{
                    LivingEntity e=target(p,25);if(e==null)return false;
                    Attribute maxHealthAttribute=Attribute.MAX_HEALTH;
                    var maxHealth=e.getAttribute(maxHealthAttribute);if(maxHealth==null)return false;
                    UUID targetId=e.getUniqueId();
                    bloodOriginalMax.putIfAbsent(targetId,maxHealth.getBaseValue());
                    double cap=e.getHealth();
                    long end=System.currentTimeMillis()+5000;
                    bloodCaps.put(targetId,cap);bloodCapEnds.put(targetId,end);
                    maxHealth.setBaseValue(Math.max(1.0,Math.min(maxHealth.getBaseValue(),cap)));
                    e.setHealth(Math.min(e.getHealth(),maxHealth.getValue()));
                    Bukkit.getScheduler().runTaskLater(plugin,()->{
                        Long activeEnd=bloodCapEnds.get(targetId);
                        if(activeEnd==null||System.currentTimeMillis()<activeEnd)return;
                        var current=e.getAttribute(Attribute.MAX_HEALTH);
                        Double original=bloodOriginalMax.remove(targetId);
                        if(current!=null&&original!=null)current.setBaseValue(original);
                        bloodCaps.remove(targetId);bloodCapEnds.remove(targetId);
                    },100L);
                    particles(e.getLocation(),Particle.DAMAGE_INDICATOR,30,.5);
                    e.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING,100,0));
                }
            }
            case GRAVITY -> {
                if(slot==0){
                    if(gravityRocks.containsKey(p.getUniqueId()))return false;
                    Block b=p.getTargetBlockExact(20);if(b==null)return false;List<Block> blocks=new ArrayList<>();
                    for(int x=-2;x<=2&&blocks.size()<3;x++)for(int y=-1;y<=2&&blocks.size()<3;y++)for(int z=-2;z<=2&&blocks.size()<3;z++){Block q=b.getRelative(x,y,z);if(q.getType()!=Material.AIR&&q.getType()!=Material.BEDROCK&&!q.isLiquid())blocks.add(q);}
                    if(blocks.isEmpty())return false;
                    List<BlockDisplay> displays=new ArrayList<>();
                    for(Block q:blocks){BlockData data=q.getBlockData().clone();q.setType(Material.AIR);BlockDisplay display=w.spawn(origin.clone().add(0,1,0),BlockDisplay.class,d->{d.setBlock(data);d.setPersistent(false);d.setTransformation(new Transformation(new Vector3f(),new Quaternionf(),new Vector3f(.4f,.4f,.4f),new Quaternionf()));});displays.add(display);}
                    UUID id=p.getUniqueId();gravityRocks.put(id,displays);
                    int task=Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin,new Runnable(){int tick=0;public void run(){
                        List<BlockDisplay> active=gravityRocks.get(id);Player owner=Bukkit.getPlayer(id);
                        if(active==null||owner==null||!owner.isOnline()){if(active!=null)active.forEach(Entity::remove);gravityRocks.remove(id);Integer running=gravityOrbitTasks.remove(id);if(running!=null)Bukkit.getScheduler().cancelTask(running);return;}
                        tick++;Location center=owner.getLocation().add(0,1.1,0);
                        for(int i=0;i<active.size();i++){double angle=tick*.12+i*Math.PI*2/active.size();Location at=center.clone().add(Math.cos(angle)*1.15,Math.sin(angle*.7)*.25,Math.sin(angle)*1.15);active.get(i).teleport(at);}
                    }},0L,1L);
                    gravityOrbitTasks.put(id,task);p.sendMessage(ChatColor.DARK_PURPLE+"Gravity rocks ready — left-click to launch them.");particles(origin,Particle.CLOUD,25,1);
                }else{
                    LivingEntity e=target(p,25);if(e==null)return false;
                    Location yankFrom=e.getLocation().clone();
                    Vector facing=p.getLocation().getDirection().setY(0);
                    if(facing.lengthSquared()<0.001)facing=new Vector(0,0,1);
                    facing.normalize();
                    Location yankTo=p.getLocation().clone().add(facing.multiply(2.2));
                    yankTo.setYaw(e.getLocation().getYaw());
                    yankTo.setPitch(e.getLocation().getPitch());
                    if(!yankTo.getBlock().isPassable()||!yankTo.clone().add(0,1,0).getBlock().isPassable()){
                        yankTo=p.getLocation().clone().add(0,0.2,0);
                        if(!yankTo.getBlock().isPassable()||!yankTo.clone().add(0,1,0).getBlock().isPassable())return false;
                    }
                    w.spawnParticle(Particle.REVERSE_PORTAL,yankFrom.add(0,.9,0),35,.45,.65,.45,.08);
                    if(!e.teleport(yankTo))return false;
                    e.setVelocity(new Vector(0,0,0));
                    e.setFallDistance(0);
                    w.spawnParticle(Particle.REVERSE_PORTAL,yankTo.clone().add(0,.9,0),45,.5,.7,.5,.1);
                    w.spawnParticle(Particle.SOUL,yankTo.clone().add(0,.9,0),16,.25,.4,.25,.04);
                    w.playSound(yankTo,Sound.ENTITY_ENDERMAN_TELEPORT,1f,.65f);
                }
            }
            case PHANTOM -> {
                if(slot==0){p.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY,400,0,false,false,true));particles(origin,Particle.SMOKE,50,.8);}
                else{
                    Block targetBlock=p.getTargetBlockExact(20);
                    if(targetBlock==null)return false;
                    Location destination=targetBlock.getLocation().add(.5,1.05,.5);
                    if(!destination.getBlock().isPassable()||!destination.clone().add(0,1,0).getBlock().isPassable())return false;
                    Location departure=p.getLocation().clone();
                    w.spawnParticle(Particle.REVERSE_PORTAL,departure.add(0,1,0),55,.55,.8,.55,.08);
                    w.playSound(departure,Sound.ENTITY_ENDERMAN_TELEPORT,1f,.75f);
                    destination.setYaw(p.getLocation().getYaw());
                    destination.setPitch(p.getLocation().getPitch());
                    if(!p.teleport(destination))return false;
                    p.setFallDistance(0);
                    w.spawnParticle(Particle.REVERSE_PORTAL,destination.clone().add(0,1,0),65,.65,.9,.65,.1);
                    w.spawnParticle(Particle.SOUL,destination.clone().add(0,1,0),24,.35,.55,.35,.04);
                    w.playSound(destination,Sound.ENTITY_ENDERMAN_TELEPORT,1f,1.45f);
                }
            }
            case FROST -> {
                if(slot==0){LivingEntity e=target(p,25);if(e==null)return false;freeze(e,200);particles(e.getLocation(),Particle.SNOWFLAKE,60,.8);}
                else{p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED,160,2));p.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST,160,0));particles(origin,Particle.SNOWFLAKE,80,1.5);p.getWorld().playSound(origin,Sound.BLOCK_GLASS_PLACE,1,1.8f);}
            }
            case EMBER -> {
                if(slot==0){LivingEntity e=target(p,25);if(e==null)return false;freeze(e,300);e.setFireTicks(300);for(int i=0;i<30;i++){double a=i*Math.PI/15;Location l=e.getLocation().add(Math.cos(a)*1.2,0,Math.sin(a)*1.2);w.spawnParticle(Particle.FLAME,l,5,.15,.4,.15,.01);}}
                else{Vector d=eye.getDirection().normalize();for(int i=1;i<=10;i++){Location l=origin.clone().add(d.clone().multiply(i));w.spawnParticle(Particle.FLAME,l,18,.35,.3,.35,.02);for(LivingEntity e:around(l,1,p))e.setFireTicks(60);}p.setVelocity(d.multiply(1.8).setY(Math.max(.3,d.getY()+.35)));p.setFallDistance(0);}
            }
            case ECHO -> {
                if(slot==0){LivingEntity e=target(p,25);if(e==null)return false;e.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS,600,0));e.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,600,0));if(e instanceof Player victim)victim.sendMessage(ChatColor.DARK_GRAY+"[Echo] Silence : ton environnement sonore est perturbé.");}
                else{for(LivingEntity e:around(origin,10,p)){Vector v=e.getLocation().toVector().subtract(origin.toVector());if(v.lengthSquared()>0)e.setVelocity(v.normalize().multiply(2.3).setY(.9));}w.spawnParticle(Particle.SONIC_BOOM,origin.clone().add(0,1,0),1);w.playSound(origin,Sound.ENTITY_WARDEN_SONIC_BOOM,1,1);}
            }
            case AEGIS -> {
                if(slot==0){p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE,100,4,true,true));p.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION,100,4));particles(origin,Particle.END_ROD,80,1.2);}
                else{LivingEntity e=target(p,25);if(e==null)return false;Vector base=e.getLocation().toVector().subtract(origin.toVector()).normalize();for(int i=0;i<6;i++){Vector d=base.clone().rotateAroundY((i-2.5)*.12);Arrow a=w.spawnArrow(eye,d,2.2f,1f);a.setShooter(p);a.setDamage(1.333);a.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);}}
            }
            case NATURE -> {
                if(slot==0){LivingEntity e=target(p,25);if(e==null)return false;freeze(e,200);e.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING,200,0));for(int i=0;i<24;i++){double a=i*Math.PI/12;w.spawnParticle(Particle.COMPOSTER,e.getLocation().add(Math.cos(a),0,Math.sin(a)),4,.1,.4,.1,.01);}}
                else{p.setHealth(p.getMaxHealth());p.setFoodLevel(20);p.setSaturation(20);particles(origin,Particle.HAPPY_VILLAGER,80,1);}
            }
            case TIME -> {
                if(slot==0){for(LivingEntity e:around(origin,100,p))freeze(e,160);particles(origin,Particle.REVERSE_PORTAL,120,4);p.sendMessage(ChatColor.GOLD+"Time Stop : le temps est figé autour de toi (les blocs et redstone continuent).");}
                else{Vector d=eye.getDirection().normalize();p.setVelocity(d.multiply(2.0).setY(Math.max(.5,d.getY()+.5)));p.setFallDistance(0);Location c=origin.clone().add(d.multiply(5));Bukkit.getScheduler().runTaskLater(plugin,()->{for(LivingEntity e:around(p.getLocation(),30,p))freeze(e,100);particles(p.getLocation(),Particle.REVERSE_PORTAL,100,3);},8);}
            }
        }
        w.playSound(p.getLocation(),Sound.ENTITY_ENDERMAN_TELEPORT,.7f,1.2f);return true;
    }

    @EventHandler(ignoreCancelled=true) public void onBloodHit(EntityDamageByEntityEvent e){
        if(!(e.getDamager() instanceof Player p)||plugin.relicType(p.getInventory().getItemInOffHand())!=RelicType.BLOOD)return;
        Long active=bloodDrainEnds.get(p.getUniqueId());if(active==null||System.currentTimeMillis()>active)return;
        int n=bloodHits.merge(p.getUniqueId(),1,Integer::sum);if(n>=4){bloodHits.put(p.getUniqueId(),0);p.setHealth(Math.min(p.getMaxHealth(),p.getHealth()+2));p.getWorld().spawnParticle(Particle.HEART,p.getLocation().add(0,1,0),5,.3,.3,.3);}
    }
    @EventHandler(ignoreCancelled=true) public void onBloodRegen(EntityRegainHealthEvent e){
        UUID id=e.getEntity().getUniqueId();Long until=bloodCapEnds.get(id);Double cap=bloodCaps.get(id);
        if(until==null||cap==null)return;if(System.currentTimeMillis()>until){bloodCapEnds.remove(id);bloodCaps.remove(id);return;}
        if(!(e.getEntity() instanceof LivingEntity living))return;
        if(living.getHealth()+e.getAmount()>cap)e.setAmount(Math.max(0,cap-living.getHealth()));
    }
    @EventHandler public void onMove(PlayerMoveEvent e){
        UUID id=e.getPlayer().getUniqueId();
        Long freezeUntil=playerFreezeEnds.get(id);
        if(freezeUntil!=null){
            if(System.currentTimeMillis()<=freezeUntil){
                Location from=e.getFrom(),to=e.getTo();
                if(to!=null&&(from.getX()!=to.getX()||from.getY()!=to.getY()||from.getZ()!=to.getZ())){
                    e.setTo(new Location(from.getWorld(),from.getX(),from.getY(),from.getZ(),to.getYaw(),to.getPitch()));
                }
                e.getPlayer().setVelocity(new Vector(0,0,0));
            }else playerFreezeEnds.remove(id);
        }
        Long until=bloodCapEnds.get(id);
        if(until!=null&&System.currentTimeMillis()>until){
            bloodCapEnds.remove(id);bloodCaps.remove(id);
            Double original=bloodOriginalMax.remove(id);
            var attribute=e.getPlayer().getAttribute(Attribute.MAX_HEALTH);
            if(original!=null&&attribute!=null)attribute.setBaseValue(original);
        }
    }
}
