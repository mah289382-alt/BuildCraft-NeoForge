/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */
package buildcraft.lib.tile.item;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.core.NonNullList;

import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;

import net.minecraftforge.common.util.INBTSerializable;

import buildcraft.api.core.IStackFilter;
import buildcraft.api.inventory.IItemTransactor;

import buildcraft.lib.inventory.AbstractInvItemTransactor;
import buildcraft.lib.misc.StackUtil;

/** <b>Porting note:</b> previously implemented the now-deprecated-for-removal {@code IItemHandlerModifiable}
 * directly, hand-rolling slot storage/insert/extract logic. Migrated to extend NeoForge's newer {@code
 * ItemStacksResourceHandler} (a {@code ResourceHandler<ItemResource>} backed by a stack list, with built-in
 * transactional insert/extract and snapshot/rollback support), which now does that bookkeeping instead.
 * <p>
 * {@code StackInsertionFunction} (the old configurable per-slot merge/split function) is gone - every real
 * caller in this codebase only ever used it via {@code getInsertionFunction(maxStackSize)}, which is just
 * "clamp to this capacity", already exactly what {@link #getCapacity} expresses in the new model. So instead of
 * carrying an opaque function object, this just tracks an optional {@code maxStackSizeLimit} int directly.
 * <p>
 * {@code net.neoforged.neoforge.transfer}/{@code transfer.item} are {@code @NullMarked} (JSpecify) upstream,
 * but this codebase doesn't use JSpecify annotations elsewhere - adopting it package-wide is out of scope for
 * this port, so the resulting "override doesn't repeat the @NullMarked contract" nags are suppressed here
 * rather than mixing annotation systems for just this one class (same choice already made for {@code Tank}). */
@SuppressWarnings("NullableProblems")
public class ItemHandlerSimple extends ItemStacksResourceHandler
    implements IItemHandlerAdv, IItemTransactor, INBTSerializable<CompoundTag> {
    // Function-called stuff (helpers etc)
    private StackInsertionChecker checker;
    /** -1 means "no override, use the item's own max stack size", matching the old default inserter. */
    private int maxStackSizeLimit = -1;

    @Nullable
    private StackChangeCallback callback;

    public ItemHandlerSimple(int size) {
        this(size, (unusedSlot, unusedStack) -> true, null);
    }

    public ItemHandlerSimple(int size, int maxStackSize) {
        this(size);
        setLimitedInsertor(maxStackSize);
    }

    public ItemHandlerSimple(int size, @Nullable StackChangeCallback callback) {
        this(size, (unusedSlot, unusedStack) -> true, callback);
    }

    public ItemHandlerSimple(int size, StackInsertionChecker checker, @Nullable StackChangeCallback callback) {
        super(size);
        this.checker = checker;
        this.callback = callback;
    }

    public void setChecker(StackInsertionChecker checker) {
        this.checker = checker;
    }

    public void setLimitedInsertor(int maxStackSize) {
        this.maxStackSizeLimit = maxStackSize;
    }

    public void setCallback(@Nullable StackChangeCallback callback) {
        this.callback = callback;
    }

    public CompoundTag serializeNBT() {
        CompoundTag nbt = new CompoundTag();
        ListTag list = new ListTag();
        for (ItemStack stack : copyToList()) {
            Tag tag = ItemStack.OPTIONAL_CODEC.encodeStart(NbtOps.INSTANCE, stack).getOrThrow();
            list.add(tag);
        }
        nbt.put("items", list);
        return nbt;
    }

    public void deserializeNBT(CompoundTag nbt) {
        ListTag list = nbt.getListOrEmpty("items");
        NonNullList<ItemStack> newStacks = NonNullList.withSize(size(), StackUtil.EMPTY);
        for (int i = 0; i < list.size() && i < newStacks.size(); i++) {
            newStacks.set(i, ItemStack.OPTIONAL_CODEC.parse(NbtOps.INSTANCE, list.get(i)).result().orElse(ItemStack.EMPTY));
        }
        setStacks(newStacks);
    }

    /** @return the current contents of the given slot as an {@link ItemStack} - a convenience wrapper around
     *          {@link #getResource}/{@link #getAmountAsInt} for callers that still think in terms of stacks. */
    @Nonnull
    public ItemStack getStackInSlot(int slot) {
        if (slot < 0 || slot >= size()) return StackUtil.EMPTY;
        return getResource(slot).toStack(getAmountAsInt(slot));
    }

    /** Directly overwrites a slot's contents, bypassing {@link #isValid}/capacity checks - matches the old
     * {@code IItemHandlerModifiable#setStackInSlot}'s unconditional-overwrite semantics. */
    public void setStackInSlot(int slot, @Nonnull ItemStack stack) {
        if (slot < 0 || slot >= size()) {
            throw new IndexOutOfBoundsException("Slot index out of range: " + slot);
        }
        ItemStack before = getStackInSlot(slot);
        set(slot, ItemResource.of(stack), stack.getCount());
        if (callback != null) {
            callback.onStackChange(this, slot, before, AbstractInvItemTransactor.asValid(stack));
        }
    }

    @Override
    public boolean isValid(int index, ItemResource resource) {
        if (index < 0 || index >= size() || resource.isEmpty()) {
            return false;
        }
        return checker.canSet(index, resource.toStack(1));
    }

    @Override
    protected int getCapacity(int index, ItemResource resource) {
        int itemMax = resource.isEmpty() ? Item.ABSOLUTE_MAX_STACK_SIZE
            : Math.min(resource.getMaxStackSize(), Item.ABSOLUTE_MAX_STACK_SIZE);
        return maxStackSizeLimit < 0 ? itemMax : Math.min(maxStackSizeLimit, itemMax);
    }

    @Override
    protected void onContentsChanged(int index, ItemStack previousContents) {
        if (callback != null) {
            callback.onStackChange(this, index, previousContents, getStackInSlot(index));
        }
    }

    public final boolean canSet(int slot, @Nonnull ItemStack stack) {
        return isValid(slot, ItemResource.of(stack));
    }

    // ---- buildcraft.api.inventory.IItemTransactor (BuildCraft's own, non-transactional transfer API) ----

    @Nonnull
    protected ItemStack insert(int slot, @Nonnull ItemStack stack, boolean simulate) {
        if (slot < 0 || slot >= size() || stack.isEmpty()) {
            return stack;
        }
        ItemResource resource = ItemResource.of(stack);
        if (!isValid(slot, resource)) {
            return stack;
        }
        ItemStack current = getStackInSlot(slot);
        if (!current.isEmpty() && !StackUtil.canMerge(current, stack)) {
            return stack;
        }
        int currentAmount = current.getCount();
        int inserted = Math.min(stack.getCount(), getCapacity(slot, resource) - currentAmount);
        if (inserted <= 0) {
            return stack;
        }
        if (!simulate) {
            set(slot, resource, currentAmount + inserted);
            if (callback != null) {
                callback.onStackChange(this, slot, current, getStackInSlot(slot));
            }
        }
        ItemStack leftOver = stack.copy();
        leftOver.shrink(inserted);
        return leftOver;
    }

    @Nonnull
    protected ItemStack extract(int slot, IStackFilter filter, int min, int max, boolean simulate) {
        if (slot < 0 || slot >= size()) return StackUtil.EMPTY;
        if (min <= 0) min = 1;
        if (max < min) return StackUtil.EMPTY;
        ItemStack current = getStackInSlot(slot);
        if (current.isEmpty() || current.getCount() < min || !filter.matches(current)) {
            return StackUtil.EMPTY;
        }
        ItemStack currentCopy = current.copy();
        ItemStack split = currentCopy.split(max);
        if (!simulate) {
            set(slot, ItemResource.of(currentCopy), currentCopy.getCount());
            if (callback != null) {
                callback.onStackChange(this, slot, current, getStackInSlot(slot));
            }
        }
        return split;
    }

    /** @return true if the given slot is empty. Kept public (matching the old {@code IItemHandler.getSlots()}'s
     * own visibility) since many tiles across this codebase call this directly, not just the internal
     * {@link #transactorDelegate}. */
    public boolean isEmpty(int slot) {
        if (slot < 0 || slot >= size()) return true;
        return getResource(slot).isEmpty();
    }

    /** @return the number of slots in this handler - equivalent to {@link #size()}, kept under its old (1.12
     * {@code IItemHandler}) name since many tiles across this codebase still call it directly. */
    public int getSlots() {
        return size();
    }

    @Override
    public String toString() {
        return "ItemHandlerSimple " + copyToList();
    }

    /** Implements {@link IItemTransactor}, BuildCraft's own simulate/commit transfer API - a completely
     * separate, non-transactional concern from the {@code ResourceHandler<ItemResource>} this class also
     * implements. {@code AbstractInvItemTransactor} can't be extended directly alongside {@code
     * ItemStacksResourceHandler} (no multiple inheritance of classes), so its slot-iteration logic is reused
     * via a private delegate instance instead, with {@link IItemTransactor}'s 2 abstract methods forwarded to
     * it directly so existing callers can keep treating a {@code ItemHandlerSimple} as an
     * {@code IItemTransactor} without any change at their end. */
    private final AbstractInvItemTransactor transactorDelegate = new AbstractInvItemTransactor() {
        @Override
        @Nonnull
        protected ItemStack insert(int slot, @Nonnull ItemStack stack, boolean simulate) {
            return ItemHandlerSimple.this.insert(slot, stack, simulate);
        }

        @Override
        @Nonnull
        protected ItemStack extract(int slot, IStackFilter filter, int min, int max, boolean simulate) {
            return ItemHandlerSimple.this.extract(slot, filter, min, max, simulate);
        }

        @Override
        protected int getSlots() {
            return ItemHandlerSimple.this.getSlots();
        }

        @Override
        protected boolean isEmpty(int slot) {
            return ItemHandlerSimple.this.isEmpty(slot);
        }
    };

    @Override
    @Nonnull
    public ItemStack insert(@Nonnull ItemStack stack, boolean allOrNone, boolean simulate) {
        return transactorDelegate.insert(stack, allOrNone, simulate);
    }

    @Override
    @Nonnull
    public ItemStack extract(@Nullable IStackFilter filter, int min, int max, boolean simulate) {
        return transactorDelegate.extract(filter, min, max, simulate);
    }
}
