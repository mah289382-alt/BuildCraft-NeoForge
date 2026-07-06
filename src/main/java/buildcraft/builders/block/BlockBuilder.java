/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.builders.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

import buildcraft.api.enums.EnumOptionalSnapshotType;
import buildcraft.api.properties.BuildCraftProperties;

import buildcraft.lib.block.BlockBCTile_Neptune;
import buildcraft.lib.block.IBlockWithFacing;
import buildcraft.lib.tile.TileBC_Neptune;

import buildcraft.builders.BCBuildersGuis;
import buildcraft.builders.tile.TileBuilder;

/**
 * <b>Porting note:</b> {@code getActualState} used to recompute {@link #SNAPSHOT_TYPE} from
 * {@link TileBuilder#snapshotType} for rendering. There is no direct replacement for "actual state" lookups in the
 * modern API; instead {@link TileBuilder} should push {@code level.setBlock(pos, state.setValue(SNAPSHOT_TYPE,
 * type), Block.UPDATE_ALL)} whenever {@code snapshotType} changes.
 */
public class BlockBuilder extends BlockBCTile_Neptune implements IBlockWithFacing {
    public static final Property<EnumOptionalSnapshotType> SNAPSHOT_TYPE = BuildCraftProperties.SNAPSHOT_TYPE;

    public BlockBuilder(BlockBehaviour.Properties properties, String id) {
        super(properties, id);
        registerDefaultState(defaultBlockState().setValue(SNAPSHOT_TYPE, EnumOptionalSnapshotType.NONE));
    }

    @Override
    protected void addProperties(StateDefinition.Builder<Block, BlockState> builder) {
        super.addProperties(builder);
        builder.add(SNAPSHOT_TYPE);
    }

    @Override
    public TileBC_Neptune createTileEntity(BlockPos pos, BlockState state) {
        return new TileBuilder(pos, state);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level world, BlockPos pos, Player player,
        InteractionHand hand, BlockHitResult hitResult) {
        if (!world.isClientSide()) {
            BCBuildersGuis.BUILDER.openGUI(player, pos);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean canBeRotated(Level world, BlockPos pos, BlockState state) {
        BlockEntity tile = world.getBlockEntity(pos);
        return !(tile instanceof TileBuilder) || ((TileBuilder) tile).getBuilder() == null;
    }
}
