/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.client.guide.parts.recipe;

import java.util.Arrays;
import java.util.Optional;

import javax.annotation.Nonnull;

import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;

import buildcraft.lib.client.guide.GuiGuide;
import buildcraft.lib.client.guide.parts.GuidePartFactory;
import buildcraft.lib.misc.StackUtil;

public class GuideSmeltingFactory implements GuidePartFactory {
    @Nonnull
    private final ItemStack input, output;
    private final int hash;

    public GuideSmeltingFactory(ItemStack input, ItemStack output) {
        this.input = StackUtil.asNonNull(input);
        this.output = StackUtil.asNonNull(output);
        this.hash = Arrays.hashCode(
            new int[] { ItemStack.hashItemAndComponents(input), ItemStack.hashItemAndComponents(output) }
        );
    }

    /** Porting note: 1.12's {@code FurnaceRecipes} (a simple static {@code Map<ItemStack, ItemStack>}) is gone.
     * Like {@link GuideCraftingFactory}/{@link GuideCraftingRecipes}, the only way to reach the real recipe list
     * from client code is through the integrated server in singleplayer - this returns null on a real
     * multiplayer connection. */
    @SuppressWarnings("deprecation") // Ingredient.getValues() throws for custom (modded) ingredients; items() doesn't
    public static GuideSmeltingFactory create(ItemStack stack) {
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        if (server == null) return null;
        for (RecipeHolder<?> holder : server.getRecipeManager().getRecipes()) {
            if (!(holder.value() instanceof SmeltingRecipe recipe)) continue;
            ItemStack output = recipe.assemble(new SingleRecipeInput(ItemStack.EMPTY));
            if (output.isEmpty() || !ItemStack.isSameItem(stack, output)) continue;
            Optional<Holder<Item>> firstInput = recipe.placementInfo().ingredients().getFirst().items().findFirst();
            if (firstInput.isPresent()) {
                return new GuideSmeltingFactory(firstInput.get().value().getDefaultInstance(), stack);
            }
        }
        return null;
    }

    public static GuideSmeltingFactory create(Item output) {
        return create(new ItemStack(output));
    }

    @Override
    public GuideSmelting createNew(GuiGuide gui) {
        return new GuideSmelting(gui, input, output);
    }

    @Override
    public int hashCode() {
        return hash;
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == this) return true;
        if (obj == null) return false;
        if (obj.getClass() != getClass()) return false;
        GuideSmeltingFactory other = (GuideSmeltingFactory) obj;
        // Shortcut out of this full item stack comparison as it's really expensive
        if (hash != other.hash) return false;

        return ItemStack.isSameItemSameComponents(input, other.input)//
            && ItemStack.isSameItemSameComponents(output, other.output);
    }
}
