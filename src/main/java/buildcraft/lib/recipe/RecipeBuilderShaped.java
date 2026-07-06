/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.recipe;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;

import net.neoforged.neoforge.event.ModifyRecipeJsonsEvent;

import buildcraft.lib.misc.StackUtil;

/** <b>Porting note:</b> this used to build a {@code net.minecraftforge.oredict.ShapedOreRecipe} via its 1.12
 * varargs constructor (shape-row strings followed by {@code char, ingredient} pairs) and register the result
 * directly into {@code ForgeRegistries.RECIPES} at runtime. Neither still exists:
 * <ul>
 *   <li>{@code ShapedOreRecipe} is gone - the modern equivalent is built from a {@link ShapedRecipePattern}
 *       (itself built from a {@code Map<Character, Ingredient>} plus the shape rows) and a
 *       {@link Recipe.CommonInfo}/{@link CraftingRecipe.CraftingBookInfo} pair, fed into a plain
 *       {@link ShapedRecipe} constructor.</li>
 *   <li>There is no longer any way to register a constructed recipe <i>instance</i> into a live registry at
 *       runtime - recipes are data-driven, loaded from datapack JSON by {@code RecipeManager}. The verified, real
 *       mechanism for mods to inject additional recipes at load time is
 *       {@link ModifyRecipeJsonsEvent} (confirmed by reading {@code RecipeManager#prepare}'s real source: it
 *       scans datapack JSON, then fires exactly this event with the scanned {@code Map<Identifier, JsonElement>}
 *       immediately before deserializing). So instead of registering a built {@code ShapedRecipe} object
 *       directly, this builds the object (for type safety while constructing it), then re-encodes it to JSON via
 *       its own {@code Recipe.CODEC} and inserts that JSON into the event's map - {@code register}/
 *       {@code registerNbtAware}/{@code registerRotated} now all take the event's
 *       {@code RegistryOps<JsonElement>} and {@code Map<Identifier, JsonElement>} directly, since that's the only
 *       context in which recipe registration is possible anymore.</li>
 *   <li>1.12 ore-dictionary name strings (e.g. {@code "ingotIron"}) passed to {@link #map} are now interpreted as
 *       modern tag {@link Identifier}s instead (e.g. {@code "c:ingots/iron"}) - ore dictionary names don't exist
 *       anymore, so callers passing the old-style names need updating to the new tag identifiers.</li>
 *   <li>The "NBT-aware" ingredient variant ({@code IngredientNBTBC}/{@code IngredientNBT}, both now-removed Forge
 *       1.12 classes) is replaced by NeoForge's real modern equivalent for the same need - exact-component-match
 *       ingredients - {@link DataComponentIngredient#of(boolean, ItemStack)}.</li>
 * </ul>
 */
public class RecipeBuilderShaped {
    private Item resultItem;
    private int resultCount;
    private final List<String> shape = new ArrayList<>();
    private final Map<Character, Object> objects = new LinkedHashMap<>();

    public void clear() {
        resultItem = null;
        resultCount = 0;
        shape.clear();
        objects.clear();
    }

    public RecipeBuilderShaped add(String row) {
        if (!shape.isEmpty() && shape.getFirst().length() != row.length()) {
            throw new IllegalArgumentException(
                "Badly sized row! (Other rows = " + shape.getFirst().length() + ", given row = " + row.length() + ")");
        }
        shape.add(row);
        return this;
    }

    public RecipeBuilderShaped map(char c, Object... values) {
        boolean put = false;
        for (Object v : values) {
            if (v != null && v != StackUtil.EMPTY) {
                if (v instanceof Item //
                    || v instanceof Block //
                    || v instanceof ItemStack //
                    || v instanceof String //
                    || v instanceof HolderSet //
                    || v instanceof Ingredient) {
                    if (!put) {
                        objects.put(c, v);
                        put = true;
                    }
                } else {
                    throw new IllegalArgumentException("Invalid " + v.getClass());
                }
            }
        }
        if (!put) {
            throw new IllegalArgumentException("Didn't find a non-null value!");
        }
        return this;
    }

    /** Porting note: takes an {@link ItemLike}+count rather than a constructed {@link ItemStack} - {@link
     * #build}/{@link ItemStackTemplate} only ever needs the item and count anyway (any component/NBT data on a
     * passed-in stack was already silently discarded here), and {@code new ItemStack(...)}'s constructor touches
     * {@code Holder#components()}, which throws "Components not bound yet" if called too early - confirmed not
     * just during mod loading, but also from {@code RecipeManager#prepare()} itself (the recipe-reload pass
     * triggered by creating a world), which is exactly when/where every caller of this method runs. Avoiding the
     * ItemStack construction entirely sidesteps that rather than chasing yet another "safe point". */
    public RecipeBuilderShaped setResult(ItemLike item, int count) {
        this.resultItem = item.asItem();
        this.resultCount = count;
        return this;
    }

    public RecipeBuilderShaped setResult(ItemLike item) {
        return setResult(item, 1);
    }

    private void ensureValid() {
        if (resultItem == null) {
            throw new IllegalStateException("Result hasn't been set yet!");
        }
        if (shape.isEmpty()) {
            throw new IllegalStateException("Shape hasn't been set yet!");
        }
    }

    /** Converts a mapped value to its recipe-JSON ingredient representation using MC 1.21.1 format.
     *
     * <p>MC 1.21.1 / NeoForge 26.1.2 uses plain strings for ingredients: {@code "#namespace:tag"} for tags and
     * {@code "namespace:item"} for items. The old {@code {"tag":"..."}} / {@code {"item":"..."}} object format is
     * not recognized by the updated {@code Ingredient.CODEC}. {@link Ingredient} values (e.g.
     * {@code DataComponentIngredient}) use the NeoForge dispatch codec with
     * {@code "neoforge:ingredient_type"} field, so they are still encoded via {@code Ingredient.CODEC}. */
    private static JsonElement toIngredientJson(RegistryOps<JsonElement> ops, Object value) {
        if (value instanceof String tagName) {
            // MC 1.21.1 tag format: "#namespace:path"
            return new JsonPrimitive("#" + tagName);
        } else if (value instanceof Item item) {
            return new JsonPrimitive(BuiltInRegistries.ITEM.getKey(item).toString());
        } else if (value instanceof Block block) {
            return toIngredientJson(ops, block.asItem());
        } else if (value instanceof ItemStack stack) {
            return new JsonPrimitive(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        } else if (value instanceof HolderSet.Named<?> named) {
            return new JsonPrimitive("#" + named.key().location());
        } else if (value instanceof Ingredient ingredient) {
            // DataComponentIngredient or similar — uses {"neoforge:ingredient_type": "..."} dispatch format
            return Ingredient.CODEC.encodeStart(ops, ingredient)
                .getOrThrow(e -> new IllegalStateException("Failed to encode ingredient: " + e));
        }
        throw new IllegalArgumentException("Cannot convert " + value.getClass().getName() + " to ingredient JSON");
    }

    /** Builds the shaped recipe as a {@link JsonObject} without going through {@code Recipe.CODEC}, avoiding
     * the {@code HolderSet.Named} null-contents codec-validation failure that occurs when NeoForge convention
     * tag ingredients are encoded during {@link ModifyRecipeJsonsEvent}. */
    private JsonObject buildJson(RegistryOps<JsonElement> ops, List<String> patternRows) {
        JsonObject json = new JsonObject();
        json.addProperty("type", "minecraft:crafting_shaped");
        json.addProperty("category", "misc");
        json.addProperty("show_notification", true);

        JsonArray pattern = new JsonArray();
        for (String row : patternRows) {
            pattern.add(row);
        }
        json.add("pattern", pattern);

        JsonObject key = new JsonObject();
        for (Map.Entry<Character, Object> entry : objects.entrySet()) {
            key.add(String.valueOf(entry.getKey()), toIngredientJson(ops, entry.getValue()));
        }
        json.add("key", key);

        JsonObject result = new JsonObject();
        result.addProperty("id", BuiltInRegistries.ITEM.getKey(resultItem).toString());
        if (resultCount != 1) {
            result.addProperty("count", resultCount);
        }
        json.add("result", result);

        return json;
    }

    /** Inserts a shaped recipe JSON into the event's recipe map. String-mapped tag ingredients are emitted as
     * {@code {"tag": "..."}} so NeoForge convention tags work without needing bound {@code HolderSet} contents. */
    public void register(RegistryOps<JsonElement> ops, Map<Identifier, JsonElement> recipeJsons, Identifier id) {
        ensureValid();
        recipeJsons.put(id, buildJson(ops, shape));
    }

    /** As {@link #register}; {@link net.neoforged.neoforge.common.crafting.DataComponentIngredient} values are
     * encoded via their own codec to preserve exact-component-match behaviour. */
    public void registerNbtAware(RegistryOps<JsonElement> ops, Map<Identifier, JsonElement> recipeJsons,
        Identifier id) {
        ensureValid();
        recipeJsons.put(id, buildJson(ops, shape));
    }

    /** As {@link #register}, but with the pattern rotated 90° (rows become columns). */
    public void registerRotated(RegistryOps<JsonElement> ops, Map<Identifier, JsonElement> recipeJsons,
        Identifier id) {
        ensureValid();
        int toRows = shape.getFirst().length();
        StringBuilder[] strings = new StringBuilder[toRows];
        for (int toRow = 0; toRow < toRows; toRow++) {
            strings[toRow] = new StringBuilder();
        }
        for (String toAdd : shape) {
            for (int toRow = 0; toRow < toRows; toRow++) {
                strings[toRow].append(toAdd.charAt(toRow));
            }
        }
        List<String> rotatedShape = new ArrayList<>();
        for (StringBuilder row : strings) {
            rotatedShape.add(row.toString());
        }
        recipeJsons.put(id, buildJson(ops, rotatedShape));
    }
}
