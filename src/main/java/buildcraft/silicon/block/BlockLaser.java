/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.silicon.block;

import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;

import buildcraft.lib.block.BlockBCTile_Neptune;
import buildcraft.lib.block.IBlockWithFacing;
import buildcraft.lib.tile.TileBC_Neptune;

import buildcraft.silicon.tile.TileLaser;

/** <b>Porting note:</b> {@code isFullCube}/{@code isOpaqueCube} (1.12) have no modern equivalent at all -
 * occlusion is computed from the block's {@code VoxelShape} now - and were purely rendering-optimization hints
 * here (matches the same conclusion already reached for the sibling {@code BlockDynamoMJ}), so they're dropped
 * rather than reimplemented. */
public class BlockLaser extends BlockBCTile_Neptune implements IBlockWithFacing {
    public BlockLaser(BlockBehaviour.Properties properties, String id) {
        super(properties.noOcclusion(), id);
    }

    @Override
    public TileBC_Neptune createTileEntity(BlockPos pos, BlockState state) {
        return new TileLaser(pos, state);
    }

    @Override
    public boolean canFaceVertically() {
        return true;
    }
}
