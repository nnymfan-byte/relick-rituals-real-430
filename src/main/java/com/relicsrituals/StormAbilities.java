package com.relicsrituals.ability.impl;

import com.relicsrituals.ability.AbilityContext;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;

/** Storm Relic: Thunder Strike, Storm Surge. */
public final class StormAbilities {
    private StormAbilities() {}

    public static boolean use(AbilityContext c) {
        return switch (c.id) {
            case THUNDER_STRIKE -> strike(c);
            case STORM_SURGE -> surge(c);
            default -> false;
        };
    }

    private static boolean strike(AbilityContext c) {
        Vec3 pt = c.targetPoint(c.p.range());
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(c.level, EntitySpawnReason.TRIGGERED);
        if (bolt == null) return false;
        bolt.setPos(pt.x, pt.y, pt.z);
        bolt.setCause(c.player);
        c.level.addFreshEntity(bolt);
        c.particles(ParticleTypes.ELECTRIC_SPARK, pt.add(0, 1, 0), 40, 0.8, 0.2);
        return true;
    }

    private static boolean surge(AbilityContext c) {
        Vec3 origin = c.player.position();
        for (LivingEntity e : c.nearby(c.p.range())) {
            c.push(e, origin, c.p.power(), 0.45);
            c.damage(e, c.p.damage());
        }
        c.particles(ParticleTypes.ELECTRIC_SPARK, origin.add(0, 1, 0), 80, c.p.range() * 0.4, 0.3);
        c.sound(SoundEvents.TRIDENT_THUNDER, origin, 1.0f, 1.0f);
        return true;
    }
}
