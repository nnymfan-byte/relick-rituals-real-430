package com.relicsrituals.paper;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.Material;
import org.bukkit.Bukkit;
import org.bukkit.util.EulerAngle;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

/**
 * Short, ability-specific cast animations for all 22 relic abilities.
 * Visual only: the player is never locked, and the sequence lasts 16 ticks.
 */
public final class RelicCastAnimations {
    private RelicCastAnimations() {}

    public static void play(JavaPlugin plugin, Player player, RelicType type, int slot) {
        if (type == RelicType.TIME && slot == 0) {
            playTimeStopClock(plugin, player);
            return;
        }
        final World world = player.getWorld();
        final Location start = player.getLocation().clone().add(0, 1.0, 0);
        Vector flat = player.getLocation().getDirection().setY(0).normalize();
        if (flat.lengthSquared() < 0.001) flat = new Vector(0, 0, 1);
        final Vector forward = flat;
        final Vector side = new Vector(-forward.getZ(), 0, forward.getX());

        world.playSound(player.getLocation(), org.bukkit.Sound.ENTITY_ENDERMAN_TELEPORT, .55f, slot == 0 ? 1.35f : .85f);
        play3DAbilityModel(plugin, player, type, slot);

        new BukkitRunnable() {
            int tick = 0;

            @Override public void run() {
                if (!player.isOnline() || !player.isValid() || player.getWorld() != world || tick >= 16) {
                    cancel();
                    return;
                }
                Location c = player.getLocation().clone().add(0, 1.0, 0);
                Location front = c.clone().add(forward.clone().multiply(1.15));
                double p = tick / 15.0;
                double pulse = .35 + Math.sin(p * Math.PI) * .9;
                double spin = tick * .48;

                switch (type) {
                    case VOID -> {
                        if (slot == 0) { // Void Dash: portal opens, then a sharp forward streak.
                            verticalRing(world, c, .65 + p * .25, spin, Particle.REVERSE_PORTAL);
                            line(world, c, forward, tick * .22, 1.8, Particle.PORTAL, 3);
                            if (tick % 3 == 0) world.spawnParticle(Particle.REVERSE_PORTAL, c, 7, .25, .4, .25, .05);
                        } else { // Black Hole: a rotating singularity grows in front of the caster.
                            ring(world, front, .25 + p * 1.25, 30, spin, Particle.REVERSE_PORTAL);
                            spiral(world, front, spin, Particle.PORTAL, 5, .9);
                            if (tick % 4 == 0) world.spawnParticle(Particle.SMOKE, front, 5, .2, .2, .2, -.03);
                        }
                    }
                    case STORM -> {
                        if (slot == 0) { // Lightning Strike: charged target marker and descending sparks.
                            ring(world, front, .35 + pulse, 24, -spin, Particle.ELECTRIC_SPARK);
                            world.spawnParticle(Particle.ELECTRIC_SPARK, front.clone().add(0, 1.8 - p * 1.5, 0), 9, .22, .12, .22, .08);
                            if (tick % 5 == 0) world.spawnParticle(Particle.CRIT, front, 8, .35, .15, .35, .12);
                        } else { // Static Dash: zig-zag electrical trail.
                            line(world, c, forward, 1.0, 2.2, Particle.ELECTRIC_SPARK, 4);
                            world.spawnParticle(Particle.ELECTRIC_SPARK, c, 8, .45, .45, .45, .04);
                            if (tick % 3 == 0) world.spawnParticle(Particle.CRIT, c.clone().add(forward.clone().multiply(1.3)), 5, .12, .12, .12, .1);
                        }
                    }
                    case BLOOD -> {
                        if (slot == 0) { // Blood Drain: crimson-looking heart/damage orbit.
                            ring(world, c, .55 + pulse * .45, 22, spin, Particle.DAMAGE_INDICATOR);
                            if (tick % 3 == 0) world.spawnParticle(Particle.HEART, c.clone().add(0, .65, 0), 2, .22, .2, .22, 0);
                        } else { // Heart Lock: tightening ring aimed at the target.
                            ring(world, front, 1.35 - p * .85, 26, -spin, Particle.DAMAGE_INDICATOR);
                            if (tick % 4 == 0) world.spawnParticle(Particle.HEART, front, 3, .2, .25, .2, 0);
                        }
                    }
                    case GRAVITY -> {
                        if (slot == 0) { // Rock Throw: orbiting lift animation around the real BlockDisplays.
                            ring(world, c, 1.0, 18, spin, Particle.END_ROD);
                            spiral(world, c, -spin, Particle.CLOUD, 3, .65);
                            if (tick % 4 == 0) world.spawnParticle(Particle.CRIT, c, 5, .45, .35, .45, .02);
                        } else { // Gravity Grapple: a pulling beam.
                            line(world, front, forward.clone().multiply(-1), 1.7, 1.8, Particle.PORTAL, 4);
                            ring(world, front, .35 + pulse * .35, 18, spin, Particle.REVERSE_PORTAL);
                        }
                    }
                    case PHANTOM -> {
                        if (slot == 0) { // Vanish: inward smoke collapse.
                            ring(world, c, 1.5 - p * 1.25, 22, spin, Particle.SMOKE);
                            spiral(world, c, -spin, Particle.SOUL, 3, .85);
                        } else { // Equipped decoys that mirror the caster briefly.
                            if (tick == 0) spawnPhantomClones(plugin, player, world);
                            ring(world, c, 1.8 + Math.sin(p * Math.PI) * .35, 36, spin, Particle.REVERSE_PORTAL);
                            if (tick % 3 == 0) {
                                world.spawnParticle(Particle.SOUL, c, 12, .8, .65, .8, .035);
                                world.spawnParticle(Particle.SMOKE, c, 8, .65, .45, .65, .025);
                            }
                        }
                    }
                    case FROST -> {
                        if (slot == 0) { // Absolute Freeze: icy target lock.
                            ring(world, front, .35 + p * .95, 26, spin, Particle.SNOWFLAKE);
                            world.spawnParticle(Particle.SNOWFLAKE, front, 8, .3, .45, .3, .02);
                            if (tick % 4 == 0) world.spawnParticle(Particle.CLOUD, front, 3, .25, .15, .25, 0);
                        } else { // Ice Skating: low, fast ice trail.
                            ring(world, c.clone().subtract(0, .72, 0), .65 + pulse * .35, 20, -spin, Particle.SNOWFLAKE);
                            line(world, c.clone().subtract(0, .55, 0), forward.clone().multiply(-1), 1.4, 1.4, Particle.CLOUD, 2);
                        }
                    }
                    case EMBER -> {
                        if (slot == 0) { // Flame Prison: fiery cage rises around the target direction.
                            ring(world, front, 1.0, 20, spin, Particle.FLAME);
                            verticalRing(world, front, .8, -spin, Particle.SMALL_FLAME);
                            if (tick % 3 == 0) world.spawnParticle(Particle.LAVA, front, 2, .25, .35, .25, 0);
                        } else { // Flame Dash: forward stream of fire.
                            line(world, c, forward, 2.0, 2.1, Particle.FLAME, 4);
                            world.spawnParticle(Particle.SMALL_FLAME, c, 7, .35, .35, .35, .02);
                        }
                    }
                    case ECHO -> {
                        if (slot == 0) { // Sound Silence: muted-looking inward sonic rings.
                            ring(world, front, 1.5 - p * .95, 28, spin, Particle.SCULK_SOUL);
                            if (tick % 5 == 0) world.spawnParticle(Particle.NOTE, front, 5, .25, .25, .25, 0);
                        } else { // Sonic Blast: expanding shockwave.
                            ring(world, c, .25 + p * 2.0, 32, -spin, Particle.SONIC_BOOM);
                            if (tick == 8) world.spawnParticle(Particle.SONIC_BOOM, front, 1);
                        }
                    }
                    case AEGIS -> {
                        if (slot == 0) { // Divine Shield: two rotating protective rings.
                            ring(world, c, .9, 26, spin, Particle.END_ROD);
                            verticalRing(world, c, .8, -spin, Particle.TOTEM_OF_UNDYING);
                            if (tick % 4 == 0) world.spawnParticle(Particle.FIREWORK, c, 5, .35, .45, .35, .02);
                        } else { // Sword Rain: six bright points form overhead.
                            for (int i = 0; i < 6; i++) {
                                double a = i * Math.PI / 3 + spin * .2;
                                Location sword = front.clone().add(Math.cos(a) * .8, 1.5 - p * .5, Math.sin(a) * .8);
                                world.spawnParticle(Particle.END_ROD, sword, 3, .04, .12, .04, .01);
                            }
                        }
                    }
                    case NATURE -> {
                        if (slot == 0) { // Nature Prison: roots spiral upward at the target.
                            spiral(world, front, spin, Particle.COMPOSTER, 6, 1.1);
                            ring(world, front, .7 + pulse * .35, 22, -spin, Particle.HAPPY_VILLAGER);
                        } else { // Nature's Blessing: blooming ring and rising leaves.
                            ring(world, c, .3 + p * 1.35, 26, spin, Particle.HAPPY_VILLAGER);
                            world.spawnParticle(Particle.CHERRY_LEAVES, c, 7, .4, .6, .4, .02);
                            if (tick % 4 == 0) world.spawnParticle(Particle.HEART, c, 2, .3, .45, .3, 0);
                        }
                    }
                    case TIME -> {
                        if (slot == 0) { // Monumental clock face: 100-block radius matches Time Stop range.
                            if (tick == 0) world.playSound(player.getLocation(), org.bukkit.Sound.BLOCK_BEACON_ACTIVATE, 1.6f, .55f);
                            giantClock(world, player.getLocation().clone().add(0, 42, 0), forward, tick);
                            if (tick % 3 == 0) {
                                world.spawnParticle(Particle.REVERSE_PORTAL, c, 18, 1.2, 1.0, 1.2, .025);
                                world.spawnParticle(Particle.END_ROD, c, 8, .7, .8, .7, .015);
                            }
                        } else { // Time Crash: compressed ring, then a burst at the dash direction.
                            ring(world, front, 1.5 - p * .9, 28, -spin, Particle.ENCHANT);
                            if (tick > 9) world.spawnParticle(Particle.REVERSE_PORTAL, front, 9, .5, .35, .5, .04);
                        }
                    }
                }
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    /**
     * A real, client-rendered clock made from BlockDisplay entities.
     * It stays visible for the full 8-second Time Stop, then collapses.
     */
    private static void playTimeStopClock(JavaPlugin plugin, Player player) {
        final World world = player.getWorld();
        final Vector forward = player.getLocation().getDirection().setY(0).normalize();
        if (forward.lengthSquared() < .001) forward.setZ(1);
        final Vector right = new Vector(-forward.getZ(), 0, forward.getX());
        final Location center = player.getLocation().clone().add(forward.clone().multiply(10)).add(0, 10, 0);
        final java.util.List<BlockDisplay> all = new java.util.ArrayList<>();
        final java.util.List<BlockDisplay> minuteHand = new java.util.ArrayList<>();
        final java.util.List<BlockDisplay> hourHand = new java.util.ArrayList<>();
        final double radius = 28.0;

        // Main clock ring: actual glowing block geometry, not distant particles.
        for (int i = 0; i < 48; i++) {
            double a = Math.PI * 2 * i / 48.0;
            Location at = center.clone().add(right.clone().multiply(Math.cos(a) * radius))
                    .add(0, Math.sin(a) * radius, 0);
            all.add(clockBlock(world, at, i % 4 == 0 ? Material.GOLD_BLOCK : Material.AMETHYST_BLOCK,
                    i % 4 == 0 ? .85f : .48f));
        }
        // Twelve raised hour marks.
        for (int i = 0; i < 12; i++) {
            double a = Math.PI * 2 * i / 12.0;
            Location at = center.clone().add(right.clone().multiply(Math.cos(a) * (radius - 2.0)))
                    .add(0, Math.sin(a) * (radius - 2.0), 0);
            all.add(clockBlock(world, at, Material.CRYING_OBSIDIAN, .9f));
        }
        for (int i = 0; i < 8; i++) {
            minuteHand.add(clockBlock(world, center, Material.SEA_LANTERN, .55f));
        }
        for (int i = 0; i < 5; i++) {
            hourHand.add(clockBlock(world, center, Material.GOLD_BLOCK, .8f));
        }

        world.playSound(player.getLocation(), org.bukkit.Sound.BLOCK_BEACON_ACTIVATE, 1.5f, .55f);
        world.playSound(player.getLocation(), org.bukkit.Sound.BLOCK_END_PORTAL_SPAWN, .8f, .7f);

        new BukkitRunnable() {
            int age = 0;
            @Override public void run() {
                if (!player.isOnline() || player.getWorld() != world || age >= 160) {
                    all.forEach(d -> { if (d.isValid()) d.remove(); });
                    minuteHand.forEach(d -> { if (d.isValid()) d.remove(); });
                    hourHand.forEach(d -> { if (d.isValid()) d.remove(); });
                    if (player.isOnline() && player.getWorld() == world) {
                        world.spawnParticle(Particle.FLASH, center, 2);
                        world.spawnParticle(Particle.REVERSE_PORTAL, center, 90, 4, 4, 4, .08);
                        world.playSound(center, org.bukkit.Sound.BLOCK_BEACON_DEACTIVATE, 1.2f, .65f);
                    }
                    cancel();
                    return;
                }
                // The hands spin during the opening, then lock when time is frozen.
                double sweep = age < 20 ? age * .32 : 20 * .32;
                placeClockHand(minuteHand, center, right, sweep, radius - 3.2);
                placeClockHand(hourHand, center, right, -sweep * .21 + Math.PI / 2, radius * .58);
                if (age < 20 && age % 2 == 0) {
                    world.spawnParticle(Particle.END_ROD, center, 18, 2.5, 2.5, 2.5, .025);
                }
                if (age % 20 == 0) world.playSound(center, org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_CHIME, .45f, .55f + age / 320f);
                age++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }


    /**
     * Builds a short-lived, client-rendered voxel sculpture for every non-Time-Stop cast.
     * The pieces are real BlockDisplay entities, animated in 3D and always cleaned up.
     */
    private static void play3DAbilityModel(JavaPlugin plugin, Player player, RelicType type, int slot) {
        final World world = player.getWorld();
        Vector direction = player.getLocation().getDirection().setY(0).normalize();
        if (direction.lengthSquared() < 0.001) direction = new Vector(0, 0, 1);
        final Vector forward = direction;
        final Vector right = new Vector(-forward.getZ(), 0, forward.getX());
        final Location origin = player.getLocation().clone().add(forward.clone().multiply(slot == 0 ? 2.4 : 3.2)).add(0, 1.0, 0);
        final java.util.List<BlockDisplay> displays = new java.util.ArrayList<>();
        final java.util.List<Vector> offsets = new java.util.ArrayList<>();
        Material primary;
        Material secondary;
        switch (type) {
            case VOID -> { primary = Material.OBSIDIAN; secondary = Material.CRYING_OBSIDIAN; }
            case STORM -> { primary = Material.LIGHTNING_ROD; secondary = Material.COPPER_BLOCK; }
            case BLOOD -> { primary = Material.REDSTONE_BLOCK; secondary = Material.NETHER_WART_BLOCK; }
            case GRAVITY -> { primary = Material.DEEPSLATE; secondary = Material.POLISHED_BLACKSTONE; }
            case PHANTOM -> { primary = Material.AMETHYST_BLOCK; secondary = Material.PURPUR_BLOCK; }
            case FROST -> { primary = Material.PACKED_ICE; secondary = Material.BLUE_ICE; }
            case EMBER -> { primary = Material.MAGMA_BLOCK; secondary = Material.NETHER_BRICKS; }
            case ECHO -> { primary = Material.SCULK; secondary = Material.CYAN_STAINED_GLASS; }
            case AEGIS -> { primary = Material.GOLD_BLOCK; secondary = Material.QUARTZ_BLOCK; }
            case NATURE -> { primary = Material.MOSS_BLOCK; secondary = Material.MANGROVE_ROOTS; }
            default -> { primary = Material.GOLD_BLOCK; secondary = Material.AMETHYST_BLOCK; }
        }

        // Every ability gets its own silhouette, not a shared particle ring.
        if (type == RelicType.VOID && slot == 1) {
            addRingOffsets(offsets, 22, 1.35, 0.0);
            addRingOffsets(offsets, 16, .72, .35);
            for (int i=0;i<8;i++) offsets.add(new Vector(Math.cos(i*Math.PI/4)*.38, (i-3.5)*.18, Math.sin(i*Math.PI/4)*.38));
        } else if ((type == RelicType.EMBER || type == RelicType.FROST || type == RelicType.NATURE) && slot == 0) {
            for (int i=0;i<12;i++) {
                double a=i*Math.PI/6;
                for (int y=0;y<5;y++) offsets.add(new Vector(Math.cos(a)*1.05, y*.48-.9, Math.sin(a)*1.05));
            }
        } else if (type == RelicType.AEGIS && slot == 0) {
            addRingOffsets(offsets, 24, 1.15, 0);
            addRingOffsets(offsets, 18, .82, .65);
            for(int y=0;y<5;y++) offsets.add(new Vector(0,y*.35-0.7,0));
        } else if (type == RelicType.AEGIS && slot == 1) {
            for(int i=0;i<6;i++) {
                double x=(i-2.5)*.48;
                for(int y=0;y<5;y++) offsets.add(new Vector(x,1.7-y*.42,0));
            }
        } else if (type == RelicType.NATURE && slot == 1) {
            for(int i=0;i<9;i++) {
                double a=i*Math.PI*2/9;
                offsets.add(new Vector(Math.cos(a)*.35,0,Math.sin(a)*.35));
                offsets.add(new Vector(Math.cos(a)*.75,.55,Math.sin(a)*.75));
                offsets.add(new Vector(Math.cos(a)*1.2,1.0,Math.sin(a)*1.2));
            }
            for(int y=0;y<5;y++) offsets.add(new Vector(0,y*.42,0));
        } else if (type == RelicType.PHANTOM && slot == 1) {
            for(int i=0;i<3;i++) {
                double a=i*Math.PI*2/3;
                double x=Math.cos(a)*1.15, z=Math.sin(a)*1.15;
                for(int y=0;y<4;y++) offsets.add(new Vector(x,y*.42-.65,z));
                offsets.add(new Vector(x,.95,z));
                offsets.add(new Vector(x+.25,.15,z));
                offsets.add(new Vector(x-.25,.15,z));
            }
        } else if (type == RelicType.BLOOD) {
            for(int y=0;y<5;y++) {
                double width=(y==0||y==4)?.28:.68;
                for(int x=-2;x<=2;x++) for(int z=-1;z<=1;z++)
                    if(Math.abs(x)*.28<=width && (y!=4 || Math.abs(x)<2))
                        offsets.add(new Vector(x*.28,y*.32-.55,z*.28));
            }
            addRingOffsets(offsets, 16, 1.0, .1);
        } else if (type == RelicType.GRAVITY) {
            for(int i=0;i<7;i++) {
                double a=i*Math.PI*2/7;
                offsets.add(new Vector(Math.cos(a)*1.35,Math.sin(a*2)*.45,Math.sin(a)*1.35));
            }
            offsets.add(new Vector(0,0,0));
        } else if (type == RelicType.STORM) {
            for(int y=0;y<7;y++) {
                double x=(y%2==0?-.22:.22);
                offsets.add(new Vector(x,y*.42-.9,0));
                offsets.add(new Vector(-x,y*.42-.9,.22));
            }
            addRingOffsets(offsets, 18, 1.0, .25);
        } else if (type == RelicType.ECHO) {
            addRingOffsets(offsets, 20, .65, -.55);
            addRingOffsets(offsets, 24, 1.15, 0);
            addRingOffsets(offsets, 28, 1.65, .55);
        } else if (type == RelicType.TIME) {
            addRingOffsets(offsets, 24, 1.4, 0);
            for(int y=0;y<6;y++) offsets.add(new Vector(0,y*.32-.8,0));
        } else {
            addRingOffsets(offsets, 20, .85, 0);
            for(int i=0;i<8;i++) offsets.add(new Vector(Math.cos(i*Math.PI/4)*.55,Math.sin(i*Math.PI/4)*.55,0));
        }

        for (int i=0;i<offsets.size();i++) {
            Vector v=offsets.get(i);
            Location at=origin.clone().add(right.clone().multiply(v.getX())).add(v.getY(),0,0)
                    .add(forward.clone().multiply(v.getZ()));
            Material block=(i%4==0)?secondary:primary;
            float scale=(type==RelicType.STORM && block==Material.LIGHTNING_ROD)?.38f:.42f;
            displays.add(world.spawn(at, BlockDisplay.class, d -> {
                d.setBlock(block.createBlockData());
                d.setTransformation(new Transformation(new Vector3f(-scale/2f,-scale/2f,-scale/2f),
                        new Quaternionf(),new Vector3f(scale,scale,scale),new Quaternionf()));
                d.setPersistent(false); d.setInvulnerable(true); d.setGravity(false); d.setShadowRadius(0);
                d.setViewRange(1.2f);
            }));
        }

        new BukkitRunnable() {
            int age=0;
            @Override public void run() {
                if (!player.isOnline() || player.getWorld()!=world || age>=52) {
                    displays.forEach(d->{if(d.isValid()) d.remove();});
                    cancel(); return;
                }
                double growth=Math.min(1.0,(age+1)/10.0);
                double rotation=(type==RelicType.PHANTOM?-.035:.045)*age;
                for(int i=0;i<displays.size();i++) {
                    BlockDisplay d=displays.get(i);
                    if(!d.isValid()) continue;
                    Vector v=offsets.get(i).clone().multiply(growth);
                    double x=v.getX()*Math.cos(rotation)-v.getZ()*Math.sin(rotation);
                    double z=v.getX()*Math.sin(rotation)+v.getZ()*Math.cos(rotation);
                    Location at=origin.clone().add(right.clone().multiply(x)).add(v.getY(),0,0)
                            .add(forward.clone().multiply(z));
                    if(age<12) at.add(0,-(12-age)*.045,0);
                    d.teleport(at);
                }
                if(age==10) world.playSound(origin,org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_RESONATE,.8f,1.2f);
                if(age%5==0) world.spawnParticle(type==RelicType.FROST?Particle.SNOWFLAKE:
                        type==RelicType.EMBER?Particle.FLAME:type==RelicType.STORM?Particle.ELECTRIC_SPARK:
                        type==RelicType.NATURE?Particle.HAPPY_VILLAGER:Particle.END_ROD,origin,8,.5,.6,.5,.015);
                age++;
            }
        }.runTaskTimer(plugin,0L,1L);
    }

    private static void addRingOffsets(java.util.List<Vector> offsets, int points, double radius, double y) {
        for(int i=0;i<points;i++) {
            double a=Math.PI*2*i/points;
            offsets.add(new Vector(Math.cos(a)*radius,y,Math.sin(a)*radius));
        }
    }

    private static BlockDisplay clockBlock(World world, Location at, Material material, float scale) {
        return world.spawn(at, BlockDisplay.class, display -> {
            display.setBlock(material.createBlockData());
            display.setTransformation(new Transformation(
                    new Vector3f(-scale / 2f, -scale / 2f, -scale / 2f),
                    new Quaternionf(), new Vector3f(scale, scale, scale), new Quaternionf()));
            display.setPersistent(false);
            display.setInvulnerable(true);
            display.setGravity(false);
            display.setShadowRadius(0);
            display.setViewRange(1.5f);
        });
    }

    private static void placeClockHand(java.util.List<BlockDisplay> hand, Location center, Vector right,
                                       double angle, double length) {
        Vector direction = right.clone().multiply(Math.cos(angle)).add(new Vector(0, Math.sin(angle), 0));
        for (int i = 0; i < hand.size(); i++) {
            double fraction = (i + 1.0) / hand.size();
            hand.get(i).teleport(center.clone().add(direction.clone().multiply(length * fraction)));
        }
    }

    private static void spawnPhantomClones(JavaPlugin plugin, Player player, World world) {
        java.util.List<ArmorStand> clones = new java.util.ArrayList<>();
        for (int i = 0; i < 3; i++) {
            ArmorStand clone = world.spawn(player.getLocation(), ArmorStand.class, stand -> {
                stand.setArms(true); stand.setBasePlate(false); stand.setGravity(false);
                stand.setInvulnerable(true); stand.setSilent(true); stand.setCollidable(false);
                stand.setCanPickupItems(false); stand.setPersistent(false);
            });
            EntityEquipment equipment = clone.getEquipment();
            if (equipment != null) {
                equipment.setArmorContents(player.getInventory().getArmorContents());
                equipment.setItemInMainHand(player.getInventory().getItemInMainHand().clone());
                equipment.setItemInOffHand(player.getInventory().getItemInOffHand().clone());
                ItemStack head = new ItemStack(Material.PLAYER_HEAD);
                SkullMeta skull = (SkullMeta) head.getItemMeta();
                skull.setOwningPlayer(Bukkit.getOfflinePlayer(player.getUniqueId()));
                head.setItemMeta(skull); equipment.setHelmet(head);
            }
            clones.add(clone);
        }
        new BukkitRunnable() {
            int age = 0;
            @Override public void run() {
                if (!player.isOnline() || player.getWorld() != world || age++ >= 100) {
                    clones.forEach(clone -> { if (clone.isValid()) clone.remove(); });
                    cancel(); return;
                }
                if (age == 1 || age % 10 == 0) {
                    for (int i = 0; i < clones.size(); i++) {
                        ArmorStand stand = clones.get(i);
                        if (!stand.isValid()) continue;
                        Location dest = findPhantomSpot(player, i);
                        if (dest == null) continue;
                        dest.setYaw((float)(Math.random() * 360.0 - 180.0)); dest.setPitch(0);
                        world.spawnParticle(Particle.REVERSE_PORTAL, stand.getLocation().add(0,1,0), 14,.3,.55,.3,.04);
                        stand.teleport(dest);
                        world.spawnParticle(Particle.REVERSE_PORTAL, dest.clone().add(0,1,0), 18,.35,.65,.35,.05);
                        world.spawnParticle(Particle.SOUL, dest.clone().add(0,1,0), 8,.22,.45,.22,.025);
                        world.playSound(dest, org.bukkit.Sound.ENTITY_ENDERMAN_TELEPORT, .55f, 1.35f + i * .12f);
                    }
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
        world.playSound(player.getLocation(), org.bukkit.Sound.ENTITY_WITHER_SPAWN, .45f, 1.7f);
    }

    private static Location findPhantomSpot(Player player, int cloneIndex) {
        Location base = player.getLocation();
        for (int attempt = 0; attempt < 18; attempt++) {
            double angle = Math.random() * Math.PI * 2.0 + cloneIndex * 2.094;
            double radius = 4.0 + Math.random() * 16.0;
            int x = base.getBlockX() + (int)Math.round(Math.cos(angle) * radius);
            int z = base.getBlockZ() + (int)Math.round(Math.sin(angle) * radius);
            int y = base.getBlockY() + (int)Math.round(Math.random() * 6.0 - 3.0);
            for (int dy = -3; dy <= 3; dy++) {
                Location feet = new Location(base.getWorld(), x + .5, y + dy, z + .5);
                if (feet.distanceSquared(base) > 400.0) continue;
                if (feet.getBlock().isPassable() && feet.clone().add(0,1,0).getBlock().isPassable()
                        && feet.clone().subtract(0,1,0).getBlock().getType().isSolid()) return feet;
            }
        }
        return null;
    }
    private static void giantClock(World world, Location center, Vector forward, int tick) {
        Vector right = new Vector(-forward.getZ(), 0, forward.getX());
        double radius = 100.0;
        double rotation = tick < 12 ? tick * .22 : 12 * .22;
        for (int i = 0; i < 96; i++) {
            double a = Math.PI * 2 * i / 96.0;
            Vector radial = right.clone().multiply(Math.cos(a) * radius)
                    .add(new Vector(0, Math.sin(a) * radius, 0));
            world.spawnParticle(i % 8 == 0 ? Particle.END_ROD : Particle.ENCHANT, center.clone().add(radial), 1, 0, 0, 0, 0);
            if (i % 2 == 0) {
                Location inner = center.clone().add(right.clone().multiply(Math.cos(a) * 82)
                        .add(new Vector(0, Math.sin(a) * 82, 0)));
                world.spawnParticle(Particle.REVERSE_PORTAL, inner, 1, 0, 0, 0, 0);
            }
        }
        for (int i = 0; i < 12; i++) {
            double a = Math.PI * 2 * i / 12.0;
            Vector spoke = right.clone().multiply(Math.cos(a)).add(new Vector(0, Math.sin(a), 0));
            world.spawnParticle(Particle.END_ROD, center.clone().add(spoke.clone().multiply(91)), 5, .25, .25, .25, .015);
            for (int j = 1; j <= 5; j++) {
                world.spawnParticle(Particle.ENCHANT, center.clone().add(spoke.clone().multiply(72 + j * 3)), 1, 0, 0, 0, 0);
            }
        }
        double handA = rotation;
        double handB = -rotation * .37 + Math.PI / 2;
        for (int j = 1; j <= 24; j++) {
            double f = j / 24.0;
            Vector h1 = right.clone().multiply(Math.cos(handA) * radius * f).add(new Vector(0, Math.sin(handA) * radius * f, 0));
            Vector h2 = right.clone().multiply(Math.cos(handB) * radius * .62 * f).add(new Vector(0, Math.sin(handB) * radius * .62 * f, 0));
            world.spawnParticle(Particle.END_ROD, center.clone().add(h1), 1, 0, 0, 0, 0);
            world.spawnParticle(Particle.REVERSE_PORTAL, center.clone().add(h2), 1, 0, 0, 0, 0);
        }
        world.spawnParticle(Particle.FLASH, center, 1);
    }

    private static void ring(World world, Location center, double radius, int points, double phase, Particle particle) {
        for (int i = 0; i < points; i++) {
            double a = phase + Math.PI * 2 * i / points;
            Location point = center.clone().add(Math.cos(a) * radius, 0, Math.sin(a) * radius);
            world.spawnParticle(particle, point, 1, .01, .01, .01, 0);
        }
    }

    private static void verticalRing(World world, Location center, double radius, double phase, Particle particle) {
        for (int i = 0; i < 18; i++) {
            double a = phase + Math.PI * 2 * i / 18;
            Location point = center.clone().add(Math.cos(a) * radius, Math.sin(a) * radius, 0);
            world.spawnParticle(particle, point, 1, .01, .01, .01, 0);
        }
    }

    private static void spiral(World world, Location center, double phase, Particle particle, int strands, double height) {
        for (int i = 0; i < strands; i++) {
            double a = phase + i * Math.PI * 2 / strands;
            double y = Math.sin(phase * .8 + i) * height;
            Location point = center.clone().add(Math.cos(a) * .48, y, Math.sin(a) * .48);
            world.spawnParticle(particle, point, 1, .015, .015, .015, 0);
        }
    }

    private static void line(World world, Location center, Vector direction, double length, double wave, Particle particle, int count) {
        for (int i = 1; i <= count; i++) {
            double f = i / (double) count;
            Location point = center.clone().add(direction.clone().multiply(f * length));
            point.add(0, Math.sin(f * Math.PI * 3) * .18, 0);
            world.spawnParticle(particle, point, 2, .04, .04, .04, 0);
        }
    }
}
