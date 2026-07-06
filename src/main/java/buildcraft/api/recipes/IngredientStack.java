/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.api.recipes;

import net.minecraft.core.HolderSet;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;

/**
 * <b>Porting note:</b> {@code net.minecraftforge.common.crafting.CraftingHelper} no longer exists; {@link #of(Object)}
 * is reimplemented locally using {@link Ingredient#of} overloads.
 *
 * <p><b>Bug fix:</b> {@link #of(Object)} was missing an {@link ItemStack} case - unlike {@link Item}/{@link
 * net.minecraft.world.level.block.Block}, {@code ItemStack} does <b>not</b> implement {@link ItemLike} (confirmed
 * against the real {@code ItemStack.java} source), so every call site passing a constructed {@code ItemStack}
 * (there are several in {@code BCSiliconRecipes}) would have thrown {@code IllegalArgumentException} at runtime.
 * Matches by item identity only, same as the other branches here (none of them are component-aware).
 */
public final class IngredientStack {
    public final Ingredient ingredient;
    public final int count;

    public IngredientStack(Ingredient ingredient, int count) {
        this.ingredient = ingredient;
        this.count = count;
    }

    public IngredientStack(Ingredient ingredient) {
        this(ingredient, 1);
    }

    @SuppressWarnings("unchecked")
    public static IngredientStack of(Object o) {
        if (o instanceof Ingredient) {
            return new IngredientStack((Ingredient) o);
        }
        if (o instanceof ItemStack) {
            return new IngredientStack(Ingredient.of(((ItemStack) o).getItem()));
        }
        if (o instanceof ItemLike) {
            return new IngredientStack(Ingredient.of((ItemLike) o));
        }
        if (o instanceof HolderSet) {
            return new IngredientStack(Ingredient.of((HolderSet<Item>) o));
        }
        throw new IllegalArgumentException("Unknown ingredient type: " + o);
    }
}
