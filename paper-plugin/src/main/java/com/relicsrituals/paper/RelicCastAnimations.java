package com.relicsrituals.paper;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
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
        final World world = player.getWorld();
        final Location start = player.getLocation().clone().add(0, 1.0, 0);
        Vector flat = player.getLocation().getDirection().setY(0).normalize();
        if (flat.lengthSquared() < 0.001) flat = new Vector(0, 0, 1);
        final Vector forward = flat;
        final Vector side = new Vector(-forward.getZ(), 0, forward.getX());

        world.playSound(player.getLocation(), org.bukkit.Sound.ENTITY_ENDERMAN_TELEPORT, .55f, slot == 0 ? 1.35f : .85f);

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
                        } else { // Clones: three afterimage-like bursts around the caster.
                            for (int i = 0; i < 3; i++) {
                                double a = spin + i * Math.PI * 2 / 3;
                                Location echo = c.clone().add(Math.cos(a) * 1.15, 0, Math.sin(a) * 1.15);
                                world.spawnParticle(Particle.REVERSE_PORTAL, echo, 5, .12, .45, .12, .03);
                                world.spawnParticle(Particle.SMOKE, echo, 3, .12, .35, .12, .01);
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
                        if (slot == 0) { // Time Stop: clock-like double ring snaps outward.
                            ring(world, c, .55 + p * 1.5, 32, spin, Particle.REVERSE_PORTAL);
                            verticalRing(world, c, .85, -spin * 1.5, Particle.ENCHANT);
                            if (tick % 4 == 0) world.spawnParticle(Particle.END_ROD, c, 5, .3, .5, .3, .01);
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
