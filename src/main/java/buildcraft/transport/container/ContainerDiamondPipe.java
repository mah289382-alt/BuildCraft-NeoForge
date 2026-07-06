/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.transport.container;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;

import buildcraft.lib.gui.ContainerPipe;
import buildcraft.lib.gui.slot.SlotPhantom;
import buildcraft.lib.tile.item.ItemHandlerSimple;

import buildcraft.transport.pipe.behaviour.PipeBehaviourDiamond;

public class ContainerDiamondPipe extends ContainerPipe {
    private final PipeBehaviourDiamond behaviour;
    private final ItemHandlerSimple filterInv;

    public ContainerDiamondPipe(int windowId, Player player, PipeBehaviourDiamond pipe) {
        super(windowId, player, pipe.pipe.getHolder());
        this.behaviour = pipe;
        this.filterInv = pipe.filters;
        behaviour.pipe.getHolder().onPlayerOpen(player);

        for (int y = 0; y < 6; y++) {
            for (int x = 0; x < 9; x++) {
                addSlot(new SlotPhantom(filterInv, x + y * 9, 8 + x * 18, 18 + y * 18));
            }
        }

        // Porting note: Player#inventory is private now - Player#getInventory() is the real accessor.
        for (int l = 0; l < 3; l++) {
            for (int k1 = 0; k1 < 9; k1++) {
                addSlot(new Slot(player.getInventory(), k1 + l * 9 + 9, 8 + k1 * 18, 140 + l * 18));
            }
        }

        for (int i1 = 0; i1 < 9; i1++) {
            addSlot(new Slot(player.getInventory(), i1, 8 + i1 * 18, 198));
        }
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        behaviour.pipe.getHolder().onPlayerClose(player);
    }

    /** Used by {@code GuiDiamondPipe} - that screen used to be handed the {@code PipeBehaviourDiamond} directly
     * (and pulled {@code pipe.filters} off it) before it was switched to the standard {@code (container)}
     * constructor shape required by {@code MenuScreens.register}. */
    public ItemHandlerSimple getFilterInventory() {
        return filterInv;
    }
}
