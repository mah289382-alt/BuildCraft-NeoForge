/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.silicon.recipe;

import com.mojang.serialization.MapCodec;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.core.NonNullList;
import net.minecraft.world.level.Level;

import buildcraft.api.facades.FacadeAPI;

import buildcraft.lib.misc.StackUtil;
import buildcraft.lib.recipe.ChangingItemStack;
import buildcraft.lib.recipe.IRecipeViewable;

import buildcraft.silicon.BCSiliconItems;
import buildcraft.silicon.item.ItemPluggableFacade;
import buildcraft.silicon.plug.FacadeBlockStateInfo;
import buildcraft.silicon.plug.FacadeInstance;
import buildcraft.silicon.plug.FacadeStateManager;

/** <b>Porting note:</b> 1.12's {@code IRecipe} (implemented directly by an enum singleton) is gone entirely -
 * this recipe (swap a single facade item's hollow flag, with no fixed input/output - the result is computed
 * from whatever facade was placed, not a static JSON mapping) is exactly the shape vanilla's own dynamic
 * crafting recipes use ({@code RepairItemRecipe}/{@code BannerDuplicateRecipe}/armor-dye, etc), confirmed by
 * reading {@code RepairItemRecipe.java} directly as a template: extend {@link CustomRecipe} (which already
 * supplies {@code isSpecial()=true}/{@code showNotification()=false}/{@code group()}/{@code category()}/
 * {@code placementInfo()} - none of these need overriding), and register a real {@code RecipeSerializer} via
 * {@code MapCodec.unit(INSTANCE)}/{@code StreamCodec.unit(INSTANCE)} since this is a stateless singleton with no
 * JSON fields at all. {@code CraftingContainer}/{@code matches(CraftingContainer, Level)}/{@code
 * getCraftingResult(CraftingContainer)} -&gt; {@code CraftingInput}/{@code matches(CraftingInput, Level)}/
 * {@code assemble(CraftingInput)}. {@code getRecipeOutput()} (no-input static output, meaningless for a
 * dynamic recipe) and {@code getRemainingItems}/{@code ForgeHooks.defaultRecipeGetRemainingItems} (now a real
 * default on {@code CraftingRecipe} itself, {@code defaultCraftingReminder}, inherited unchanged) are both
 * dropped. {@code setRegistryName}/{@code getRegistryName}/{@code getRegistryType}/{@code canFit} (1.12's
 * {@code IForgeRegistryEntry} self-registration-identity methods) have no modern equivalent - registry identity
 * now comes from the {@code DeferredRegister} key used when registering {@link #SERIALIZER} (in
 * {@code BCSiliconRecipes}), not from the recipe instance itself. {@code getRecipeWidth}/{@code
 * getRecipeHeight}/{@code getRecipeInputs}/{@code getRecipeOutputs} belong to BC's own (unrelated, unchanged)
 * {@link IRecipeViewable.IViewableGrid} guide-book-preview interface, not vanilla's {@code Recipe} - kept as-is. */
public class FacadeSwapRecipe extends CustomRecipe implements IRecipeViewable.IViewableGrid {
    public static final FacadeSwapRecipe INSTANCE = new FacadeSwapRecipe();
    public static final MapCodec<FacadeSwapRecipe> MAP_CODEC = MapCodec.unit(INSTANCE);
    public static final StreamCodec<RegistryFriendlyByteBuf, FacadeSwapRecipe> STREAM_CODEC =
        StreamCodec.unit(INSTANCE);
    public static final RecipeSerializer<FacadeSwapRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

    private static final int TIME_GAP = 500;

    private static final ChangingItemStack[] INPUTS = { null };
    private static ChangingItemStack OUTPUTS;

    private FacadeSwapRecipe() {
    }

    public static void genRecipes() {
        if (FacadeAPI.facadeItem == null) {
            throw new IllegalStateException("Don't call FacadeSwapRecipe if the facade item doesn't exist!");
        }
        NonNullList<ItemStack> list1 = NonNullList.create();
        NonNullList<ItemStack> list2 = NonNullList.create();
        for (FacadeBlockStateInfo info : FacadeStateManager.validFacadeStates.values()) {
            if (info.isVisible) {
                ItemStack stack = createFacade(info, false);
                ItemStack stackHollow = createFacade(info, true);
                list1.add(stack);
                list1.add(stackHollow);
                list2.add(stackHollow);
                list2.add(stack);
            }
        }
        if (!list1.isEmpty()) {
            INPUTS[0] = new ChangingItemStack(list1);
            INPUTS[0].setTimeGap(TIME_GAP);

            OUTPUTS = new ChangingItemStack(list2);
            OUTPUTS.setTimeGap(TIME_GAP);
        }
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return !assemble(input).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        ItemStack stackIn = StackUtil.EMPTY;
        for (int s = 0; s < input.size(); s++) {
            ItemStack stack = input.getItem(s);
            if (!stack.isEmpty()) {
                if (stackIn.isEmpty()) {
                    stackIn = stack;
                } else {
                    return StackUtil.EMPTY;
                }
            }
        }
        if (stackIn.getItem() != BCSiliconItems.plugFacade.get()) {
            return StackUtil.EMPTY;
        }
        FacadeInstance states = ItemPluggableFacade.getStates(stackIn);
        states = states.withSwappedIsHollow();
        return BCSiliconItems.plugFacade.get().createItemStack(states);
    }

    @Override
    public RecipeSerializer<FacadeSwapRecipe> getSerializer() {
        return SERIALIZER;
    }

    @Override
    public ChangingItemStack[] getRecipeInputs() {
        if (INPUTS[0] == null) {
            genRecipes();
        }
        return INPUTS;
    }

    @Override
    public ChangingItemStack getRecipeOutputs() {
        if (OUTPUTS == null) {
            genRecipes();
        }
        return OUTPUTS;
    }

    private static ItemStack createFacade(FacadeBlockStateInfo info, boolean isHollow) {
        FacadeInstance state = FacadeInstance.createSingle(info, isHollow);
        return BCSiliconItems.plugFacade.get().createItemStack(state);
    }

    @Override
    public int getRecipeWidth() {
        return 1;
    }

    @Override
    public int getRecipeHeight() {
        return 1;
    }
}
