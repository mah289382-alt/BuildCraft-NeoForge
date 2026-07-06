/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.gui.slot;

import javax.annotation.Nonnull;

import net.minecraft.world.item.ItemStack;

import buildcraft.lib.tile.item.ItemHandlerSimple;

/** <b>Porting note:</b> {@code IItemHandlerAdv} -> {@link ItemHandlerSimple}, matching {@link SlotBase}'s own
 * porting note. {@code Slot#isItemValid(ItemStack)} was renamed to {@code mayPlace(ItemStack)}. */
public class SlotOutput extends SlotBase {

    public SlotOutput(ItemHandlerSimple handler, int slotIndex, int posX, int posY) {
        super(handler, slotIndex, posX, posY);
    }

    @Override
    public boolean mayPlace(@Nonnull ItemStack itemstack) {
        return false;
    }
}
