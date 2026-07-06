/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.crops;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;

import buildcraft.api.crops.CropManager;
import buildcraft.api.crops.ICropHandler;

public enum CropHandlerReeds implements ICropHandler {
    INSTANCE;

    @Override
    public boolean isSeed(ItemStack stack) {
        return stack.getItem() == Items.SUGAR_CANE;
    }

    @Override
    public boolean canSustainPlant(Level world, ItemStack seed, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        Block block = state.getBlock();
        BlockState plantState = Blocks.SUGAR_CANE.defaultBlockState();
        // Porting note: Block#canSustainPlant(BlockState, Level, BlockPos, Direction, Block) (boolean) is gone -
        // the modern equivalent is BlockState#canSustainPlant(BlockGetter, BlockPos, Direction, BlockState),
        // returning a TriState (TRUE/FALSE = explicit answer, DEFAULT = "let the plant decide", since most
        // blocks don't override it) - same pattern already used by the sibling CropHandlerPlantable.
        boolean canSustain = state.canSustainPlant(world, pos, Direction.UP, plantState)
            .toBoolean(plantState.canSurvive(world, pos.above()));
        return canSustain && block != Blocks.SUGAR_CANE && world.getBlockState(pos.above()).isAir();
    }

    @Override
    public boolean plantCrop(Level world, Player player, ItemStack seed, BlockPos pos) {
        return CropManager.getDefaultHandler().plantCrop(world, player, seed, pos);
    }

    @Override
    public boolean isMature(BlockGetter access, BlockState state, BlockPos pos) {
        return false;
    }

    @Override
    public boolean harvestCrop(Level world, BlockPos pos, NonNullList<ItemStack> drops) {
        return false;
    }
}
