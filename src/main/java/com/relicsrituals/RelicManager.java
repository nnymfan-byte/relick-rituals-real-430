package com.relicsrituals.relic;

import com.relicsrituals.RelicsMod;
import com.relicsrituals.data.PlayerData;
import com.relicsrituals.data.RelicEntry;
import com.relicsrituals.util.Msg;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/** Ownership, offhand check, death handling and anti-duplication for Relics. */
public final class RelicManager {

    /** The Relic type usable right now (valid Relic in the offhand), or null. */
    public RelicType activeRelic(ServerPlayer p) {
        ItemStack off = p.getOffhandItem();
        if (!(off.getItem() instanceof RelicItem item)) return null;
        String uid = RelicItems.uid(off);
        if (uid == null) return null;
        RelicEntry e = RelicsMod.DATA.relics().get(uid);
        if (e == null || !e.owner.equals(p.getUUID().toString())) return null;
        if (e.expiresAt > 0 && System.currentTimeMillis() > e.expiresAt) return null;
        if (!item.type().name().equals(e.type)) return null;
        return item.type();
    }

    public RelicType ownedRelic(PlayerData d) {
        return d.ownedRelic == null ? null : RelicType.parse(d.ownedRelic);
    }

    /** Gives a Relic. Real Relics replace the previous real one (max one). Test Relics are temporary. */
    public void grant(ServerPlayer p, RelicType type, boolean test) {
        PlayerData d = RelicsMod.DATA.get(p.getUUID());
        String owner = p.getUUID().toString();
        if (!test) {
            removeReal(p);
            d.lostRelic = null;
        }
        RelicEntry e = new RelicEntry();
        e.uid = UUID.randomUUID().toString();
        e.type = type.name();
        e.owner = owner;
        e.test = test;
        e.expiresAt = test ? System.currentTimeMillis() + RelicsMod.CONFIG.rituals.testRelicMinutes * 60_000L : 0;
        RelicsMod.DATA.relics().put(e.uid, e);
        if (!test) {
            d.ownedRelic = type.name();
            d.ownedUid = e.uid;
        }
        place(p, RelicItems.create(type, e.uid, owner, test), d, test);
        RelicsMod.DATA.markDirty();
    }

    private void place(ServerPlayer p, ItemStack stack, PlayerData d, boolean test) {
        if (p.getOffhandItem().isEmpty()) {
            p.setItemInHand(InteractionHand.OFF_HAND, stack);
        } else if (!p.getInventory().add(stack) && !test) {
            d.pendingRelic = true; // re-given by scan() as soon as there is room
        }
    }

    /** Removes the player's real Relic (admin /relic remove, or before re-granting). */
    public void removeReal(ServerPlayer p) {
        PlayerData d = RelicsMod.DATA.get(p.getUUID());
        String uid = d.ownedUid;
        if (uid != null) {
            RelicsMod.DATA.relics().remove(uid);
            strip(p, u -> u.equals(uid));
        }
        d.ownedRelic = null;
        d.ownedUid = null;
        d.pendingRelic = false;
        RelicsMod.DATA.markDirty();
    }

    /** Removes every Relic the player owns (real and test). */
    public void removeAll(ServerPlayer p) {
        String me = p.getUUID().toString();
        RelicsMod.DATA.relics().values().removeIf(e -> e.owner.equals(me));
        strip(p, u -> true);
        PlayerData d = RelicsMod.DATA.get(p.getUUID());
        d.ownedRelic = null;
        d.ownedUid = null;
        d.pendingRelic = false;
        RelicsMod.DATA.markDirty();
    }

    private void strip(ServerPlayer p, Predicate<String> uidMatches) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (RelicItems.isRelic(s)) {
                String uid = RelicItems.uid(s);
                if (uid == null || uidMatches.test(uid)) inv.setItem(i, ItemStack.EMPTY);
            }
        }
        ItemStack carried = p.containerMenu.getCarried();
        if (RelicItems.isRelic(carried)) {
            String uid = RelicItems.uid(carried);
            if (uid == null || uidMatches.test(uid)) p.containerMenu.setCarried(ItemStack.EMPTY);
        }
    }

    /** Called BEFORE the death drops: the Relic vanishes and never drops. */
    public void onDeath(ServerPlayer p) {
        PlayerData d = RelicsMod.DATA.get(p.getUUID());
        String had = d.ownedRelic;
        removeAll(p);
        if (had != null) {
            d.lostRelic = had;
            RelicsMod.DATA.markDirty();
            p.sendSystemMessage(Component.literal("Your Relic has been lost. Gather the materials and complete a Recovery Ritual to get it back.")
                    .withStyle(ChatFormatting.DARK_RED));
        }
    }

    /** Anti-duplication scan. Called once per second per player. */
    public void scan(ServerPlayer p) {
        PlayerData d = RelicsMod.DATA.get(p.getUUID());
        Inventory inv = p.getInventory();
        Set<String> seen = new HashSet<>();
        long now = System.currentTimeMillis();

        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (RelicItems.isRelic(s) && RelicItems.uid(s) == null && p.isCreative()) {
                s = fromCreative(p, s);
                inv.setItem(i, s);
            }
            if (RelicItems.isRelic(s) && !valid(p, s, seen, now)) inv.setItem(i, ItemStack.EMPTY);
        }
        ItemStack carried = p.containerMenu.getCarried();
        if (RelicItems.isRelic(carried) && RelicItems.uid(carried) == null && p.isCreative()) {
            carried = fromCreative(p, carried);
            p.containerMenu.setCarried(carried);
        }
        if (RelicItems.isRelic(carried) && !valid(p, carried, seen, now)) p.containerMenu.setCarried(ItemStack.EMPTY);

        // Relics cannot be stored in chests, crafting grids, etc.: they are returned to the owner.
        for (Slot slot : p.containerMenu.slots) {
            if (slot.container == inv) continue;
            ItemStack s = slot.getItem();
            if (!RelicItems.isRelic(s)) continue;
            ItemStack copy = s.copy();
            slot.set(ItemStack.EMPTY);
            if (valid(p, copy, seen, now)) {
                if (!inv.add(copy) && d.ownedUid != null && d.ownedUid.equals(RelicItems.uid(copy))) d.pendingRelic = true;
            }
        }

        if (d.pendingRelic && d.ownedRelic != null && d.ownedUid != null && !seen.contains(d.ownedUid)) {
            RelicType t = RelicType.parse(d.ownedRelic);
            if (t != null) {
                ItemStack re = RelicItems.create(t, d.ownedUid, p.getUUID().toString(), false);
                if (p.getOffhandItem().isEmpty()) {
                    p.setItemInHand(InteractionHand.OFF_HAND, re);
                    d.pendingRelic = false;
                } else if (inv.add(re)) {
                    d.pendingRelic = false;
                }
            }
        }
    }

    /**
     * A Relic taken from the creative menu has no unique id. For creative-mode players (admins/testers)
     * it is turned into a proper temporary TEST Relic. In survival such items are still deleted.
     */
    private ItemStack fromCreative(ServerPlayer p, ItemStack raw) {
        RelicType type = ((RelicItem) raw.getItem()).type();
        RelicEntry e = new RelicEntry();
        e.uid = UUID.randomUUID().toString();
        e.type = type.name();
        e.owner = p.getUUID().toString();
        e.test = true;
        e.expiresAt = System.currentTimeMillis() + RelicsMod.CONFIG.rituals.testRelicMinutes * 60_000L;
        RelicsMod.DATA.relics().put(e.uid, e);
        RelicsMod.DATA.markDirty();
        return RelicItems.create(type, e.uid, e.owner, true);
    }

    private boolean valid(ServerPlayer p, ItemStack s, Set<String> seen, long now) {
        String uid = RelicItems.uid(s);
        if (uid == null) return false;
        RelicEntry e = RelicsMod.DATA.relics().get(uid);
        if (e == null || !e.owner.equals(p.getUUID().toString())) return false;
        if (e.expiresAt > 0 && now > e.expiresAt) return false;
        if (!(s.getItem() instanceof RelicItem ri) || !ri.type().name().equals(e.type)) return false;
        return seen.add(uid); // second copy of the same uid = duplicate -> deleted
    }

    /** Removes expired test Relics from the registry. */
    public void purgeExpired() {
        long now = System.currentTimeMillis();
        Iterator<RelicEntry> it = RelicsMod.DATA.relics().values().iterator();
        boolean changed = false;
        while (it.hasNext()) {
            RelicEntry e = it.next();
            if (e.expiresAt > 0 && now > e.expiresAt) {
                it.remove();
                changed = true;
            }
        }
        if (changed) RelicsMod.DATA.markDirty();
    }

    /** A Relic item that ended up on the ground (dropped) goes back to its owner. */
    public void handleDroppedItem(ItemEntity ie) {
        ItemStack stack = ie.getItem();
        if (!RelicItems.isRelic(stack)) return;
        var server = ie.level().getServer();
        String uid = RelicItems.uid(stack);
        RelicEntry e = uid == null ? null : RelicsMod.DATA.relics().get(uid);
        ie.discard();
        if (e == null || server == null) return;
        ServerPlayer owner = server.getPlayerList().getPlayer(UUID.fromString(e.owner));
        PlayerData d = RelicsMod.DATA.get(UUID.fromString(e.owner));
        if (e.test) {
            RelicsMod.DATA.relics().remove(uid);
        } else if (owner != null && owner.getInventory().add(RelicItems.create(RelicType.valueOf(e.type), e.uid, e.owner, false))) {
            Msg.actionBar(owner, Component.literal("Relics cannot be dropped.").withStyle(ChatFormatting.RED));
        } else {
            d.pendingRelic = true;
        }
        RelicsMod.DATA.markDirty();
    }
}
