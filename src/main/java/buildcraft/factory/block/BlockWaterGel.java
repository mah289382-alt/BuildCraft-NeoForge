/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.factory.block;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.util.RandomSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import buildcraft.lib.block.BlockBCBase_Neptune;
import buildcraft.lib.misc.SoundUtil;

import buildcraft.factory.BCFactoryItems;

/**
 * <b>Porting note:</b> {@code setSoundType(SoundType.SLIME_BLOCK)} is now configured on the
 * {@link BlockBehaviour.Properties} passed in at registration. {@code getBlockHardness} (per-{@link GelStage}
 * hardness) has no direct replacement - block hardness is fixed via {@code Properties.destroyTime(...)} and is no
 * longer overridable per blockstate, so the stage-dependent hardness has been dropped. {@code getStateFromMeta}/
 * {@code getMetaFromState} (meta variants) have been removed as in {@link BlockPlastic}/{@link
 * buildcraft.core.block.BlockSpring}, and {@code getItemDropped}/{@code quantityDropped} have been merged into
 * {@code getDrops}.
 */
public class BlockWaterGel extends BlockBCBase_Neptune {
    public enum GelStage implements StringRepresentable {
        SPREAD_0(0.3f, true, 3),
        SPREAD_1(0.4f, true, 3),
        SPREAD_2(0.6f, true, 3),
        SPREAD_3(0.8f, true, 3),
        GELLING_0(1.0f, false, 0.6f),
        GELLING_1(1.2f, false, 0.6f),
        GEL(1.5f, false, 0.1f);

        public static final GelStage[] VALUES = values();

        public final SoundType soundType;
        public final String modelName = name().toLowerCase(Locale.ROOT);
        public final boolean spreading;
        public final float hardness;

        GelStage(float pitch, boolean spreading, float hardness) {
            this.soundType = new SoundType(//
                SoundType.SLIME_BLOCK.volume, //
                pitch, //
                SoundEvents.SLIME_BLOCK_BREAK, //
                SoundEvents.SLIME_BLOCK_STEP, //
                SoundEvents.SLIME_BLOCK_PLACE, //
                SoundEvents.SLIME_BLOCK_HIT, //
                SoundEvents.SLIME_BLOCK_FALL//
            );
            this.spreading = spreading;
            this.hardness = hardness;
        }

        @Override
        public String getSerializedName() {
            return modelName;
        }

        public static GelStage fromMeta(int meta) {
            if (meta < 0) {
                return GEL;
            }
            return VALUES[meta % VALUES.length];
        }

        public int getMeta() {
            return ordinal();
        }

        public GelStage next() {
            if (this == SPREAD_0) return SPREAD_1;
            if (this == SPREAD_1) return SPREAD_2;
            if (this == SPREAD_2) return SPREAD_3;
            if (this == SPREAD_3) return GELLING_0;
            if (this == GELLING_0) return GELLING_1;
            return GEL;
        }
    }

    public static final EnumProperty<GelStage> PROP_STAGE = EnumProperty.create("stage", GelStage.class);

    public BlockWaterGel(BlockBehaviour.Properties properties, String id) {
        super(properties, id);
    }

    @Override
    protected void addProperties(StateDefinition.Builder<Block, BlockState> builder) {
        super.addProperties(builder);
        builder.add(PROP_STAGE);
    }

    // Logic

    @Override
    protected void tick(BlockState state, ServerLevel world, BlockPos pos, RandomSource rand) {
        GelStage stage = state.getValue(PROP_STAGE);
        GelStage next = stage.next();
        BlockState nextState = state.setValue(PROP_STAGE, next);
        if (stage.spreading) {
            Deque<BlockPos> openQueue = new ArrayDeque<>();
            Set<BlockPos> seenSet = new HashSet<>();
            List<BlockPos> changeable = new ArrayList<>();
            List<Direction> faces = new ArrayList<>();
            Collections.addAll(faces, Direction.values());
            Collections.shuffle(faces);
            seenSet.add(pos);
            for (Direction face : faces) {
                openQueue.add(pos.relative(face));
            }
            Collections.shuffle(faces);
            int tries = 0;

            while (openQueue.size() > 0 && changeable.size() < 3 && tries < 10_000) {
                BlockPos test = openQueue.removeFirst();

                boolean water = isWater(world, test);
                boolean spreadable = water || canSpread(world, test);

                if (water && world.getBlockState(test).getValue(LiquidBlock.LEVEL) == 0) {
                    changeable.add(test);
                }
                if (spreadable) {
                    Collections.shuffle(faces);
                    for (Direction face : faces) {
                        BlockPos n = test.relative(face);
                        if (seenSet.add(n)) {
                            openQueue.add(n);
                        }
                    }
                }
                tries++;
            }
            final int time = next.spreading ? 200 : 400;
            if (changeable.size() == 3 || world.getRandom().nextDouble() < 0.5) {
                for (BlockPos p : changeable) {
                    world.setBlock(p, nextState, Block.UPDATE_ALL);
                    world.scheduleTick(p, this, rand.nextInt(150) + time);
                }
                world.setBlock(pos, nextState, Block.UPDATE_ALL);
                SoundUtil.playBlockPlace(world, pos);
            }
            world.scheduleTick(pos, this, rand.nextInt(150) + time);
        } else if (stage != next) {
            if (notTouchingWater(world, pos)) {
                world.setBlock(pos, nextState, Block.UPDATE_ALL);
                world.scheduleTick(pos, this, rand.nextInt(150) + 400);
            } else {
                world.scheduleTick(pos, this, rand.nextInt(150) + 600);
            }
        }
    }

    private static boolean notTouchingWater(Level world, BlockPos pos) {
        for (Direction face : Direction.values()) {
            if (isWater(world, pos.relative(face))) {
                return false;
            }
        }
        return true;
    }

    private static boolean isWater(Level world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        return state.getBlock() == Blocks.WATER;
    }

    private boolean canSpread(Level world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        return state.getBlock() == this;
    }

    // Misc

    @Override
    protected SoundType getSoundType(BlockState state) {
        GelStage stage = state.getValue(PROP_STAGE);
        return stage.soundType;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        GelStage stage = state.getValue(PROP_STAGE);
        int count = stage.spreading ? RandomSource.create().nextInt(2) + 1 : 1;
        return Collections.singletonList(new ItemStack(BCFactoryItems.gelledWater.get(), count));
    }
}
