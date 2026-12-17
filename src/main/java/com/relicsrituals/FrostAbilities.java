package com.relicsrituals.ability.impl;

import com.relicsrituals.ability.AbilityContext;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import com.relicsrituals.ability.EffectsManager;

/** Frost Relic: Frost Trap, Ice Wall. */
public final class FrostAbilities {
    private FrostAbilities() {}

    public static boolean use(AbilityContext c) {
        return switch (c.id) {
            case FROST_TRAP -> trap(c);
            case ICE_WALL -> wall(c);
            default -> false;
        };
    }

    private static boolean trap(AbilityContext c) {
        Vec3 pt = c.targetPoint(20);
        c.fx.addZone(c.level, pt, c.p.range(), c.tick + c.p.durationTicks(), c.player.getUUID(),
                EffectsManager.ZoneKind.FROST, 0, (int) c.p.power());
        c.particles(ParticleTypes.SNOWFLAKE, pt.add(0, 0.5, 0), 60, c.p.range() * 0.4, 0.05);
        c.sound(SoundEvents.GLASS_BREAK, pt, 1.0f, 1.5f);
        return true;
    }

    private static boolean wall(AbilityContext c) {
        long end = c.tick + c.p.durationTicks();
        if (!c.fx.buildIceWall(c.player, c.level, end)) {
            c.fail("No room for an Ice Wall.");
            return false;
        }
        c.sound(SoundEvents.GLASS_BREAK, c.player.position(), 1.0f, 0.6f);
        return true;
    }
}
