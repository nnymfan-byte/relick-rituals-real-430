package com.relicsrituals.ability.impl;

import com.relicsrituals.ability.AbilityContext;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Blood Relic: Blood Mark, Blood Rush. */
public final class BloodAbilities {
    private BloodAbilities() {}

    public static boolean use(AbilityContext c) {
        return switch (c.id) {
            case BLOOD_MARK -> mark(c);
            case BLOOD_RUSH -> rush(c);
            default -> false;
        };
    }

    private static boolean mark(AbilityContext c) {
        LivingEntity t = c.targetEntity(c.p.range());
        if (t == null) {
            c.fail("No target in sight.");
            return false;
        }
        c.fx.mark(t.getUUID(), c.player.getUUID(), c.tick + c.p.durationTicks(), c.p.power());
        t.addEffect(new MobEffectInstance(MobEffects.GLOWING, (int) c.p.durationTicks(), 0));
        c.particles(ParticleTypes.DAMAGE_INDICATOR, t.position().add(0, 1, 0), 20, 0.4, 0.1);
        c.sound(SoundEvents.ELDER_GUARDIAN_CURSE, t.position(), 0.6f, 1.4f);
        c.info("Marked " + t.getName().getString());
        return true;
    }

    private static boolean rush(AbilityContext c) {
        int amp = Math.max(0, (int) c.p.power() - 1);
        int dur = (int) c.p.durationTicks();
        c.player.addEffect(new MobEffectInstance(MobEffects.STRENGTH, dur, amp));
        c.player.addEffect(new MobEffectInstance(MobEffects.SPEED, dur, 0));
        c.particles(ParticleTypes.ANGRY_VILLAGER, c.player.position().add(0, 1.2, 0), 12, 0.5, 0.1);
        c.sound(SoundEvents.ENDER_DRAGON_GROWL, c.player.position(), 0.5f, 1.5f);
        return true;
    }
}
