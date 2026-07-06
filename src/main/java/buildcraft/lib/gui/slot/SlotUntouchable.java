/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.gui.slot;

import javax.annotation.Nonnull;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import buildcraft.lib.tile.item.ItemHandlerSimple;

/** <b>Porting note:</b> {@code IItemHandlerAdv} -> {@link ItemHandlerSimple}, matching {@link SlotBase}'s own
 * porting note. {@code Slot#isItemValid(ItemStack)}/{@code canTakeStack(Player)} (1.12 {@code Slot}) were
 * renamed to {@code mayPlace(ItemStack)}/{@code mayPickup(Player)} - not to be confused with {@link
 * IPhantomSlot#canAdjustCount()} below, BuildCraft's own unrelated interface method that happens to share a
 * name with 1.12 {@code Slot}'s now-removed {@code canAdjustCount()}, but isn't it. */
public class SlotUntouchable extends SlotBase implements IPhantomSlot {

    public SlotUntouchable(ItemHandlerSimple itemHandler, int slotIndex, int posX, int posY) {
        super(itemHandler, slotIndex, posX, posY);
    }

    @Override
    public boolean mayPlace(@Nonnull ItemStack itemstack) {
        return false;
    }

    @Override
    public boolean mayPickup(Player par1EntityPlayer) {
        return false;
    }

    @Override
    public boolean canAdjustCount() {
        return false;
    }

    @Override
    public boolean canShift() {
        return false;
    }
}
