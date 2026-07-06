/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.factory.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.DyeColor;

import buildcraft.api.properties.BuildCraftProperties;

import buildcraft.lib.block.BlockBCBase_Neptune;

/**
 * <b>Porting note:</b> {@code getSubBlocks} used to add one item per {@link DyeColor} via item-damage meta variants,
 * which no longer exist. Each colour should eventually be registered as its own block/item.
 */
public class BlockPlastic extends BlockBCBase_Neptune {
    public BlockPlastic(BlockBehaviour.Properties properties, String id) {
        super(properties, id);
        registerDefaultState(defaultBlockState().setValue(BuildCraftProperties.BLOCK_COLOR, DyeColor.WHITE));
    }

    @Override
    protected void addProperties(StateDefinition.Builder<Block, BlockState> builder) {
        super.addProperties(builder);
        builder.add(BuildCraftProperties.BLOCK_COLOR);
    }
}
