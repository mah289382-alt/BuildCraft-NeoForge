/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.core.block;

import javax.annotation.Nullable;

import net.minecraft.util.RandomSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import buildcraft.api.enums.EnumSpring;
import buildcraft.api.properties.BuildCraftProperties;

import buildcraft.lib.block.BlockBCBase_Neptune;
import buildcraft.lib.misc.data.XorShift128Random;

/**
 * <b>Porting note:</b> the 1.12 setters {@code setBlockUnbreakable}/{@code setResistance}/{@code setSoundType}/
 * {@code disableStats}/{@code setTickRandomly} are now configured on the {@link BlockBehaviour.Properties} passed in
 * at registration (e.g. {@code Properties.of().strength(-1.0F, 6_000_000.0F).sound(SoundType.STONE).noLootTable()
 * .randomTicks()}), not in this constructor. {@code getSubBlocks}/{@code getMetaFromState}/{@code getStateFromMeta}
 * relied on item-damage meta variants which no longer exist (same as {@link buildcraft.factory.block.BlockPlastic}).
 */
public class BlockSpring extends BlockBCBase_Neptune implements EntityBlock {
    public static final Property<EnumSpring> SPRING_TYPE = BuildCraftProperties.SPRING_TYPE;

    public static final XorShift128Random rand = new XorShift128Random();

    public BlockSpring(BlockBehaviour.Properties properties, String id) {
        super(properties, id);
        registerDefaultState(defaultBlockState().setValue(SPRING_TYPE, EnumSpring.WATER));
    }

    @Override
    protected void addProperties(StateDefinition.Builder<Block, BlockState> builder) {
        super.addProperties(builder);
        builder.add(SPRING_TYPE);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        generateSpringBlock(level, pos, state);
    }

    @Override
    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        var constructor = state.getValue(SPRING_TYPE).tileConstructor;
        if (constructor != null) {
            return constructor.create(pos, state);
        }
        return null;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        level.scheduleTick(pos, this, state.getValue(SPRING_TYPE).tickRate);
    }

    private void generateSpringBlock(Level world, BlockPos pos, BlockState state) {
        EnumSpring spring = state.getValue(SPRING_TYPE);
        world.scheduleTick(pos, this, spring.tickRate);
        if (!spring.canGen || spring.liquidBlock == null) {
            return;
        }
        if (!world.getBlockState(pos.above()).isAir()) {
            return;
        }
        if (spring.chance != -1 && rand.nextInt(spring.chance) != 0) {
            return;
        }
        world.setBlock(pos.above(), spring.liquidBlock, Block.UPDATE_ALL);
    }
}
