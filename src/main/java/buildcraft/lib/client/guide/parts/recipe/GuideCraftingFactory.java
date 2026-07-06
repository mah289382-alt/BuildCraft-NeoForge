/* Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/ */

package buildcraft.lib.client.guide.parts.recipe;

import java.util.List;
import java.util.Optional;

import javax.annotation.Nonnull;

import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;

import buildcraft.api.core.BCLog;

import buildcraft.lib.client.guide.GuiGuide;
import buildcraft.lib.client.guide.parts.GuidePartFactory;
import buildcraft.lib.misc.StackUtil;
import buildcraft.lib.misc.data.NonNullMatrix;

public class GuideCraftingFactory implements GuidePartFactory {

    private final NonNullMatrix<Optional<Ingredient>> input;
    private final @Nonnull ItemStack output;
    private final int hash;

    @SuppressWarnings({ "unchecked", "deprecation" })
    public GuideCraftingFactory(Optional<Ingredient>[][] input, ItemStack output) {
        this.input = new NonNullMatrix<>(input, Optional.empty());
        this.output = StackUtil.asNonNull(output);
        ListTag hashNbt = new ListTag();
        for (Optional<Ingredient> ingredient : this.input) {
            ListTag list = new ListTag();
            if (ingredient.isPresent()) {
                for (Holder<Item> holder : ingredient.get().items().toList()) {
                    ItemStack stack = holder.value().getDefaultInstance();
                    list.add(serializeStack(stack));
                }
            }
            hashNbt.add(list);
        }
        this.hash = hashNbt.hashCode();
    }

    private static CompoundTag serializeStack(ItemStack stack) {
        net.minecraft.nbt.Tag tag = ItemStack.OPTIONAL_CODEC.encodeStart(NbtOps.INSTANCE, stack)
            .result().orElse(new CompoundTag());
        return tag instanceof CompoundTag ct ? ct : new CompoundTag();
    }

    public static GuidePartFactory create(@Nonnull ItemStack stack) {
        // RecipeManager is server-side only in 1.21; accessible via the integrated server in SP
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        if (server == null) return null;
        for (RecipeHolder<?> holder : server.getRecipeManager().getRecipes()) {
            Recipe<?> recipe = holder.value();
            if (!(recipe instanceof CraftingRecipe craftingRecipe)) continue;
            ItemStack output = safeAssembleEmpty(craftingRecipe);
            if (output == null || output.isEmpty()) continue;
            if (ItemStack.isSameItem(stack, output)) {
                GuidePartFactory val = getFactory(recipe);
                if (val != null) {
                    return val;
                } else {
                    BCLog.logger.warn("[lib.guide.crafting] Found a matching recipe, but of an unknown "
                        + recipe.getClass() + " for " + stack.getDisplayName());
                }
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    public static GuidePartFactory getFactory(Recipe<?> recipe) {
        if (!(recipe instanceof CraftingRecipe craftingRecipe)) return null;
        ItemStack output = safeAssembleEmpty(craftingRecipe);
        if (output == null || output.isEmpty()) return null;

        Optional<Ingredient>[][] matrix = new Optional[3][3];
        for (int y = 0; y < 3; y++) {
            for (int x = 0; x < 3; x++) {
                matrix[x][y] = Optional.empty();
            }
        }

        if (recipe instanceof ShapedRecipe shaped) {
            List<Optional<Ingredient>> ingredients = shaped.getIngredients();
            int w = shaped.getWidth(), h = shaped.getHeight();
            int offsetX = w == 1 ? 1 : 0, offsetY = h == 1 ? 1 : 0;
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    matrix[x + offsetX][y + offsetY] = ingredients.get(y * w + x);
                }
            }
        } else {
            // Shapeless: fill grid left-to-right, top-to-bottom
            List<Ingredient> ingredients = recipe.placementInfo().ingredients();
            if (ingredients.isEmpty()) return null;
            for (int i = 0; i < Math.min(ingredients.size(), 9); i++) {
                matrix[i % 3][i / 3] = Optional.of(ingredients.get(i));
            }
        }
        return new GuideCraftingFactory(matrix, output);
    }

    public static GuidePartFactory create(Item output) {
        return create(new ItemStack(output));
    }

    @Override
    public GuideCrafting createNew(GuiGuide gui) {
        return new GuideCrafting(gui, input, output);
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
        GuideCraftingFactory other = (GuideCraftingFactory) obj;
        if (hash != other.hash) return false;
        if (input.getWidth() != other.input.getWidth() || input.getHeight() != other.input.getHeight()) return false;
        ListTag nbtThis = buildHashTag(this.input);
        ListTag nbtThat = buildHashTag(other.input);
        return nbtThis.equals(nbtThat);
    }

    @SuppressWarnings("deprecation")
    private static ListTag buildHashTag(NonNullMatrix<Optional<Ingredient>> matrix) {
        ListTag hashNbt = new ListTag();
        for (Optional<Ingredient> ingredient : matrix) {
            ListTag list = new ListTag();
            if (ingredient.isPresent()) {
                for (Holder<Item> holder : ingredient.get().items().toList()) {
                    list.add(serializeStack(holder.value().getDefaultInstance()));
                }
            }
            hashNbt.add(list);
        }
        return hashNbt;
    }

    /** Porting note: see {@code GuideCraftingRecipes#safeAssembleEmpty}'s own porting note - {@code
     * CraftingRecipe#isSpecial()} isn't a reliable enough guard against recipes (e.g. vanilla's {@code
     * ImbueRecipe}, despite not being "special") that read fixed crafting-grid slots directly and throw against
     * {@link CraftingInput#EMPTY}'s zero-length item list - any exception from the probe itself is treated as
     * "no output discoverable here" instead. */
    private static ItemStack safeAssembleEmpty(CraftingRecipe recipe) {
        try {
            return recipe.assemble(CraftingInput.EMPTY);
        } catch (RuntimeException e) {
            return null;
        }
    }
}
