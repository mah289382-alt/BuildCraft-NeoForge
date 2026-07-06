/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.tile.craft;

import java.util.List;
import java.util.Objects;

import javax.annotation.Nullable;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;

import net.minecraft.core.NonNullList;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.StackedItemContents;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.Level;

import buildcraft.lib.inventory.filter.ArrayStackFilter;
import buildcraft.lib.misc.CraftingUtil;
import buildcraft.lib.misc.InventoryUtil;
import buildcraft.lib.misc.ItemStackKey;
import buildcraft.lib.tile.TileBC_Neptune;
import buildcraft.lib.tile.item.ItemHandlerSimple;

/** <b>Porting note:</b> {@code CraftingContainer} (1.12, a concrete class - this used to {@code extend} it and
 * call {@code super(menu, width, height)}) is an <i>interface</i> in this MC version, extending the vanilla
 * {@code Container} interface directly - there's no menu/constructor relationship to preserve at all, so this
 * class now implements {@code CraftingContainer} directly with its own backing {@code NonNullList<ItemStack>}.
 * {@code getSizeInventory}/{@code getStackInSlot}/{@code setInventorySlotContents}/{@code decrStackSize}/{@code
 * removeStackFromSlot} (1.12 {@code IInventory}) -&gt; {@code getContainerSize}/{@code getItem}/{@code setItem}/
 * {@code removeItem}/{@code removeItemNoUpdate} ({@code Container}). {@code Recipe} became generic over {@code
 * RecipeInput} - for a crafting-table-style recipe this is {@code CraftingInput}, obtained via {@code
 * CraftingContainer}'s own {@code asCraftInput()} default method; {@code getCraftingResult}/{@code
 * getIngredients} -&gt; {@code assemble}/{@code placementInfo().ingredients()}. {@code ItemStack.areItemsEqual}/
 * {@code areItemStackTagsEqual} -&gt; {@code ItemStack.isSameItemSameComponents}. */
public class WorkbenchCrafting implements CraftingContainer {
    enum EnumRecipeType {
        INGREDIENTS,
        EXACT_STACKS
    }

    private final int width, height;
    private final NonNullList<ItemStack> items;

    private final TileBC_Neptune tile;
    private final ItemHandlerSimple invBlueprint;
    private final ItemHandlerSimple invMaterials;
    private final ItemHandlerSimple invResult;
    private boolean isBlueprintDirty = true;
    private boolean areMaterialsDirty = true;
    private boolean cachedHasRequirements = false;

    @Nullable
    private CraftingRecipe currentRecipe;
    private ItemStack assumedResult = ItemStack.EMPTY;

    private EnumRecipeType recipeType = null;

    public WorkbenchCrafting(int width, int height, TileBC_Neptune tile, ItemHandlerSimple invBlueprint,
        ItemHandlerSimple invMaterials, ItemHandlerSimple invResult) {
        this.width = width;
        this.height = height;
        this.items = NonNullList.withSize(width * height, ItemStack.EMPTY);
        this.tile = tile;
        this.invBlueprint = invBlueprint;
        if (invBlueprint.size() < this.getContainerSize()) {
            throw new IllegalArgumentException("Passed blueprint has a smaller size than width * height! ( expected "
                + getContainerSize() + ", got " + invBlueprint.size() + ")");
        }
        this.invMaterials = invMaterials;
        this.invResult = invResult;
    }

    // CraftingContainer / Container

    @Override
    public int getWidth() {
        return width;
    }

    @Override
    public int getHeight() {
        return height;
    }

    @Override
    public List<ItemStack> getItems() {
        return items;
    }

    @Override
    public int getContainerSize() {
        return items.size();
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) return false;
        }
        return true;
    }

    @Override
    public ItemStack getItem(int index) {
        return isBlueprintDirty ? invBlueprint.getStackInSlot(index) : items.get(index);
    }

    @Override
    public void setItem(int index, ItemStack stack) {
        items.set(index, stack);
    }

    @Override
    public ItemStack removeItem(int index, int count) {
        return ContainerHelper.removeItem(items, index, count);
    }

    @Override
    public ItemStack removeItemNoUpdate(int index) {
        return ContainerHelper.takeItem(items, index);
    }

    @Override
    public void setChanged() {
        // No-op - this is a private, internal crafting buffer, not displayed to any player.
    }

    @Override
    public void clearContent() {
        items.clear();
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public void fillStackedContents(StackedItemContents contents) {
        for (ItemStack stack : items) {
            contents.accountSimpleStack(stack);
        }
    }

    public ItemStack getAssumedResult() {
        return assumedResult;
    }

    public void onInventoryChange(ItemHandlerSimple inv) {
        if (inv == invBlueprint) {
            isBlueprintDirty = true;
        } else if (inv == invMaterials) {
            areMaterialsDirty = true;
        }
    }

    /** @return True if anything changed, false otherwise */
    public boolean tick() {
        Level level = Objects.requireNonNull(tile.getLevel(),
            "Can't tick a WorkbenchCrafting before its tile has been placed in a level!");
        if (level.isClientSide()) {
            throw new IllegalStateException("Never call this on the client side!");
        }
        if (isBlueprintDirty) {
            currentRecipe = CraftingUtil.findMatchingRecipe(this, level);
            if (currentRecipe == null) {
                assumedResult = ItemStack.EMPTY;
                recipeType = null;
            } else {
                assumedResult = currentRecipe.assemble(this.asCraftInput());
                recipeType = currentRecipe.placementInfo().ingredients().isEmpty()
                    ? EnumRecipeType.EXACT_STACKS : EnumRecipeType.INGREDIENTS;
            }
            isBlueprintDirty = false;
            return true;
        }
        return false;
    }

    /** @return True if {@link #craft()} might return true, or false if {@link #craft()} will definitely return
     *         false. */
    public boolean canCraft() {
        if (currentRecipe == null || isBlueprintDirty) {
            return false;
        }
        if (!invResult.canFullyAccept(assumedResult)) {
            return false;
        }
        if (areMaterialsDirty) {
            areMaterialsDirty = false;
            switch (recipeType) {
                // TODO: INGREDIENTS should use a dedicated hasIngredients() check - currently falls through
                // to the same exact-stacks check as EXACT_STACKS (matches the original, never-implemented
                // behaviour, not a regression introduced here).
                case INGREDIENTS, EXACT_STACKS -> cachedHasRequirements = hasExactStacks();
                default -> throw new IllegalStateException("Unknown recipe type " + recipeType);
            }
        }
        return cachedHasRequirements;
    }

    /** Attempts to craft a single item. Assumes that {@link #canCraft()} has been called in the same tick, without any
     * modifications happening to the
     *
     * @return True if the crafting happened, false otherwise. *
     * @throws IllegalStateException if {@link #canCraft()} hasn't been called before, or something changed in the
     *             meantime. */
    public boolean craft() throws IllegalStateException {
        if (isBlueprintDirty) {
            return false;
        }

        // TODO: INGREDIENTS should use a dedicated craftByIngredients() - currently falls through to the
        // same exact-craft path as EXACT_STACKS (matches the original, never-implemented behaviour).
        return switch (recipeType) {
            case INGREDIENTS, EXACT_STACKS -> craftExact();
            default -> throw new IllegalStateException("Unknown recipe type " + recipeType);
        };
    }

    private boolean hasExactStacks() {
        Object2IntOpenHashMap<ItemStackKey> required = new Object2IntOpenHashMap<>(getContainerSize());
        for (int s = 0; s < getContainerSize(); s++) {
            ItemStack req = invBlueprint.getStackInSlot(s);
            if (!req.isEmpty()) {
                int count = req.getCount();
                if (count != 1) {
                    req = req.copy();
                    req.setCount(1);
                }
                ItemStackKey key = new ItemStackKey(req);
                required.addTo(key, count);
            }
        }
        for (Object2IntMap.Entry<ItemStackKey> entry : required.object2IntEntrySet()) {
            ItemStackKey stack = entry.getKey();
            int count = entry.getIntValue();
            ArrayStackFilter filter = new ArrayStackFilter(stack.baseStack);
            ItemStack inInventory = invMaterials.extract(filter, count, count, true);
            if (!(!inInventory.isEmpty() && inInventory.getCount() == count)) {
                return false;
            }
        }
        return true;
    }

    /** Implementation of {@link #craft()}, assuming nothing about the current recipe. */
    private boolean craftExact() {
        // 4 steps:
        // - Move everything out of this inventory (Just to check: state correction operation)
        // - Attempt to move every exact item from invMaterials to this inventory
        // - Call normal crafting stuffs
        // - Move everything from the inventory back to materials

        Level level = Objects.requireNonNull(tile.getLevel());
        // craft() (the only caller) is documented to require canCraft() to have already returned true in the
        // same tick, which itself requires currentRecipe != null - so this is never actually null here.
        CraftingRecipe recipe = Objects.requireNonNull(currentRecipe);

        // Step 1
        clearInventory();

        // Step 2
        for (int s = 0; s < getContainerSize(); s++) {
            ItemStack bpt = invBlueprint.getStackInSlot(s);
            if (!bpt.isEmpty()) {
                ItemStack stack = invMaterials.extract(new ArrayStackFilter(bpt), 1, 1, false);
                if (stack.isEmpty()) {
                    clearInventory();
                    return false;
                }
                setItem(s, stack);
            }
        }

        // Step 3
        // Some recipes (for example vanilla fireworks) require calling
        // matches before calling assemble, as they store the
        // result of matches for assemble.
        if (!recipe.matches(this.asCraftInput(), level)) {
            return false;
        }
        ItemStack result = recipe.assemble(this.asCraftInput());
        if (result.isEmpty()) {
            // what?
            clearInventory();
            return false;
        }
        ItemStack leftover = invResult.insert(result, false, false);
        if (!leftover.isEmpty()) {
            InventoryUtil.addToBestAcceptor(level, tile.getBlockPos(), null, leftover);
        }
        NonNullList<ItemStack> remainingStacks = recipe.getRemainingItems(this.asCraftInput());
        for (int s = 0; s < remainingStacks.size(); s++) {
            ItemStack inSlot = getItem(s);
            ItemStack remaining = remainingStacks.get(s);

            if (!inSlot.isEmpty()) {
                removeItem(s, 1);
                inSlot = getItem(s);
            }

            if (!remaining.isEmpty()) {
                if (inSlot.isEmpty()) {
                    setItem(s, remaining);
                } else if (ItemStack.isSameItemSameComponents(inSlot, remaining)) {
                    remaining.grow(inSlot.getCount());
                    setItem(s, remaining);
                } else {
                    leftover = invMaterials.insert(remaining, false, false);
                    if (!leftover.isEmpty()) {
                        InventoryUtil.addToBestAcceptor(level, tile.getBlockPos(), null, leftover);
                    }
                }
            }
        }

        // Step 4
        // Some ingredients really need to be removed (like empty buckets)
        for (int s = 0; s < getContainerSize(); s++) {
            ItemStack inSlot = removeItemNoUpdate(s);
            if (!inSlot.isEmpty()) {
                leftover = invMaterials.insert(inSlot, false, false);
                if (!leftover.isEmpty()) {
                    InventoryUtil.addToBestAcceptor(level, tile.getBlockPos(), null, leftover);
                }
            }
        }
        return true;
    }

    /** @return True if this inventory is now clear, false otherwise. */
    private boolean clearInventory() {
        for (int s = 0; s < getContainerSize(); s++) {
            ItemStack inSlot = items.get(s);
            if (!inSlot.isEmpty()) {
                ItemStack leftover = invMaterials.insert(inSlot, false, false);
                removeItem(s, inSlot.getCount() - (leftover.isEmpty() ? 0 : leftover.getCount()));
                if (!leftover.isEmpty()) {
                    return false;
                }
            }
        }
        return true;
    }
}
