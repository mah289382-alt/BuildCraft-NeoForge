/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.factory.tile;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import javax.annotation.Nullable;

import com.google.common.base.Stopwatch;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Util;
import net.minecraft.util.profiling.ActiveProfiler;
import net.minecraft.util.profiling.ProfileCollector;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import buildcraft.lib.net.MessageContext;
import buildcraft.lib.net.Side;

import buildcraft.api.core.BCDebugging;
import buildcraft.api.core.BCLog;
import buildcraft.api.core.EnumPipePart;
import buildcraft.api.core.SafeTimeTracker;
import buildcraft.api.fuels.BCFluidTags;
import buildcraft.api.mj.IMjReceiver;
import buildcraft.api.mj.MjAPI;

import buildcraft.lib.fluid.Tank;
import buildcraft.lib.misc.AdvancementUtil;
import buildcraft.lib.misc.BlockUtil;
import buildcraft.lib.misc.CapUtil;
import buildcraft.lib.misc.FluidUtilBC;
import buildcraft.lib.misc.NBTUtilBC;
import buildcraft.lib.misc.ProfilerUtil;
import buildcraft.lib.misc.ProfilerUtil.ProfilerEntry;
import buildcraft.lib.misc.VecUtil;
import buildcraft.lib.mj.MjRedstoneBatteryReceiver;
import buildcraft.lib.net.PacketBufferBC;

import buildcraft.core.BCCoreBlocks;
import buildcraft.core.BCCoreConfig;
import buildcraft.core.tile.ITileOilSpring;
import buildcraft.factory.BCFactoryBlocks;

public class TilePump extends TileMiner {
    public static final boolean DEBUG_PUMP = BCDebugging.shouldDebugComplex("factory.pump");

    private static final Direction[] SEARCH_NORMAL = new Direction[] { //
        Direction.UP, Direction.NORTH, Direction.SOUTH, //
        Direction.WEST, Direction.EAST //
    };

    private static final Direction[] SEARCH_GASEOUS = new Direction[] { //
        Direction.DOWN, Direction.NORTH, Direction.SOUTH, //
        Direction.WEST, Direction.EAST //
    };

    record FluidPath(BlockPos thisPos, @Nullable FluidPath parent) {
        public FluidPath and(BlockPos pos) {
            return new FluidPath(pos, this);
        }
    }

    private static final Identifier ADVANCEMENT_DRAIN_ANY
        = Identifier.parse("buildcraftfactory:draining_the_world");

    private static final Identifier ADVANCEMENT_DRAIN_OIL
        = Identifier.parse("buildcraftfactory:oil_platform");

    private final Tank tank = new Tank("tank", 16 * net.neoforged.neoforge.fluids.FluidType.BUCKET_VOLUME, this);
    private boolean queueBuilt = false;
    private final Map<BlockPos, FluidPath> paths = new HashMap<>();
    private final Deque<BlockPos> queue = new ArrayDeque<>();
    private boolean isInfiniteWaterSource;
    private final SafeTimeTracker rebuildDelay = new SafeTimeTracker(30);

    /** The position just below the bottom of the pump tube. */
    private BlockPos targetPos;

    @Nullable
    private BlockPos oilSpringPos;

    public TilePump(BlockPos pos, BlockState state) {
        super(BCFactoryBlocks.TILE_PUMP.get(), pos, state);
        tank.setCanFill(false);
        tankManager.add(tank);
        caps.addCapabilityInstance(CapUtil.CAP_FLUIDS, tank, EnumPipePart.VALUES);
    }

    @Override
    protected IMjReceiver createMjReceiver() {
        return new MjRedstoneBatteryReceiver(battery);
    }

    private void buildQueue() {
        queue.clear();
        paths.clear();
        Fluid queueFluid = null;
        isInfiniteWaterSource = false;
        Set<BlockPos> checked = new HashSet<>();
        List<BlockPos> nextPosesToCheck = new ArrayList<>();
        for (targetPos = pos.below(); !world.isOutsideBuildHeight(targetPos); targetPos = targetPos.below()) {
            if (pos.getY() - targetPos.getY() > BCCoreConfig.miningMaxDepth) {
                break;
            }
            if (BlockUtil.getFluidWithFlowing(world, targetPos) != null) {
                queueFluid = BlockUtil.getFluidWithFlowing(world, targetPos);
                nextPosesToCheck.add(targetPos);
                paths.put(targetPos, new FluidPath(targetPos, null));
                checked.add(targetPos);
                if (BlockUtil.getFluid(world, targetPos) != null) {
                    queue.add(targetPos);
                }
                break;
            }
            if (!world.getBlockState(targetPos).isAir() && world.getBlockState(targetPos).getBlock() != BCFactoryBlocks.tube.get()) {
                break;
            }
        }
        if (nextPosesToCheck.isEmpty() || queueFluid == null) {
            return;
        }

        // Porting note: Profiler.get() just returns the thread-local active filler (normally the no-op
        // InactiveProfiler) - it isn't a results-collecting profiler. To actually read results back out via
        // ProfilerUtil we need a real ActiveProfiler (a ProfileCollector) constructed directly, since this is
        // a one-off debug measurement and not a tick loop registered with Profiler.use(...).
        ProfileCollector debugProf = DEBUG_PUMP ? new ActiveProfiler(Util::getNanos, () -> 0, () -> true) : null;
        ProfilerEntry prof = ProfilerUtil.createEntry(debugProf, null);
        Stopwatch watch = Stopwatch.createStarted();
        prof.push("root");
        buildQueue0(prof, queueFluid, nextPosesToCheck, checked);
        prof.pop();
        watch.stop();
        if (DEBUG_PUMP) {
            ProfilerUtil.logProfilerResults(debugProf, "root", watch.elapsed(TimeUnit.NANOSECONDS));
        }
    }

    private void buildQueue0(
        ProfilerEntry prof, Fluid queueFluid, List<BlockPos> nextPosesToCheck, Set<BlockPos> checked
    ) {
        prof.push("build");
        Direction[] directions = queueFluid.getFluidType().isLighterThanAir() ? SEARCH_GASEOUS : SEARCH_NORMAL;
        boolean isWater
            = !BCCoreConfig.pumpsConsumeWater && FluidUtilBC.areFluidsEqual(queueFluid, Fluids.WATER);
        final int maxLengthSquared = BCCoreConfig.pumpMaxDistance * BCCoreConfig.pumpMaxDistance;
        outer: while (!nextPosesToCheck.isEmpty()) {
            List<BlockPos> nextPosesToCheckCopy = new ArrayList<>(nextPosesToCheck);
            nextPosesToCheck.clear();
            for (BlockPos posToCheck : nextPosesToCheckCopy) {
                int count = 0;
                for (Direction side : directions) {
                    prof.push("check");
                    BlockPos offsetPos = posToCheck.relative(side);
                    if (offsetPos.distSqr(targetPos) > maxLengthSquared) {
                        prof.pop();
                        continue;
                    }
                    boolean isNew = checked.add(offsetPos);
                    prof.pop();
                    if (isNew) {
                        prof.push("push");
                        prof.push("eq_get");
                        Fluid fluidAt = BlockUtil.getFluidWithFlowing(world, offsetPos);
                        prof.popPush("eq_cmp");
                        boolean eq = FluidUtilBC.areFluidsEqual(fluidAt, queueFluid);
                        prof.pop();
                        if (eq) {
                            prof.push("prevPath");
                            FluidPath oldPath = paths.get(posToCheck);
                            prof.popPush("new");
                            FluidPath path = new FluidPath(offsetPos, oldPath);
                            prof.popPush("putNew");
                            paths.put(offsetPos, path);
                            prof.popPush("getFluid");
                            if (BlockUtil.getFluid(world, offsetPos) != null) {
                                prof.popPush("addToQueue");
                                queue.add(offsetPos);
                            }
                            prof.popPush("next");
                            nextPosesToCheck.add(offsetPos);
                            count++;
                            prof.pop();
                        }
                        prof.pop();
                    } else {
                        // We've already tested this block: it *must* be a valid water source
                        count++;
                    }
                }
                if (isWater) {
                    prof.push("water_check");
                    if (count >= 2) {
                        BlockState below = world.getBlockState(posToCheck.below());
                        // Same check as in BlockDynamicLiquid.updateTick:
                        // if that method changes how it checks for adjacent
                        // water sources then this also needs updating
                        Fluid fluidBelow = BlockUtil.getFluidWithoutFlowing(below);
                        // Porting note: BlockState#isSolid() is deprecated, but has no documented direct
                        // replacement (it backs a "legacy solid" flag computed at block registration, used
                        // for broad compatibility heuristics - even vanilla's own blocksMotion() still calls
                        // it internally), so it's kept here rather than guessing at a substitute with
                        // different semantics.
                        @SuppressWarnings("deprecation")
                        boolean belowIsSolid = below.isSolid();
                        if (FluidUtilBC.areFluidsEqual(fluidBelow, Fluids.WATER) || belowIsSolid) {
                            isInfiniteWaterSource = true;
                            prof.pop();
                            break outer;
                        }
                    }
                    prof.pop();
                }
            }
        }
        prof.popPush("oil_spring_search");
        if (isOil(queueFluid)) {
            List<BlockPos> springPositions = new ArrayList<>();
            BlockPos center = VecUtil.replaceValue(getBlockPos(), Axis.Y, 0);
            for (BlockPos spring : BlockPos.betweenClosed(center.offset(-10, 0, -10), center.offset(10, 0, 10))) {
                if (world.getBlockState(spring).getBlock() == BCCoreBlocks.spring.get()) {
                    BlockEntity tile = world.getBlockEntity(spring);
                    if (tile instanceof ITileOilSpring) {
                        springPositions.add(spring);
                    }
                }
            }
            if (!springPositions.isEmpty()) {
                springPositions.sort(Comparator.comparingDouble(pos::distSqr));
                oilSpringPos = springPositions.getFirst();
            }
        }
        prof.pop();
    }

    private static boolean isOil(Fluid queueFluid) {
        // Porting note: checks the buildcraft:oil fluid tag rather than referencing buildcraft.energy's
        // BCEnergyFluids directly - buildcraft.factory must not take a hard compile dependency on that
        // (optional) module. buildcraft.energy populates the tag itself at data-gen time; see
        // buildcraft.energy.data.BCEnergyFluidTagsProvider and buildcraft.api.fuels.BCFluidTags for the other
        // side of this. If buildcraft.energy isn't loaded, the tag is simply empty and this always returns false.
        return queueFluid.is(BCFluidTags.OIL);
    }

    private boolean canDrain(BlockPos blockPos) {
        Fluid fluid = BlockUtil.getFluid(world, blockPos);
        return tank.isEmpty() ? fluid != null : FluidUtilBC.areFluidsEqual(fluid, tank.getFluid().getFluid());
    }

    private void nextPos() {
        while (!queue.isEmpty()) {
            currentPos = queue.removeLast();
            if (canDrain(currentPos)) {
                updateLength();
                return;
            }
        }
        currentPos = null;
        updateLength();
    }

    @Override
    protected BlockPos getTargetPos() {
        if (queue.isEmpty()) {
            return null;
        }
        return targetPos;
    }

    @Override
    public void update() {
        if (!queueBuilt && !world.isClientSide()) {
            buildQueue();
            queueBuilt = true;
        }

        super.update();

        if (!world.isClientSide()) {
            FluidUtilBC.pushFluidAround(world, pos, tank);
        }
    }

    @Override
    public void mine() {
        if (tank.getFluidAmount() > tank.getCapacity() / 2) {
            return;
        }
        long target = 10 * MjAPI.MJ;
        if (currentPos != null && paths.containsKey(currentPos)) {
            progress += (int) battery.extractPower(0, target - progress);
            if (progress < target) {
                return;
            }

            FluidStack drain = BlockUtil.drainBlock(world, currentPos, false);

            drain_attempt: {

                if (drain == null) {
                    if (DEBUG_PUMP) {
                        BCLog.logger.info(
                            "Pump @ {} tried to drain {} but couldn't because no fluid was drained!",
                            getBlockPos(), currentPos
                        );
                    }
                    break drain_attempt;
                }

                BlockPos invalid = getFirstInvalidPointOnPath(currentPos);
                if (invalid != null) {
                    if (DEBUG_PUMP) {
                        BCLog.logger.info(
                            "Pump @ {} tried to drain {} but couldn't because the path stopped at {}!",
                            getBlockPos(), currentPos, invalid
                        );
                    }
                    break drain_attempt;
                } else if (!canDrain(currentPos)) {
                    if (DEBUG_PUMP) {
                        BCLog.logger.info(
                            "Pump @ {} tried to drain {} but couldn't because it couldn't be drained!",
                            getBlockPos(), currentPos
                        );
                    }
                    break drain_attempt;
                }
                tank.fillInternal(drain, true);
                progress = 0;
                isInfiniteWaterSource &= !BCCoreConfig.pumpsConsumeWater;
                if (isInfiniteWaterSource) {
                    isInfiniteWaterSource = FluidUtilBC.areFluidsEqual(drain.getFluid(), Fluids.WATER);
                }
                AdvancementUtil.unlockAdvancement(getOwner().id(), ADVANCEMENT_DRAIN_ANY);
                if (!isInfiniteWaterSource) {
                    BlockUtil.drainBlock(world, currentPos, true);
                    if (isOil(drain.getFluid())) {
                        AdvancementUtil.unlockAdvancement(getOwner().id(), ADVANCEMENT_DRAIN_OIL);
                        if (oilSpringPos != null) {
                            BlockEntity tile = world.getBlockEntity(oilSpringPos);
                            if (tile instanceof ITileOilSpring) {
                                ((ITileOilSpring) tile).onPumpOil(getOwner(), currentPos);
                            }
                        }
                    }
                    paths.remove(currentPos);
                    nextPos();
                }
                return;
            }
            if (!rebuildDelay.markTimeIfDelay(world)) {
                return;
            }
        } else {
            if (currentPos == null && !rebuildDelay.markTimeIfDelay(world)) {
                return;
            }
            if (DEBUG_PUMP) {
                if (currentPos == null) {
                    BCLog.logger.info("Pump @ {} is rebuilding it's queue...", getBlockPos());
                } else {
                    BCLog.logger.info(
                        "Pump @ {} is rebuilding it's queue because we don't have a path for {}",
                        getBlockPos(), currentPos
                    );
                }
            }
        }
        buildQueue();
        nextPos();
    }

    @Nullable
    private BlockPos getFirstInvalidPointOnPath(BlockPos from) {
        FluidPath path = paths.get(from);
        if (path == null) {
            return from;
        }
        do {
            if (BlockUtil.getFluidWithFlowing(world, path.thisPos()) == null) {
                return path.thisPos();
            }
        } while ((path = path.parent()) != null);
        return null;
    }

    // NBT

    @Override
    public void readFromNBT(CompoundTag nbt) {
        super.readFromNBT(nbt);
        oilSpringPos = NBTUtilBC.readBlockPos(nbt.get("oilSpringPos"));
    }

    @Override
    public CompoundTag writeToNBT(CompoundTag nbt) {
        super.writeToNBT(nbt);
        if (oilSpringPos != null) {
            nbt.put("oilSpringPos", NBTUtilBC.writeBlockPos(oilSpringPos));
        }
        return nbt;
    }

    // Networking

    @Override
    public void writePayload(int id, PacketBufferBC buffer, Side side) {
        super.writePayload(id, buffer, side);
        if (side == Side.SERVER) {
            if (id == NET_RENDER_DATA) {
                writePayload(NET_LED_STATUS, buffer, side);
            } else if (id == NET_LED_STATUS) {
                tank.writeToBuffer(buffer);
            }
        }
    }

    @Override
    public void readPayload(int id, PacketBufferBC buffer, Side side, MessageContext ctx) throws IOException {
        super.readPayload(id, buffer, side, ctx);
        if (side == Side.CLIENT) {
            if (id == NET_RENDER_DATA) {
                readPayload(NET_LED_STATUS, buffer, side, ctx);
            } else if (id == NET_LED_STATUS) {
                tank.readFromBuffer(buffer);
            }
        }
    }

    @Override
    public void getDebugInfo(List<String> left, List<String> right, Direction side) {
        super.getDebugInfo(left, right, side);
        left.add("fluid = " + tank.getDebugString());
        left.add("queue size = " + queue.size());
        left.add("infinite = " + isInfiniteWaterSource);
    }

    @Override
    protected long getBatteryCapacity() {
        return 50 * MjAPI.MJ;
    }
}
