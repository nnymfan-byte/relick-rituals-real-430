package com.relicsrituals.relic;

import net.minecraft.world.item.Item;

/** One Item class for every Relic. Per-stack data (unique id, owner, test flag) lives in CUSTOM_DATA. */
public class RelicItem extends Item {
    private final RelicType type;

    public RelicItem(Properties properties, RelicType type) {
        super(properties);
        this.type = type;
    }

    public RelicType type() {
        return type;
    }
}
