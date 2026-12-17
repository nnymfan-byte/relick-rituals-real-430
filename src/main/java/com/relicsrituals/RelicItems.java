package com.relicsrituals.relic;

import com.relicsrituals.RelicsMod;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.Registry;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Registers the 11 Relic items and builds / reads Relic stacks. */
public final class RelicItems {
    private RelicItems() {}

    private static final Map<RelicType, RelicItem> ITEMS = new EnumMap<>(RelicType.class);

    public static void register() {
        for (RelicType type : RelicType.values()) {
            Identifier id = RelicsMod.id(type.key() + "_relic");
            ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id);
            Item.Properties props = new Item.Properties()
                    .setId(key)
                    .stacksTo(1)
                    .rarity(Rarity.EPIC)
                    .component(DataComponents.ITEM_MODEL, Identifier.withDefaultNamespace(type.vanillaModel))
                    .component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            RelicItem item = new RelicItem(props, type);
            Registry.register(BuiltInRegistries.ITEM, key, item);
            ITEMS.put(type, item);
        }
    }

    public static RelicItem item(RelicType type) {
        return ITEMS.get(type);
    }

    public static ItemStack create(RelicType type, String uid, String ownerUuid, boolean test) {
        ItemStack stack = new ItemStack(item(type));
        CompoundTag tag = new CompoundTag();
        tag.putString("uid", uid);
        tag.putString("owner", ownerUuid);
        tag.putBoolean("test", test);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));

        String name = RelicsMod.CONFIG.displayName(type) + (test ? " (TEST)" : "");
        stack.set(DataComponents.CUSTOM_NAME,
                Component.literal(name).withStyle(type.color).withStyle(s -> s.withItalic(false).withBold(true)));
        stack.set(DataComponents.LORE, new ItemLore(List.of(
                Component.literal("Theme: " + type.theme).withStyle(ChatFormatting.GRAY).withStyle(s -> s.withItalic(false)),
                Component.literal("Hold in your offhand to use its abilities.").withStyle(ChatFormatting.DARK_GRAY).withStyle(s -> s.withItalic(false)),
                Component.literal("Bound to its owner. Lost on death.").withStyle(ChatFormatting.DARK_RED).withStyle(s -> s.withItalic(false)))));
        return stack;
    }

    /** Unique id stored on the stack, or null if none. */
    public static String uid(ItemStack stack) {
        if (!(stack.getItem() instanceof RelicItem)) return null;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return null;
        String uid = data.copyTag().getStringOr("uid", "");
        return uid.isEmpty() ? null : uid;
    }

    public static boolean isRelic(ItemStack stack) {
        return stack.getItem() instanceof RelicItem;
    }
}
