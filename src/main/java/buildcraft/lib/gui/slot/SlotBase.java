/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.gui.slot;

import javax.annotation.Nonnull;

import net.minecraft.world.item.ItemStack;

import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ResourceHandlerSlot;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import buildcraft.lib.tile.item.ItemHandlerSimple;

/** <b>Porting note:</b> previously extended the deprecated-for-removal {@code SlotItemHandler}, and was typed
 * to the {@code IItemHandlerAdv} interface. Migrated to extend NeoForge's newer {@link ResourceHandlerSlot}
 * instead - its constructor needs an {@code IndexModifier} (a direct-mutation function) alongside the handler
 * itself, and only a concrete {@link ItemHandlerSimple} (not the bare {@code IItemHandlerAdv} interface) has a
 * {@code set(int, ItemResource, int)} method to use for that - confirmed {@code ItemHandlerSimple} is the only
 * implementor of {@code IItemHandlerAdv} anywhere in this codebase, so narrowing this class to it directly
 * loses no real flexibility. */
public class SlotBase extends ResourceHandlerSlot {
    public final int handlerIndex;
    public final ItemHandlerSimple itemHandler;

    public SlotBase(ItemHandlerSimple itemHandler, int slotIndex, int posX, int posY) {
        super(itemHandler, itemHandler::set, slotIndex, posX, posY);
        this.handlerIndex = slotIndex;
        this.itemHandler = itemHandler;
    }

    public boolean canShift() {
        return true;
    }

    @Override
    public boolean mayPlace(@Nonnull ItemStack stack) {
        return itemHandler.canSet(handlerIndex, stack);
    }

    /** @param stack the stack to attempt to insert
     * @param simulate true to test the insertion without actually performing it
     * @return The left over. */
    public ItemStack insert(ItemStack stack, boolean simulate) {
        if (stack.isEmpty()) {
            return stack;
        }
        ItemResource resource = ItemResource.of(stack);
        try (Transaction tx = Transaction.openRoot()) {
            int inserted = itemHandler.insert(handlerIndex, resource, stack.getCount(), tx);
            if (!simulate) {
                tx.commit();
            }
            if (inserted <= 0) {
                return stack;
            }
            ItemStack leftOver = stack.copy();
            leftOver.shrink(inserted);
            return leftOver;
        }
    }
}
