package com.relicsrituals.ability;

import com.relicsrituals.RelicsMod;
import com.relicsrituals.ability.impl.AegisAbilities;
import com.relicsrituals.ability.impl.BloodAbilities;
import com.relicsrituals.ability.impl.EchoAbilities;
import com.relicsrituals.ability.impl.EmberAbilities;
import com.relicsrituals.ability.impl.FrostAbilities;
import com.relicsrituals.ability.impl.GravityAbilities;
import com.relicsrituals.ability.impl.NatureAbilities;
import com.relicsrituals.ability.impl.PhantomAbilities;
import com.relicsrituals.ability.impl.StormAbilities;
import com.relicsrituals.ability.impl.TimeAbilities;
import com.relicsrituals.ability.impl.VoidAbilities;
import com.relicsrituals.data.PlayerData;
import com.relicsrituals.relic.RelicType;
import com.relicsrituals.util.Msg;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Server-side validation + execution of ability requests. The client is never trusted. */
public final class AbilityManager {

    public void use(ServerPlayer player, int slot) {
        if (slot < 0 || slot > 1 || !player.isAlive() || player.isSpectator()) return;

        RelicType type = RelicsMod.RELICS.activeRelic(player);
        if (type == null) {
            Msg.actionBar(player, Component.literal("Hold your Relic in your offhand to use abilities.").withStyle(ChatFormatting.RED));
            return;
        }
        if (RelicsMod.EFFECTS.isFrozen(player.getUUID())) return;

        AbilityId id = AbilityId.of(type, slot);
        if (id == null) return;
        PlayerData data = RelicsMod.DATA.get(player.getUUID());

        long remaining = RelicsMod.COOLDOWNS.remainingMs(data, id);
        if (remaining > 0) {
            Msg.actionBar(player, Component.literal(String.format("%s: %.1f seconds remaining", id.displayName, remaining / 1000.0))
                    .withStyle(ChatFormatting.RED));
            return;
        }

        ServerLevel level = (ServerLevel) player.level();
        long tick = level.getServer().getTickCount();
        AbilityContext ctx = new AbilityContext(player, level, id, RelicsMod.CONFIG.params(id), data, RelicsMod.EFFECTS, tick);

        boolean ok;
        try {
            ok = switch (type) {
                case VOID -> VoidAbilities.use(ctx);
                case STORM -> StormAbilities.use(ctx);
                case BLOOD -> BloodAbilities.use(ctx);
                case GRAVITY -> GravityAbilities.use(ctx);
                case PHANTOM -> PhantomAbilities.use(ctx);
                case FROST -> FrostAbilities.use(ctx);
                case EMBER -> EmberAbilities.use(ctx);
                case ECHO -> EchoAbilities.use(ctx);
                case AEGIS -> AegisAbilities.use(ctx);
                case NATURE -> NatureAbilities.use(ctx);
                case TIME -> TimeAbilities.use(ctx);
            };
        } catch (Exception e) {
            RelicsMod.LOGGER.error("Ability {} failed", id, e);
            ok = false;
        }

        if (ok) {
            RelicsMod.COOLDOWNS.start(data, id);
            data.abilityUses++;
            if (data.cooldownNotifications) {
                Msg.actionBar(player, Component.literal(id.displayName + "!").withStyle(type.color));
            }
        }
    }
}
