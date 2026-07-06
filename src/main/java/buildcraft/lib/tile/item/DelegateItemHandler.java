/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.tile.item;

import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import buildcraft.api.inventory.IItemHandlerFiltered;

/** <b>Porting note:</b> previously wrapped/implemented the deprecated-for-removal {@code
 * IItemHandlerModifiable}. Migrated to wrap/implement {@code ResourceHandler<ItemResource>} instead - every
 * method here is now a direct 1-to-1 delegation since the new interface's shape (index-based
 * resource/amount/capacity queries plus transactional insert/extract) maps onto the delegate exactly, with no
 * stack-splitting logic of its own to replicate. */
public class DelegateItemHandler implements IItemHandlerFiltered {
    private final ResourceHandler<ItemResource> delegate;

    public DelegateItemHandler(ResourceHandler<ItemResource> delegate) {
        this.delegate = delegate;
    }

    @Override
    public int size() {
        return delegate.size();
    }

    @Override
    public ItemResource getResource(int index) {
        return delegate.getResource(index);
    }

    @Override
    public long getAmountAsLong(int index) {
        return delegate.getAmountAsLong(index);
    }

    @Override
    public long getCapacityAsLong(int index, ItemResource resource) {
        return delegate.getCapacityAsLong(index, resource);
    }

    @Override
    public boolean isValid(int index, ItemResource resource) {
        return delegate.isValid(index, resource);
    }

    @Override
    public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
        return delegate.insert(index, resource, amount, transaction);
    }

    @Override
    public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
        return delegate.extract(index, resource, amount, transaction);
    }

    @Override
    public ItemResource getFilter(int slot) {
        if (delegate instanceof IItemHandlerFiltered filtered) {
            return filtered.getFilter(slot);
        }
        return IItemHandlerFiltered.super.getFilter(slot);
    }
}
