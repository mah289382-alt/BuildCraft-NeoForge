/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.client.guide.parts.recipe;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nonnull;

import net.minecraft.world.item.ItemStack;
import net.minecraft.core.NonNullList;

import buildcraft.api.BCBlocks;
import buildcraft.api.recipes.AssemblyRecipe;

import buildcraft.lib.client.guide.parts.GuidePartFactory;
import buildcraft.lib.misc.StackUtil;
import buildcraft.lib.recipe.AssemblyRecipeRegistry;
import buildcraft.lib.recipe.ChangingItemStack;
import buildcraft.lib.recipe.ChangingObject;

// Porting note: AssemblyRecipe is its own API's documented "TEMPORARY CLASS DO NOT USE!" placeholder (see its
// own @Deprecated javadoc) - this is exactly the kind of consumer that has to keep using it until that API gets
// a real replacement, so the deprecation warnings below are suppressed rather than worked around.
@SuppressWarnings("deprecation")
public enum GuideAssemblyRecipes implements IStackRecipes {
    INSTANCE;

    @Override
    public List<GuidePartFactory> getUsages(@Nonnull ItemStack stack) {
        List<GuidePartFactory> usages = new ArrayList<>();
        boolean all = stack.getItem() == BCBlocks.Silicon.ASSEMBLY_TABLE.asItem();
        for (AssemblyRecipe recipe : AssemblyRecipeRegistry.REGISTRY.values()) {
            for (ItemStack output: recipe.getOutputPreviews()) {
                if (all || recipe.getInputsFor(output).stream().anyMatch((definition) -> definition.ingredient.test(stack))) {
                    usages.add(getFactory(recipe, output));
                }
            }

        }
        return usages;
    }

    @Override
    public List<GuidePartFactory> getRecipes(@Nonnull ItemStack stack) {
        List<GuidePartFactory> recipes = new ArrayList<>();
        for (AssemblyRecipe recipe : AssemblyRecipeRegistry.REGISTRY.values()) {
            for (ItemStack output: recipe.getOutputPreviews()) {
                if (StackUtil.isCraftingEquivalent(output, stack, false)) {
                    recipes.add(getFactory(recipe, output));
                }
            }
        }
        return recipes;
    }

    private static GuideAssemblyFactory getFactory(AssemblyRecipe recipe, ItemStack output) {
        // Porting note: Ingredient#getMatchingStacks() (an eagerly-resolved ItemStack[]) is gone - modern
        // Ingredient is a Predicate<ItemStack> backed by the registry/tags; items() is the closest equivalent,
        // returning the matching Holder<Item>s lazily instead.
        ChangingItemStack[] stacks = recipe.getInputsFor(output).stream().map(definition -> {
                NonNullList<ItemStack> items = definition.ingredient.items().map(ItemStack::new).collect(StackUtil.nonNullListCollector());
                items.forEach(stack -> stack.setCount(definition.count));
                return items;
        }).map(ChangingItemStack::new).toArray(ChangingItemStack[]::new);
        return new GuideAssemblyFactory(stacks, new ChangingItemStack(output), new ChangingObject<>(new Long[] { recipe.getRequiredMicroJoulesFor(output) }));
    }
}
