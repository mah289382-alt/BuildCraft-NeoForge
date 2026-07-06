/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.factory.container;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import buildcraft.lib.gui.ContainerBCTile;
import buildcraft.lib.gui.widget.WidgetFluidTank;

import buildcraft.factory.tile.TileTank;

public class ContainerTank extends ContainerBCTile<TileTank> {
    public final WidgetFluidTank widgetTank;

    public ContainerTank(int windowId, Player player, TileTank tank) {
        super(windowId, player, tank);

        addFullPlayerInventory(99);

        widgetTank = addWidget(new WidgetFluidTank(this, tank.tank));
    }

    @SuppressWarnings({"NullableProblems", "resource"})
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        // The only slots are player slots -- try to interact with the tank

        if (!player.level().isClientSide()) {
            Slot slot = slots.get(index);
            ItemStack stack = slot.getItem();
            ItemStack original = stack.copy();
            stack = tile.tank.transferStackToTank(this, stack);
            tile.balanceTankFluids();
            if (!ItemStack.matches(stack, original)) {
                slot.set(stack);
                broadcastChanges();
                return ItemStack.EMPTY;
            }
        }

        return super.quickMoveStack(player, index);
    }
}
