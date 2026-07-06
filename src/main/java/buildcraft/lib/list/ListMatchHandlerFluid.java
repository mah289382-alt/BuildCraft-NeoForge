/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.list;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import buildcraft.api.lists.ListMatchHandler;

import buildcraft.lib.misc.StackUtil;

/** <b>Porting note:</b> {@code Item.REGISTRY} → {@link BuiltInRegistries#ITEM}; {@code Item#getSubItems} (1.12
 * metadata-variant enumeration) is gone - every variant is already its own registered {@link Item}, so this just
 * tries each registered item's own default stack directly.
 * <p>
 * {@code FluidUtil.getFluidHandler(ItemStack)} (returning {@code Optional<IFluidHandlerItem>}) and {@code
 * getFluidContained} are gone with the deprecated-for-removal {@code IFluidHandler} family. Real modern
 * equivalents: {@link ItemAccess#forStack}/{@code Capabilities.Fluid.ITEM} for a {@code
 * ResourceHandler<FluidResource>} view of a stack (nullable, no {@code Optional} wrapper - and it mutates the
 * given stack in place rather than needing a separate {@code getContainer()} call), and {@code
 * FluidUtil#getFirstStackContained} for the contained-fluid lookup (returns {@code FluidStack.EMPTY} rather
 * than an empty {@code Optional}). {@code FluidStack#isFluidEqual} → static {@code FluidStack.isSameFluid}. */
public class ListMatchHandlerFluid extends ListMatchHandler {
    private static final List<ItemStack> clientExampleHolders = new ArrayList<>();
    private static boolean isBuilt = false;

    @Nullable
    private static ResourceHandler<FluidResource> fluidHandlerOf(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        return ItemAccess.forStack(stack).getCapability(Capabilities.Fluid.ITEM);
    }

    private static void buildClientExampleList() {
        if (isBuilt) {
            return;
        }
        isBuilt = true;
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack toTry = new ItemStack(item);
            ResourceHandler<FluidResource> fluidHandler = fluidHandlerOf(toTry);
            if (fluidHandler == null) {
                continue;
            }
            try (Transaction tx = Transaction.openRoot()) {
                FluidResource resource = fluidHandler.getResource(0);
                if (resource.isEmpty() || fluidHandler.extract(0, resource, 1, tx) <= 0) {
                    clientExampleHolders.add(toTry);
                }
            }
        }
    }

    @Override
    public boolean matches(Type type, @Nonnull ItemStack stack, @Nonnull ItemStack target, boolean precise) {
        if (type == Type.TYPE) {
            ItemStack emptyStack = stack.copy();
            ItemStack emptyTarget = target.copy();
            ResourceHandler<FluidResource> fluidHandlerStack = fluidHandlerOf(emptyStack);
            ResourceHandler<FluidResource> fluidHandlerTarget = fluidHandlerOf(emptyTarget);

            if (fluidHandlerStack != null && fluidHandlerTarget != null) {
                // check to make sure that both of the stacks can contain fluid
                try (Transaction tx = Transaction.openRoot()) {
                    FluidResource res = fluidHandlerStack.getResource(0);
                    if (!res.isEmpty()) {
                        fluidHandlerStack.extract(0, res, Integer.MAX_VALUE, tx);
                    }
                    res = fluidHandlerTarget.getResource(0);
                    if (!res.isEmpty()) {
                        fluidHandlerTarget.extract(0, res, Integer.MAX_VALUE, tx);
                    }
                    tx.commit();
                }
                if (StackUtil.isMatchingItem(emptyStack, emptyTarget, true, true)) {
                    return true;
                }
            }
        } else if (type == Type.MATERIAL) {
            FluidStack fStack = FluidUtil.getFirstStackContained(stack);
            FluidStack fTarget = FluidUtil.getFirstStackContained(target);
            if (!fStack.isEmpty() && !fTarget.isEmpty()) {
                return FluidStack.isSameFluid(fStack, fTarget);
            }
        }
        return false;
    }

    @Override
    public boolean isValidSource(Type type, @Nonnull ItemStack stack) {
        if (type == Type.TYPE) {
            return fluidHandlerOf(stack) != null;
        } else if (type == Type.MATERIAL) {
            return !FluidUtil.getFirstStackContained(stack).isEmpty();
        }
        return false;
    }

    @Override
    public NonNullList<ItemStack> getClientExamples(Type type, @Nonnull ItemStack stack) {
        buildClientExampleList();
        if (type == Type.MATERIAL) {
            FluidStack fStack = FluidUtil.getFirstStackContained(stack);
            if (!fStack.isEmpty()) {
                NonNullList<ItemStack> examples = NonNullList.create();

                for (ItemStack potentialHolder : clientExampleHolders) {
                    potentialHolder = potentialHolder.copy();
                    ResourceHandler<FluidResource> fluidHandler = fluidHandlerOf(potentialHolder);
                    if (fluidHandler == null) {
                        continue;
                    }
                    boolean accepted;
                    try (Transaction tx = Transaction.openRoot()) {
                        int filled = fluidHandler.insert(FluidResource.of(fStack), fStack.getAmount(), tx);
                        accepted = filled > 0;
                        if (accepted) {
                            tx.commit();
                        }
                    }
                    if (!accepted) {
                        // Simulated only - matches the original's drain(fStack, SIMULATE) check, which never
                        // actually mutated the example holder.
                        try (Transaction tx = Transaction.openRoot()) {
                            accepted = fluidHandler.extract(FluidResource.of(fStack), fStack.getAmount(), tx) > 0;
                        }
                    }
                    if (accepted) {
                        examples.add(potentialHolder);
                    }
                }
                return examples;
            }
        } else if (type == Type.TYPE) {
            ItemStack copy = stack.copy();
            ResourceHandler<FluidResource> fluidHandler = fluidHandlerOf(copy);

            if (fluidHandler != null) {
                NonNullList<ItemStack> examples = NonNullList.create();
                examples.add(stack);
                FluidResource containedResource;
                int containedAmount;
                try (Transaction tx = Transaction.openRoot()) {
                    containedResource = fluidHandler.getResource(0);
                    containedAmount = containedResource.isEmpty() ? 0
                        : fluidHandler.extract(0, containedResource, Integer.MAX_VALUE, tx);
                    tx.commit();
                }
                if (containedAmount > 0) {
                    examples.add(copy);
                    for (ItemStack potential : clientExampleHolders) {
                        ItemStack potentialCopy = potential.copy();
                        ResourceHandler<FluidResource> potentialHolder = fluidHandlerOf(potentialCopy);
                        if (potentialHolder != null) {
                            try (Transaction tx = Transaction.openRoot()) {
                                int filled = potentialHolder.insert(containedResource, containedAmount, tx);
                                if (filled > 0) {
                                    tx.commit();
                                    examples.add(potentialCopy);
                                }
                            }
                        }
                    }
                }
                return examples;
            }
        }
        return null;
    }
}
