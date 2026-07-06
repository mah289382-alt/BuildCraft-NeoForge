/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.energy.container;

import net.minecraft.world.entity.player.Player;

import buildcraft.lib.gui.ContainerBCTile;
import buildcraft.lib.gui.slot.SlotBase;

import buildcraft.energy.tile.TileDynamoMJ;

public class ContainerDynamoMJ extends ContainerBCTile<TileDynamoMJ> {

    public ContainerDynamoMJ(int windowId, Player player, TileDynamoMJ engine) {
        super(windowId, player, engine);

        addFullPlayerInventory(95);
        for (int slot = 0; slot < 4; slot++) {
            addSlot(new SlotBase(engine.invUpgrades, slot, 44 + 18 * slot, 44));
        }
    }
}
