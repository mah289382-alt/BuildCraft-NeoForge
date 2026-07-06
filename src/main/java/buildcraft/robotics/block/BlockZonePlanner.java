/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.robotics.block;

import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

import buildcraft.lib.block.BlockBCTile_Neptune;
import buildcraft.lib.block.IBlockWithFacing;
import buildcraft.lib.tile.TileBC_Neptune;

import buildcraft.robotics.BCRoboticsGuis;
import buildcraft.robotics.tile.TileZonePlanner;

/** <b>Porting note:</b> {@code createTileEntity(Level, BlockState)} → {@code createTileEntity(BlockPos, BlockState)}
 * (matches the real abstract method on {@link BlockBCTile_Neptune}, confirmed by reading its source).
 * {@code onBlockActivated(Level, BlockPos, BlockState, Player, InteractionHand, Direction, float, float, float)}
 * (1.12) is gone - replaced by vanilla's modern {@code useItemOn}, mirroring the same pattern already used by
 * {@code BlockArchitectTable}. */
public class BlockZonePlanner extends BlockBCTile_Neptune implements IBlockWithFacing {
    public BlockZonePlanner(BlockBehaviour.Properties properties, String id) {
        super(properties, id);
    }

    @Override
    public TileBC_Neptune createTileEntity(BlockPos pos, BlockState state) {
        return new TileZonePlanner(pos, state);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level world, BlockPos pos, Player player,
        InteractionHand hand, BlockHitResult hitResult) {
        if (!world.isClientSide()) {
            BCRoboticsGuis.ZONE_PLANTER.openGUI(player, pos);
        }
        return InteractionResult.SUCCESS;
    }
}
