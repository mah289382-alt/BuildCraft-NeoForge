/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.silicon.tile;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

import buildcraft.silicon.BCSiliconBlocks;

public class TileProgrammingTable_Neptune extends TileLaserTableBase {
    public TileProgrammingTable_Neptune(BlockPos pos, BlockState state) {
        super(BCSiliconBlocks.TILE_PROGRAMMING_TABLE.get(), pos, state);
    }

    @Override
    public long getTarget() {
        return 0;
    }
}
