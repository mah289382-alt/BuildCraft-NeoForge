/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.gui;

import net.minecraft.world.entity.player.Player;

import buildcraft.lib.tile.TileBC_Neptune;

/** <b>Porting note:</b> {@code IContainerListener#sendAllWindowProperties}/{@code ICrafting} (1.12.2) -&gt;
 * {@code onContainerClosed}/{@code canInteractWith}/{@code detectAndSendChanges} were renamed on modern {@code
 * AbstractContainerMenu} to {@link #removed}/{@link #stillValid}/{@link #broadcastChanges} respectively. */
public abstract class ContainerBCTile<T extends TileBC_Neptune> extends ContainerBC_Neptune {
    public final T tile;

    /** <b>Porting note:</b> {@code windowId} is the server-allocated containerId forwarded from {@code
     * ContainerBC_Neptune} - see its javadoc. */
    public ContainerBCTile(int windowId, Player player, T tile) {
        super(windowId, player);
        this.tile = tile;
        if (!tile.world.isClientSide()) {
            tile.onPlayerOpen(player);
        }
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        tile.onPlayerClose(player);
    }

    @Override
    public final boolean stillValid(Player player) {
        return tile.canInteractWith(player);
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        tile.sendNetworkGuiTick(this.player);
    }
}
