/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.factory.block;

import java.util.Locale;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;

import buildcraft.api.transport.pipe.ICustomPipeConnection;

import buildcraft.lib.block.BlockBCBase_Neptune;
import buildcraft.lib.block.BlockBCTile_Neptune;
import buildcraft.lib.block.IBlockWithFacing;
import buildcraft.lib.tile.TileBC_Neptune;

import buildcraft.factory.BCFactoryBlocks;
import buildcraft.factory.tile.TileHeatExchange;

/**
 * <b>Porting note:</b> {@link #PROP_PART} used to be recomputed in {@code getActualState} from
 * {@link TileHeatExchange#isStart()}/{@link TileHeatExchange#isEnd()}. There is no direct replacement for
 * "actual state" lookups in the modern API; instead {@link TileHeatExchange} should push
 * {@code level.setBlock(pos, state.setValue(PROP_PART, part), Block.UPDATE_ALL)} whenever its start/end status
 * changes.
 */
public class BlockHeatExchange extends BlockBCTile_Neptune implements ICustomPipeConnection, IBlockWithFacing {

    public enum EnumExchangePart implements StringRepresentable {
        START,
        MIDDLE,
        END;

        private final String lowerCaseName = name().toLowerCase(Locale.ROOT);

        @Override
        public String getSerializedName() {
            return lowerCaseName;
        }
    }

    public static final Property<EnumExchangePart> PROP_PART = EnumProperty.create("part", EnumExchangePart.class);
    public static final Property<Boolean> PROP_CONNECTED_Y = BooleanProperty.create("connected_y");
    public static final Property<Boolean> PROP_CONNECTED_LEFT = BooleanProperty.create("connected_left");
    public static final Property<Boolean> PROP_CONNECTED_RIGHT = BooleanProperty.create("connected_right");

    public BlockHeatExchange(BlockBehaviour.Properties properties, String id) {
        super(properties.noOcclusion(), id);
        registerDefaultState(defaultBlockState()
            .setValue(PROP_PART, EnumExchangePart.MIDDLE)
            .setValue(PROP_CONNECTED_Y, false)
            .setValue(PROP_CONNECTED_LEFT, false)
            .setValue(PROP_CONNECTED_RIGHT, false));
    }

    @Override
    protected void addProperties(StateDefinition.Builder<Block, BlockState> builder) {
        super.addProperties(builder);
        builder.add(PROP_PART);
        builder.add(PROP_CONNECTED_Y);
        builder.add(PROP_CONNECTED_LEFT);
        builder.add(PROP_CONNECTED_RIGHT);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
        Direction direction, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        Direction thisFacing = state.getValue(getFacingProperty());
        if (direction == thisFacing.getClockWise()) {
            state = state.setValue(PROP_CONNECTED_LEFT, doesNeighbourConnect(neighbourState, thisFacing));
        } else if (direction == thisFacing.getCounterClockWise()) {
            state = state.setValue(PROP_CONNECTED_RIGHT, doesNeighbourConnect(neighbourState, thisFacing));
        }
        return super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbourState, random);
    }

    private static boolean doesNeighbourConnect(BlockState neighbour, Direction thisFacing) {
        if (neighbour.getBlock() == BCFactoryBlocks.heatExchange.get()) {
            return neighbour.getValue(BlockBCBase_Neptune.PROP_FACING) == thisFacing;
        }
        return false;
    }

    @Override
    public InteractionResult attemptRotation(Level world, BlockPos pos, BlockState state, Direction sideWrenched) {
        BlockEntity tile = world.getBlockEntity(pos);
        if (tile instanceof TileHeatExchange) {
            TileHeatExchange exchange = (TileHeatExchange) tile;
            return exchange.rotate() ? InteractionResult.PASS : InteractionResult.FAIL;
        }
        return InteractionResult.FAIL;
    }

    @Override
    public TileBC_Neptune createTileEntity(BlockPos pos, BlockState state) {
        return new TileHeatExchange(pos, state);
    }

    @Override
    public float getExtension(Level world, BlockPos pos, Direction face, BlockState state) {
        return 0;
    }
}
