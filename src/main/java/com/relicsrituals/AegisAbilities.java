package com.relicsrituals.ability.impl;

import com.relicsrituals.ability.AbilityContext;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Aegis Relic: Energy Shield, Counter. */
public final class AegisAbilities {
    private AegisAbilities() {}

    public static boolean use(AbilityContext c) {
        return switch (c.id) {
            case ENERGY_SHIELD -> shield(c);
            case COUNTER -> counter(c);
            default -> false;
        };
    }

    private static boolean shield(AbilityContext c) {
        int dur = (int) c.p.durationTicks();
        c.player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, dur, Math.max(0, (int) c.p.power())));
        c.player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, dur, 0));
        c.particles(ParticleTypes.ENCHANT, c.player.position().add(0, 1, 0), 60, 0.6, 0.5);
        c.sound(SoundEvents.BEACON_ACTIVATE, c.player.position(), 1.0f, 1.6f);
        return true;
    }

    private static boolean counter(AbilityContext c) {
        c.fx.startCounter(c.player.getUUID(), c.tick + c.p.durationTicks(), c.p.power());
        c.particles(ParticleTypes.CRIT, c.player.position().add(0, 1, 0), 20, 0.6, 0.1);
        c.sound(SoundEvents.SHIELD_BLOCK, c.player.position(), 1.0f, 1.3f);
        c.info("Counter ready - block the next hit!");
        return true;
    }
}
