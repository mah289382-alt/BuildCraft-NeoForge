/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.misc;

import javax.annotation.Nullable;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/** <b>Porting note:</b> {@code GameRegistry.findRegistry(Recipe.class).getValues()} (1.12, manually iterating
 * every registered recipe and calling {@code matches} on each) no longer exists - recipe lookup is now done via
 * {@code RecipeManager#getRecipeFor(RecipeType, RecipeInput, Level)}, which is also indexed/cached properly (the
 * old approach was a linear scan over every recipe in the game). {@code RecipeAccess} (the plain {@code
 * Level#recipeAccess()} return type) doesn't have {@code getRecipeFor} itself - only {@code ServerLevel}'s
 * covariant override of {@code recipeAccess()} returns the richer {@code RecipeManager} that does, matching the
 * {@code level instanceof ServerLevel} narrowing vanilla's own {@code ResultSlot#getRemainingItems} uses for the
 * exact same lookup. {@code Recipe} also became generic over {@code RecipeInput}; for a crafting-table-style
 * recipe this is {@code CraftingInput}, obtained from a {@link CraftingContainer} via its {@code
 * asCraftInput()} default method. */
public final class CraftingUtil {

    /**
     * Deactivate constructor
     */
    private CraftingUtil() {
    }

    @Nullable
    public static CraftingRecipe findMatchingRecipe(CraftingContainer container, Level level) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return null;
        }
        return serverLevel.recipeAccess()
            .getRecipeFor(RecipeType.CRAFTING, container.asCraftInput(), serverLevel)
            .map(RecipeHolder::value)
            .orElse(null);
    }
}
