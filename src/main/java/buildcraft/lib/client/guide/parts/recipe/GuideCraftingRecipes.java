/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.client.guide.parts.recipe;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.annotation.Nonnull;

import com.google.common.collect.ImmutableList;

import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;

import buildcraft.lib.client.guide.parts.GuidePartFactory;
import buildcraft.lib.misc.ItemStackKey;
import buildcraft.lib.recipe.ChangingItemStack;
import buildcraft.lib.recipe.IRecipeViewable;

public enum GuideCraftingRecipes implements IStackRecipes {
    INSTANCE;

    private static final boolean USE_INDEX = true;

    private Map<Item, Set<Recipe<?>>> inputIndexMap, outputIndexMap;

    @Override
    public List<GuidePartFactory> getUsages(@Nonnull ItemStack target) {
        final Iterable<Recipe<?>> recipes;
        if (USE_INDEX) {
            generateInputIndex();
            recipes = inputIndexMap.get(target.getItem());
            if (recipes == null) {
                return ImmutableList.of();
            }
        } else {
            recipes = allRecipes();
        }

        List<GuidePartFactory> list = new ArrayList<>();
        for (Recipe<?> recipe : recipes) {
            if (checkRecipeUses(recipe, target)) {
                GuidePartFactory factory = GuideCraftingFactory.getFactory(recipe);
                if (factory != null) {
                    list.add(factory);
                }
            }
        }
        return list;
    }

    public void generateIndices() {
        if (USE_INDEX) {
            generateInputIndex();
            generateOutputIndex();
        }
    }

    /** Porting note: 1.12's {@code ForgeRegistries.RECIPES} let any code enumerate every registered recipe.
     * In this MC version the full recipe list is server-authoritative and isn't exposed to the client at all.
     * The client only ever receives curated recipe-book display data, not real {@link Recipe} objects.
     * The only way to reach the real {@code RecipeManager} from client code is through the integrated server
     * in singleplayer (mirroring the same approach {@link GuideCraftingFactory#create(ItemStack)} already
     * uses) - on a real multiplayer connection this returns nothing, so the guide's "show me recipes
     * using/making this" feature is singleplayer-only now. */
    private static List<Recipe<?>> allRecipes() {
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        if (server == null) {
            return List.of();
        }
        List<Recipe<?>> recipes = new ArrayList<>();
        for (RecipeHolder<?> holder : server.getRecipeManager().getRecipes()) {
            recipes.add(holder.value());
        }
        return recipes;
    }

    private void generateInputIndex() {
        if (inputIndexMap == null) {
            inputIndexMap = new IdentityHashMap<>();
            for (Recipe<?> recipe : allRecipes()) {
                generateInputIndex0(recipe);
            }
        }
    }

    private void generateInputIndex0(Recipe<?> recipe) {
        for (Ingredient ing : recipe.placementInfo().ingredients()) {
            generateIngredientIndex(recipe, ing, inputIndexMap);
        }
    }

    // Ingredient.getValues() throws for custom (modded) ingredients - items() is deprecated but is the only way
    // to handle both vanilla and custom ingredients uniformly here, since recipes from the full registry can be
    // anyone's.
    @SuppressWarnings("deprecation")
    private static void generateIngredientIndex(Recipe<?> recipe, Ingredient ing, Map<Item, Set<Recipe<?>>> indexMap) {
        ing.items().forEach(holder -> appendIndex(holder.value().getDefaultInstance(), recipe, indexMap));
    }

    private static void appendIndex(ItemStack stack, Recipe<?> recipe, Map<Item, Set<Recipe<?>>> indexMap) {
        indexMap.computeIfAbsent(stack.getItem(), unused -> new LinkedHashSet<>()).add(recipe);
    }

    private static boolean checkRecipeUses(Recipe<?> recipe, @Nonnull ItemStack target) {
        for (Ingredient ing : recipe.placementInfo().ingredients()) {
            if (ing.test(target)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public List<GuidePartFactory> getRecipes(@Nonnull ItemStack target) {
        final Iterable<Recipe<?>> recipes;
        if (USE_INDEX) {
            generateOutputIndex();
            recipes = outputIndexMap.get(target.getItem());
            if (recipes == null) {
                return ImmutableList.of();
            }

        } else {
            recipes = allRecipes();
        }

        List<GuidePartFactory> list = new ArrayList<>();
        for (Recipe<?> recipe : recipes) {
            if (checkRecipeOutputs(recipe, target)) {
                GuidePartFactory factory = GuideCraftingFactory.getFactory(recipe);
                if (factory != null) {
                    list.add(factory);
                }
            }
        }
        return list;
    }

    private void generateOutputIndex() {
        if (outputIndexMap == null) {
            outputIndexMap = new IdentityHashMap<>();
            for (Recipe<?> recipe : allRecipes()) {
                generateOutputIndex0(recipe);
            }
        }
    }

    private void generateOutputIndex0(Recipe<?> recipe) {
        if (recipe instanceof IRecipeViewable viewable) {
            ChangingItemStack changing = viewable.getRecipeOutputs();
            for (ItemStackKey stack : changing.getOptions()) {
                appendIndex(stack.baseStack, recipe, outputIndexMap);
            }
        } else if (recipe instanceof CraftingRecipe craftingRecipe) {
            ItemStack output = safeAssembleEmpty(craftingRecipe);
            if (output != null && !output.isEmpty()) {
                appendIndex(output, recipe, outputIndexMap);
            }
        }
        for (Ingredient ing : recipe.placementInfo().ingredients()) {
            generateIngredientIndex(recipe, ing, outputIndexMap);
        }
    }

    private static boolean checkRecipeOutputs(Recipe<?> recipe, ItemStack target) {
        if (recipe instanceof IRecipeViewable viewable) {
            ChangingItemStack changing = viewable.getRecipeOutputs();
            return changing.matches(target);
        } else if (recipe instanceof CraftingRecipe craftingRecipe) {
            ItemStack out = safeAssembleEmpty(craftingRecipe);
            return out != null && ItemStack.isSameItem(target, out);
        }
        return false;
    }

    /** Probes a {@link CraftingRecipe}'s output without any real crafting-grid contents, for the guide book's
     * "what does this make"/"what makes this" indexing - there's no actual grid to assemble from at index-build
     * time, just every registered recipe in isolation.
     *
     * <p><b>Porting note:</b> {@link CraftingRecipe#isSpecial()} isn't a reliable enough guard for this - it's
     * {@code true} for vanilla's {@code DecoratedPotRecipe} (which throws against {@link CraftingInput#EMPTY}'s
     * zero-length item list, since its {@code assemble()} reads fixed grid slots directly), but {@code false}
     * for {@code ImbueRecipe} (a {@code NormalCraftingRecipe}, confirmed via its own source), which does exactly
     * the same fixed-slot reads and throws the exact same way despite not being "special". Since there's no
     * complete, future-proof list of "recipes that read specific slots rather than just listing ingredients",
     * this catches any exception from the probe itself and treats it as "no output discoverable here" - the
     * guide book showing one fewer entry for an exotic recipe type is a much smaller problem than a server crash
     * every time a world loads. */
    private static ItemStack safeAssembleEmpty(CraftingRecipe recipe) {
        try {
            return recipe.assemble(CraftingInput.EMPTY);
        } catch (RuntimeException e) {
            return null;
        }
    }
}
