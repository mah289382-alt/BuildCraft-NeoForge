/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.misc;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.core.registries.BuiltInRegistries;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.resource.ResourceStack;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import buildcraft.api.core.IFluidHandlerAdv;
import buildcraft.lib.fluid.Tank;

/** <b>Porting note (Forge 1.12.2 -> NeoForge 1.21+):</b> {@code FluidStack} is now non-null ({@code FluidStack.EMPTY}
 * instead of {@code null}), and {@code FluidStack.amount}/{@code isFluidEqual} -> {@code getAmount()}/
 * {@code FluidStack.isSameFluidSameComponents}. {@code net.minecraftforge.fluids.Fluid} ->
 * {@code net.minecraft.world.level.material.Fluid}.
 * <p>
 * <b>Porting note (transfer API):</b> {@code IFluidHandler}/{@code IFluidHandlerItem}/old {@code FluidUtil} are
 * gone - {@link #move}/{@link #onTankActivated} now work against {@code ResourceHandler<FluidResource>} and
 * delegate to NeoForge's newer {@code net.neoforged.neoforge.transfer.fluid.FluidUtil}, which already
 * implements exactly this bidirectional bucket&lt;-&gt;handler interaction pattern (built on {@code
 * ItemAccess}/{@code Capabilities.Fluid.ITEM}/{@code ResourceHandlerUtil}). */
public class FluidUtilBC {

    public static void pushFluidAround(BlockGetter world, BlockPos pos, Tank tank) {
        FluidStack potential = tank.drain(tank.getFluidAmount(), false);
        int drained = 0;
        if (potential.isEmpty() || potential.getAmount() <= 0) {
            return;
        }
        FluidStack working = potential.copy();
        for (Direction side : Direction.values()) {
            if (potential.getAmount() <= 0) {
                break;
            }
            BlockEntity target = world.getBlockEntity(pos.relative(side));
            if (target == null) {
                continue;
            }
            IFluidHandlerAdv handler = CapUtil.getCapability(target, CapUtil.CAP_FLUIDS, side.getOpposite());
            if (handler != null) {
                int used;
                try (Transaction tx = Transaction.openRoot()) {
                    used = handler.insert(FluidResource.of(potential), potential.getAmount(), tx);
                    tx.commit();
                }

                if (used > 0) {
                    drained += used;
                    potential.shrink(used);
                }
            }
        }
        if (drained > 0) {
            FluidStack actuallyDrained = tank.drain(drained, true);
            if (actuallyDrained.isEmpty() || actuallyDrained.getAmount() != drained) {
                String strWorking = StringUtilBC.fluidToString(working);
                String strActual = StringUtilBC.fluidToString(actuallyDrained);
                throw new IllegalStateException("Bad tank! Could drain " + strWorking + " but only drained " + strActual
                    + "( tank " + tank.getClass() + ")");
            }
        }
    }

    public static List<FluidStack> mergeSameFluids(List<FluidStack> fluids) {
        List<FluidStack> stacks = new ArrayList<>();
        fluids.forEach(toAdd -> {
            boolean found = false;
            for (FluidStack stack : stacks) {
                if (FluidStack.isSameFluidSameComponents(stack, toAdd)) {
                    stack.grow(toAdd.getAmount());
                    found = true;
                }
            }
            if (!found) {
                stacks.add(toAdd.copy());
            }
        });
        return stacks;
    }

    public static boolean areFluidStackEqual(FluidStack a, FluidStack b) {
        return FluidStack.isSameFluidSameComponents(a, b) && a.getAmount() == b.getAmount();
    }

    public static boolean areFluidsEqual(Fluid a, Fluid b) {
        if (a == null || b == null) {
            return a == b;
        }
        return BuiltInRegistries.FLUID.getKey(a).equals(BuiltInRegistries.FLUID.getKey(b));
    }

    /** @return The fluidstack that was moved, or null if no fluid was moved. */
    @Nullable
    public static FluidStack move(ResourceHandler<FluidResource> from, ResourceHandler<FluidResource> to) {
        return move(from, to, Integer.MAX_VALUE);
    }

    /** @param max The maximum amount of fluid to move.
     * @return The fluidstack that was moved, or null if no fluid was moved.
     *
     * <p><b>Porting note:</b> previously hand-rolled a simulate-then-execute dance against the old {@code
     * IFluidHandler}, with a special case for {@code IFluidHandlerAdv}'s filtered drain (used to pick a fluid
     * that {@code to} could actually accept, rather than just whatever's first in {@code from}). NeoForge's own
     * {@code ResourceHandlerUtil.moveFirst} already does exactly this - it tries each resource in {@code from}
     * in turn and moves the first one that successfully transfers, within a single transaction. */
    @Nullable
    public static FluidStack move(ResourceHandler<FluidResource> from, ResourceHandler<FluidResource> to, int max) {
        if (from == null || to == null) {
            return null;
        }
        ResourceStack<FluidResource> moved;
        try (Transaction tx = Transaction.openRoot()) {
            moved = ResourceHandlerUtil.moveFirst(from, to, f -> true, max, tx);
            if (moved == null) {
                return null;
            }
            tx.commit();
        }
        return moved.resource().toStack(moved.amount());
    }

    /** <b>Porting note:</b> previously hand-rolled bucket&lt;-&gt;handler interaction against the old {@code
     * IFluidHandlerItem}/{@code FluidUtil.getFluidHandler(ItemStack)}, manually replacing/shrinking the held
     * item and re-broadcasting inventory changes. NeoForge's newer {@code
     * net.neoforged.neoforge.transfer.fluid.FluidUtil#interactWithFluidHandler} already implements this exact
     * "try fill from item, else try drain into item" pattern - including correctly mutating the held item
     * stack (e.g. swapping a filled bucket in for an empty one) and playing the fill/empty sound - so this now
     * just delegates to it directly. */
    public static boolean onTankActivated(Player player, BlockPos pos, InteractionHand hand,
        ResourceHandler<FluidResource> fluidHandler) {
        ItemStack held = player.getItemInHand(hand);
        if (held.isEmpty()) {
            return false;
        }
        Level world = player.level();
        if (world.isClientSide()) {
            return true;
        }
        return FluidUtil.interactWithFluidHandler(player, hand, pos, fluidHandler, null);
    }
}
