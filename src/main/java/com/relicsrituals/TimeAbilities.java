package com.relicsrituals.ability.impl;

import com.relicsrituals.ability.AbilityContext;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;

/** Time Relic: Time Stop (exactly 2 s by default), Time Dash. */
public final class TimeAbilities {
    private TimeAbilities() {}

    public static boolean use(AbilityContext c) {
        return switch (c.id) {
            case TIME_STOP -> stop(c);
            case TIME_DASH -> VoidAbilities.dash(c);
            default -> false;
        };
    }

    private static boolean stop(AbilityContext c) {
        long end = c.tick + c.p.durationTicks();
        int n = 0;
        for (LivingEntity e : c.nearby(c.p.range())) {
            if (e instanceof ServerPlayer victim) {
                c.fx.freeze(victim.getUUID(), end);
                // self-expiring effect: the freeze can never become permanent
                victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, (int) c.p.durationTicks() + 2, 10));
                victim.displayClientMessage(Component.literal("TIME STOPPED").withStyle(ChatFormatting.BLUE, ChatFormatting.BOLD), true);
                n++;
            }
        }
        c.particles(ParticleTypes.END_ROD, c.player.position().add(0, 1, 0), 120, c.p.range() * 0.3, 0.05);
        c.sound(SoundEvents.BEACON_DEACTIVATE, c.player.position(), 1.5f, 0.5f);
        c.sound(SoundEvents.ENDER_DRAGON_GROWL, c.player.position(), 0.4f, 2.0f);
        c.info("Time Stop! (" + n + " player(s) frozen)");
        return true;
    }
}
