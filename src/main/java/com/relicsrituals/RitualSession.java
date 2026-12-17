package com.relicsrituals.ritual;

import com.relicsrituals.relic.RelicType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** State of the one active Ritual. */
public class RitualSession {
    public enum Phase { PREPARATION, HUNT }

    public UUID initiator;
    public String initiatorName;
    public String locationId;
    public RelicType relic;
    public boolean recovery;
    public boolean test;                 // admin test: no materials, gives a temporary test Relic
    public ResourceKey<Level> dimension;
    public BlockPos altar;
    public Phase phase = Phase.PREPARATION;
    public long prepEndTick;
    public long huntEndTick;
    public int huntSeconds;
    public Set<UUID> participants = new HashSet<>();
    public List<String> consumed = new ArrayList<>();   // "minecraft:diamond:8" for refunds
    public Set<Integer> announced = new HashSet<>();
}
