/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.lib.block;

import java.util.EnumMap;
import java.util.Map;

import javax.annotation.Nullable;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.InteractionResult;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.AABB;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.redstone.Orientation;

import buildcraft.api.blocks.ICustomRotationHandler;
import buildcraft.api.properties.BuildCraftProperties;

/**
 * <b>Porting note:</b> {@code getActualState} (which set {@link BuildCraftProperties#ACTIVE} from
 * {@code TileMarker#isActiveForRender()}) has no direct replacement - {@code TileMarkerPath}/{@code
 * TileMarkerVolume} should push {@code level.setBlock(pos, state.setValue(BuildCraftProperties.ACTIVE, active),
 * Block.UPDATE_ALL)} whenever their active state changes. {@code getStateFromMeta}/{@code getMetaFromState} (meta
 * variants of {@link BuildCraftProperties#BLOCK_FACING_6}) have been removed, as elsewhere in this pass.
 * {@code VanillaRotationHandlers.rotateEnumFacing} no longer exists (that class is currently stubbed), so
 * {@link #attemptRotation} now cycles {@link BuildCraftProperties#BLOCK_FACING_6} directly.
 */
public abstract class BlockMarkerBase extends BlockBCTile_Neptune implements ICustomRotationHandler {
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        double halfWidth = 0.1;
        double h = 0.65;
        // Little variables to make reading a *bit* more sane
        final double nw = 0.5 - halfWidth;
        final double pw = 0.5 + halfWidth;
        final double ih = 1 - h;
        SHAPES.put(Direction.DOWN, Shapes.create(new AABB(nw, ih, nw, pw, 1, pw)));
        SHAPES.put(Direction.UP, Shapes.create(new AABB(nw, 0, nw, pw, h, pw)));
        SHAPES.put(Direction.SOUTH, Shapes.create(new AABB(nw, nw, 0, pw, pw, h)));
        SHAPES.put(Direction.NORTH, Shapes.create(new AABB(nw, nw, ih, pw, pw, 1)));
        SHAPES.put(Direction.EAST, Shapes.create(new AABB(0, nw, nw, h, pw, pw)));
        SHAPES.put(Direction.WEST, Shapes.create(new AABB(ih, nw, nw, 1, pw, pw)));
    }

    public BlockMarkerBase(BlockBehaviour.Properties properties, String id) {
        super(properties.noOcclusion(), id);
        registerDefaultState(defaultBlockState()
            .setValue(BuildCraftProperties.BLOCK_FACING_6, Direction.UP)
            .setValue(BuildCraftProperties.ACTIVE, false));
    }

    @Override
    protected void addProperties(StateDefinition.Builder<Block, BlockState> builder) {
        super.addProperties(builder);
        builder.add(BuildCraftProperties.BLOCK_FACING_6);
        builder.add(BuildCraftProperties.ACTIVE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(BuildCraftProperties.BLOCK_FACING_6));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(BuildCraftProperties.BLOCK_FACING_6, context.getClickedFace());
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader world, BlockPos pos) {
        Direction sideOn = state.getValue(BuildCraftProperties.BLOCK_FACING_6);
        BlockPos neighbourPos = pos.relative(sideOn.getOpposite());
        return world.getBlockState(neighbourPos).isFaceSturdy(world, neighbourPos, sideOn);
    }

    @Override
    protected void neighborChanged(BlockState state, Level world, BlockPos pos, Block blockIn,
        @Nullable Orientation orientation, boolean movedByPiston) {
        super.neighborChanged(state, world, pos, blockIn, orientation, movedByPiston);
        if (!canSurvive(state, world, pos)) {
            world.destroyBlock(pos, true);
        }
    }

    @Override
    public InteractionResult attemptRotation(Level world, BlockPos pos, BlockState state, Direction sideWrenched) {
        if (state.getBlock() instanceof BlockMarkerBase) {
            Property<Direction> prop = BuildCraftProperties.BLOCK_FACING_6;
            Direction current = state.getValue(prop);
            Direction next = Direction.values()[(current.ordinal() + 1) % Direction.values().length];
            world.setBlock(pos, state.setValue(prop, next), Block.UPDATE_ALL);
            return InteractionResult.SUCCESS;
        } else {
            return InteractionResult.PASS;
        }
    }
}
