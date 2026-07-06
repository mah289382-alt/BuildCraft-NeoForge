/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.factory.tile;

import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.Fluid;

import buildcraft.api.core.EnumPipePart;
import buildcraft.api.core.SafeTimeTracker;
import buildcraft.api.mj.IMjReceiver;

import buildcraft.lib.inventory.AutomaticProvidingTransactor;
import buildcraft.lib.misc.BlockUtil;
import buildcraft.lib.misc.CapUtil;
import buildcraft.lib.misc.InventoryUtil;
import buildcraft.lib.mj.MjBatteryReceiver;
import buildcraft.lib.world.WorldEventListenerAdapter;
import buildcraft.lib.world.WorldEventListeners;

import buildcraft.core.BCCoreConfig;
import buildcraft.factory.BCFactoryBlocks;

public class TileMiningWell extends TileMiner {
    private boolean shouldCheck = true;
    private final SafeTimeTracker tracker = new SafeTimeTracker(256);
    private final WorldEventListenerAdapter worldEventListener = (world, pos) -> {
        if (pos.getX() == TileMiningWell.this.pos.getX() &&
            pos.getY() <= TileMiningWell.this.pos.getY() &&
            pos.getZ() == TileMiningWell.this.pos.getZ()) {
            shouldCheck = true;
        }
    };

    public TileMiningWell(BlockPos pos, BlockState state) {
        super(BCFactoryBlocks.TILE_MINING_WELL.get(), pos, state);
        caps.addCapabilityInstance(CapUtil.CAP_ITEM_TRANSACTOR, AutomaticProvidingTransactor.INSTANCE, EnumPipePart.VALUES);
    }

    @Override
    protected void mine() {
        if (currentPos != null && canBreak()) {
            shouldCheck = true;
            long target = BlockUtil.computeBlockBreakPower(world, currentPos);
            progress += battery.extractPower(0, target - progress);
            if (progress >= target) {
                progress = 0;
                ((ServerLevel) world).destroyBlockProgress(currentPos.hashCode(), currentPos, -1);
                BlockUtil.breakBlockAndGetDrops(
                    (ServerLevel) world,
                    currentPos,
                    new ItemStack(Items.DIAMOND_PICKAXE),
                    getOwner()
                ).ifPresent(stacks ->
                    stacks.forEach(stack -> InventoryUtil.addToBestAcceptor(world, pos, null, stack))
                );
                nextPos();
            } else {
                if (!world.getBlockState(currentPos).isAir()) {
                    ((ServerLevel) world).destroyBlockProgress(currentPos.hashCode(), currentPos, (int) ((progress * 9) / target));
                }
            }
        } else if (shouldCheck || tracker.markTimeIfDelay(world)) {
            nextPos();
            if (currentPos == null) {
                shouldCheck = false;
            }
        }
    }

    private boolean canBreak() {
        if (world.getBlockState(currentPos).isAir() || BlockUtil.isUnbreakableBlock(world, currentPos, getOwner())) {
            return false;
        }

        Fluid fluid = BlockUtil.getFluidWithFlowing(world, currentPos);
        return fluid == null || fluid.getFluidType().getViscosity() <= 1000;
    }

    private void nextPos() {
        currentPos = pos;
        while (true) {
            currentPos = currentPos.below();
            if (world.isOutsideBuildHeight(currentPos)) {
                break;
            }
            if (pos.getY() - currentPos.getY() > BCCoreConfig.miningMaxDepth) {
                break;
            }
            if (canBreak()) {
                updateLength();
                return;
            } else if (!world.getBlockState(currentPos).isAir() && world.getBlockState(currentPos).getBlock() != BCFactoryBlocks.tube.get()) {
                break;
            }
        }
        currentPos = null;
        updateLength();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!world.isClientSide()) {
            WorldEventListeners.register(world, worldEventListener);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (world != null && !world.isClientSide()) {
            WorldEventListeners.unregister(world, worldEventListener);
            if (currentPos != null) {
                ((ServerLevel) world).destroyBlockProgress(currentPos.hashCode(), currentPos, -1);
            }
        }
    }

    @Override
    protected IMjReceiver createMjReceiver() {
        return new MjBatteryReceiver(battery);
    }
}
