/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.client.guide.parts.recipe;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import javax.annotation.Nonnull;

import com.google.common.collect.ImmutableList;

import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.block.Blocks;

import buildcraft.lib.client.guide.parts.GuidePartFactory;
import buildcraft.lib.misc.StackUtil;

public enum GuideSmeltingRecipes implements IStackRecipes {
    INSTANCE;

    /** Porting note: 1.12's {@code FurnaceRecipes} (a simple static {@code Map<ItemStack, ItemStack>}) is gone.
     * Like {@link GuideSmeltingFactory}, the only way to reach the real recipe list from client code is through
     * the integrated server in singleplayer - this returns an empty list on a real multiplayer connection. */
    private static List<SmeltingRecipe> allSmeltingRecipesSortedByOutput() {
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        if (server == null) {
            return List.of();
        }
        List<SmeltingRecipe> recipes = new ArrayList<>();
        for (RecipeHolder<?> holder : server.getRecipeManager().getRecipes()) {
            if (holder.value() instanceof SmeltingRecipe recipe) {
                recipes.add(recipe);
            }
        }
        recipes.sort(Comparator.comparing(recipe -> assembleEmpty(recipe).getDisplayName().getString()));
        return recipes;
    }

    private static ItemStack assembleEmpty(SmeltingRecipe recipe) {
        return recipe.assemble(new SingleRecipeInput(ItemStack.EMPTY));
    }

    @SuppressWarnings("deprecation") // Ingredient.getValues() throws for custom (modded) ingredients; items() doesn't
    private static ItemStack firstInputStack(SmeltingRecipe recipe) {
        return recipe.placementInfo().ingredients().getFirst().items().findFirst()
            .map(holder -> holder.value().getDefaultInstance()).orElse(ItemStack.EMPTY);
    }

    @Override
    public List<GuidePartFactory> getUsages(@Nonnull ItemStack stack) {
        List<SmeltingRecipe> recipes = allSmeltingRecipesSortedByOutput();

        // Porting note: 1.12's stack.getMetadata() == OreDictionary.WILDCARD_VALUE branch handled looking up
        // "any metadata variant of this item" - that sentinel no longer exists at all (there's no metadata to
        // wildcard), so that case can never occur anymore and has been dropped. The exact-input lookup below
        // (FurnaceRecipes.getSmeltingResult(stack)'s replacement) already covers the normal case.
        for (SmeltingRecipe recipe : recipes) {
            if (recipe.placementInfo().ingredients().getFirst().test(stack)) {
                ItemStack output = recipe.assemble(new SingleRecipeInput(stack));
                if (!output.isEmpty()) {
                    return ImmutableList.of(new GuideSmeltingFactory(stack, output));
                }
            }
        }

        if (stack.getItem() == Blocks.FURNACE.asItem()) {
            List<GuidePartFactory> list = new ArrayList<>();
            for (SmeltingRecipe recipe : recipes) {
                list.add(new GuideSmeltingFactory(firstInputStack(recipe), assembleEmpty(recipe)));
            }
            return list;
        }

        return null;
    }

    @Override
    public List<GuidePartFactory> getRecipes(@Nonnull ItemStack stack) {
        List<GuidePartFactory> list = new ArrayList<>();

        for (SmeltingRecipe recipe : allSmeltingRecipesSortedByOutput()) {
            ItemStack input = firstInputStack(recipe);
            ItemStack output = assembleEmpty(recipe);
            if (StackUtil.doesEitherStackMatch(stack, output)) {
                list.add(new GuideSmeltingFactory(input, output));
            }
        }

        return list;
    }
}
