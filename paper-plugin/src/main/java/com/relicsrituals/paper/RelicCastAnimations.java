package com.relicsrituals.paper;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

/**
 * Short, server-side anime-style cast sequences for all 22 relic abilities.
 * These are visible to nearby players and do not require a client mod.
 */
public final class RelicCastAnimations {
    private RelicCastAnimations() {}

    public static void play(JavaPlugin plugin, Player player, RelicType type, int slot) {
        final World world = player.getWorld();
        final Location origin = player.getLocation().add(0, 1.0, 0);
        final Vector forward = player.getLocation().getDirection().setY(0).normalize();
        if (forward.lengthSquared() < 0.001) forward.setX(0).setZ(1);

        new BukkitRunnable() {
            private int tick = 0;

            @Override public void run() {
                if (!player.isOnline() || !player.isValid() || player.getWorld() != world || tick >= 20) {
                    cancel();
                    return;
                }
                double phase = tick * 0.38;
                double radius = 0.55 + (slot == 0 ? tick : 20 - tick) * 0.055;
                Location center = player.getLocation().add(0, 1.0, 0);

                switch (type) {
                    case VOID -> {
                        ring(world, center, radius, 24, phase, Particle.REVERSE_PORTAL, 1);
                        spiral(world, center, phase, Particle.PORTAL, 3, 0.75);
                        if (tick % 5 == 0) world.spawnParticle(Particle.PORTAL, center, 16, .25, .5, .25, .12);
                    }
                    case STORM -> {
                        for (int i = 0; i < 4; i++) {
                            double a = phase + i * Math.PI / 2;
                            Location p = center.clone().add(Math.cos(a) * radius, Math.sin(a * 2) * .65, Math.sin(a) * radius);
                            world.spawnParticle(Particle.ELECTRIC_SPARK, p, 3, .08, .08, .08, .02);
                        }
                        if (tick % 4 == 0) world.spawnParticle(Particle.CRIT, center.clone().add(forward.clone().multiply(1.1)), 10, .2, .2, .2, .12);
                    }
                    case BLOOD -> {
                        ring(world, center, radius, 20, phase, Particle.DAMAGE_INDICATOR, 1);
                        if (tick % 4 == 0) world.spawnParticle(Particle.HEART, center.clone().add(0, .65, 0), slot == 0 ? 3 : 1, .25, .2, .25, 0);
                    }
                    case GRAVITY -> {
                        for (int i = 0; i < 3; i++) {
                            double a = phase + i * Math.PI * 2 / 3;
                            Location p = center.clone().add(Math.cos(a) * radius, Math.sin(a * 1.7) * .45, Math.sin(a) * radius);
                            world.spawnParticle(Particle.END_ROD, p, 2, .04, .04, .04, 0);
                        }
                        if (tick % 3 == 0) world.spawnParticle(Particle.CLOUD, center, 5, .3, .25, .3, -.02);
                    }
                    case PHANTOM -> {
                        ring(world, center, radius, 24, phase, Particle.REVERSE_PORTAL, 1);
                        spiral(world, center, -phase, Particle.SMOKE, 2, .8);
                        if (tick % 5 == 0) world.spawnParticle(Particle.SOUL, center, 8, .45, .5, .45, .02);
                    }
                    case FROST -> {
                        ring(world, center, radius, 24, phase, Particle.SNOWFLAKE, 1);
                        spiral(world, center, phase, Particle.SNOWFLAKE, 3, .7);
                        if (tick % 4 == 0) world.spawnParticle(Particle.CLOUD, center, 5, .35, .2, .35, -.03);
                    }
                    case EMBER -> {
                        spiral(world, center, phase, Particle.FLAME, 5, .85);
                        ring(world, center, radius * .8, 18, -phase, Particle.SMALL_FLAME, 1);
                        if (tick % 4 == 0) world.spawnParticle(Particle.LAVA, center, 2, .3, .25, .3, 0);
                    }
                    case ECHO -> {
                        ring(world, center, radius * 1.35, 28, phase, Particle.SCULK_SOUL, 1);
                        ring(world, center, radius * .7, 20, -phase, Particle.NOTE, 1);
                        if (tick % 6 == 0) world.spawnParticle(Particle.SONIC_BOOM, center.clone().add(0, .2, 0), 1);
                    }
                    case AEGIS -> {
                        ring(world, center, radius, 24, phase, Particle.END_ROD, 1);
                        ringVertical(world, center, radius * .8, phase, Particle.TOTEM_OF_UNDYING);
                        if (tick % 4 == 0) world.spawnParticle(Particle.FIREWORK, center, 8, .4, .5, .4, .02);
                    }
                    case NATURE -> {
                        ring(world, center, radius, 24, phase, Particle.COMPOSTER, 1);
                        spiral(world, center, -phase, Particle.HAPPY_VILLAGER, 3, .7);
                        if (tick % 5 == 0) world.spawnParticle(Particle.CHERRY_LEAVES, center, 7, .4, .5, .4, .01);
                    }
                    case TIME -> {
                        ring(world, center, radius, 32, phase, Particle.REVERSE_PORTAL, 1);
                        ringVertical(world, center, radius * .75, -phase, Particle.ENCHANT);
                        if (tick % 4 == 0) world.spawnParticle(Particle.END_ROD, center, 8, .35, .55, .35, .01);
                    }
                }
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private static void ring(World world, Location center, double radius, int points, double phase, Particle particle, int count) {
        for (int i = 0; i < points; i++) {
            double a = phase + Math.PI * 2 * i / points;
            Location p = center.clone().add(Math.cos(a) * radius, 0, Math.sin(a) * radius);
            world.spawnParticle(particle, p, count, .015, .015, .015, 0);
        }
    }

    private static void ringVertical(World world, Location center, double radius, double phase, Particle particle) {
        for (int i = 0; i < 16; i++) {
            double a = phase + Math.PI * 2 * i / 16;
            Location p = center.clone().add(Math.cos(a) * radius, Math.sin(a) * radius, 0);
            world.spawnParticle(particle, p, 1, 0, 0, 0, 0);
        }
    }

    private static void spiral(World world, Location center, double phase, Particle particle, int strands, double height) {
        for (int i = 0; i < strands; i++) {
            double a = phase + i * Math.PI * 2 / strands;
            double r = .35 + (i % 2) * .2;
            Location p = center.clone().add(Math.cos(a) * r, Math.sin(phase * .7 + i) * height, Math.sin(a) * r);
            world.spawnParticle(particle, p, 2, .025, .025, .025, 0);
        }
    }
}
