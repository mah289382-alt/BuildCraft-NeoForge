/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.inventory;

import javax.annotation.Nonnull;

import net.minecraft.world.item.ItemStack;

import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import buildcraft.api.core.IStackFilter;

import buildcraft.lib.misc.StackUtil;

/** Wraps a plain {@code ResourceHandler<ItemResource>} (one that doesn't already implement BuildCraft's own
 * {@link buildcraft.api.inventory.IItemTransactor}, e.g. a foreign mod's capability) into an
 * {@code IItemTransactor}, BuildCraft's simulate/commit-based transfer API.
 * <p>
 * <b>Porting note:</b> previously wrapped the deprecated-for-removal {@code IItemHandler} directly. The new
 * {@code ResourceHandler} is transactional - every {@code insert}/{@code extract} call needs a
 * {@code TransactionContext} and only takes effect if committed - so each call here opens its own root
 * transaction, committing it only when {@code simulate} is {@code false}. */
public final class ItemHandlerWrapper extends AbstractInvItemTransactor {
    private final ResourceHandler<ItemResource> wrapped;

    public ItemHandlerWrapper(ResourceHandler<ItemResource> handler) {
        this.wrapped = handler;
    }

    @Nonnull
    @Override
    protected ItemStack insert(int slot, @Nonnull ItemStack stack, boolean simulate) {
        if (stack.isEmpty()) {
            return stack;
        }
        ItemResource resource = ItemResource.of(stack);
        try (Transaction tx = Transaction.openRoot()) {
            int inserted = wrapped.insert(slot, resource, stack.getCount(), tx);
            if (!simulate) {
                tx.commit();
            }
            if (inserted <= 0) {
                return stack;
            }
            ItemStack leftOver = stack.copy();
            leftOver.shrink(inserted);
            return leftOver;
        }
    }

    @Nonnull
    @Override
    protected ItemStack extract(int slot, IStackFilter filter, int min, int max, boolean simulate) {
        if (min <= 0) min = 1;
        if (max < min) return StackUtil.EMPTY;
        ItemResource resource = wrapped.getResource(slot);
        if (resource.isEmpty()) return StackUtil.EMPTY;
        int currentAmount = wrapped.getAmountAsInt(slot);
        if (currentAmount < min) return StackUtil.EMPTY;
        if (!filter.matches(resource.toStack(1))) return StackUtil.EMPTY;
        try (Transaction tx = Transaction.openRoot()) {
            int extracted = wrapped.extract(slot, resource, max, tx);
            if (extracted < min) {
                return StackUtil.EMPTY;
            }
            if (!simulate) {
                tx.commit();
            }
            return resource.toStack(extracted);
        }
    }

    @Override
    protected int getSlots() {
        return wrapped.size();
    }

    @Override
    protected boolean isEmpty(int slot) {
        return wrapped.getResource(slot).isEmpty();
    }
}
