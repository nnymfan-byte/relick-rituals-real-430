package com.relicsrituals.ability.impl;

import com.relicsrituals.ability.AbilityContext;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Ember Relic: Flame Burst, Fire Trail. */
public final class EmberAbilities {
    private EmberAbilities() {}

    public static boolean use(AbilityContext c) {
        return switch (c.id) {
            case FLAME_BURST -> burst(c);
            case FIRE_TRAIL -> trail(c);
            default -> false;
        };
    }

    private static boolean burst(AbilityContext c) {
        Vec3 origin = c.player.position();
        for (LivingEntity e : c.nearby(c.p.range())) {
            e.setRemainingFireTicks((int) c.p.durationTicks());
            c.damage(e, c.p.damage());
            c.push(e, origin, c.p.power(), 0.3);
        }
        c.particles(ParticleTypes.FLAME, origin.add(0, 1, 0), 100, c.p.range() * 0.35, 0.15);
        c.sound(SoundEvents.FIRECHARGE_USE, origin, 1.0f, 0.8f);
        return true;
    }

    private static boolean trail(AbilityContext c) {
        c.fx.startTrail(c.player.getUUID(), c.tick + c.p.durationTicks(), c.p.range(), c.p.damage());
        c.sound(SoundEvents.FIRECHARGE_USE, c.player.position(), 1.0f, 1.2f);
        return true;
    }
}
