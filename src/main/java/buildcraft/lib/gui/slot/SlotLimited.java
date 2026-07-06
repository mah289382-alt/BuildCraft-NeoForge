/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.gui.slot;

import buildcraft.lib.tile.item.ItemHandlerSimple;

/** <b>Porting note:</b> {@code IItemHandlerAdv} -> {@link ItemHandlerSimple}, matching {@link SlotBase}'s own
 * porting note (only implementor, no flexibility lost). {@code Slot#getSlotStackLimit()} was renamed to
 * {@code getMaxStackSize()} - {@link SlotBase}'s superclass {@code ResourceHandlerSlot} already overrides that
 * to delegate to the handler's own capacity, so this overrides it again to enforce a fixed cap instead. */
public class SlotLimited extends SlotBase {

    private final int limit;

    public SlotLimited(ItemHandlerSimple itemHandler, int slotIndex, int posX, int posY, int limit) {
        super(itemHandler, slotIndex, posX, posY);
        this.limit = limit;
    }

    @Override
    public int getMaxStackSize() {
        return limit;
    }
}
