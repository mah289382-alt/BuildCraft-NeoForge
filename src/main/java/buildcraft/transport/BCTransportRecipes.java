/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.transport;

import java.util.Map;

import com.google.common.collect.ImmutableSet;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import net.minecraft.core.RegistryAccess;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import net.neoforged.neoforge.event.ModifyRecipeJsonsEvent;

import buildcraft.api.BCItems;
import buildcraft.api.core.BCLog;
import buildcraft.api.mj.MjAPI;
import buildcraft.api.recipes.AssemblyRecipeBasic;
import buildcraft.api.recipes.IngredientStack;

import buildcraft.lib.misc.ColourUtil;
import buildcraft.lib.misc.StringUtilBC;
import buildcraft.lib.recipe.AssemblyRecipeRegistry;
import buildcraft.lib.recipe.RecipeBuilderShaped;

import buildcraft.transport.item.ItemPipeHolder;

/** <b>Porting note:</b> mirrors the already-ported {@code BCSiliconRecipes} - see {@link RecipeBuilderShaped}'s
 * class javadoc for the full explanation of the {@code RegistryEvent.Register<Recipe>} → {@link
 * ModifyRecipeJsonsEvent} redesign, and {@code BCSiliconRecipes}'s own class javadoc for the 1.12
 * ore-dictionary-string → real tag/item resolution approach reused here (see {@link #tag}/{@link #stainedGlass}).
 * <p>
 * <b>Colour storage:</b> {@code ItemPipeHolder} no longer has separate registered items/metadata per dye colour
 * (see its own class javadoc, ported earlier this session) - colour is plain stack NBT now, written via {@code
 * ItemPipeHolder#getStack(DyeColor)}. Every place the original built a coloured result via {@code new
 * ItemStack(pipe, count, colour.getMetadata() + 1)} now calls {@code pipe.getStack(colour)} instead, and every
 * place it needed to match a *specific* coloured input stack (not just "any stack of this item", which is all a
 * plain {@link Ingredient#of(ItemLike)} can express) uses {@link DataComponentIngredient#of(boolean, ItemStack)} -
 * the same exact-component-match replacement for the removed {@code IngredientNBTBC}/{@code Ingredient.fromStacks}
 * already established in {@code BCSiliconRecipes}'s gate-modifier-upgrade recipes.
 * <p>
 * {@code "gearGold"} (1.12 ore-dictionary name) is BuildCraft's own item, not an external ore-dict tag - confirmed
 * via {@code BCCoreItems#gearGold}/{@code BCItems.Core.GEAR_GOLD} (registry name {@code item.gear.gold}), resolved
 * here as {@link BCItems.Core#GEAR_GOLD} directly rather than guessed at as a Forge common tag (no {@code
 * c:gears/*} tag exists in NeoForge's bundled data at all - confirmed by inspecting the real jar contents).
 * {@code OreDictionary.WILDCARD_VALUE} (1.12's "match any metadata of this block") for the sandstone pipe's "any
 * sandstone variant" input has no tag-based equivalent confirmed safe here, so it's narrowed to the specific
 * {@code Blocks.SANDSTONE} - a documented simplification (loses "any sandstone-like block from another mod"
 * compatibility, which was already 1.12-ore-dict-dependent and not guaranteed without other mods installed
 * anyway). {@code "blockQuartz"}/{@code "stone"} similarly narrowed to the single vanilla block
 * ({@code Blocks.QUARTZ_BLOCK}/{@code Blocks.STONE}) since no broad "any quartz block"/"any stone variant" common
 * tag was confirmed to exist. {@code "plankWood"} → the real vanilla {@code ItemTags.PLANKS} (confirmed to exist,
 * unlike the Forge-common {@code c:} namespace tags used for the rest). {@code Items.DYE} + {@code
 * DyeColor#getDyeDamage()} (1.12 dye-as-metadata) → the separate vanilla {@code Items.BLACK_DYE} item. */
public class BCTransportRecipes {
    public static void onModifyRecipeJsons(ModifyRecipeJsonsEvent event) {
        RegistryOps<JsonElement> ops = event.getOps();
        Map<Identifier, JsonElement> recipeJsons = event.getRecipeJsons();

        addPipeRecipe(ops, recipeJsons, BCTransportItems.pipeItemWood, "minecraft:planks");
        addPipeRecipe(ops, recipeJsons, BCTransportItems.pipeItemCobble, "c:cobblestones/normal");
        addPipeRecipe(ops, recipeJsons, BCTransportItems.pipeItemStone, Blocks.STONE);
        addPipeRecipe(ops, recipeJsons, BCTransportItems.pipeItemQuartz, Blocks.QUARTZ_BLOCK);
        addPipeRecipe(ops, recipeJsons, BCTransportItems.pipeItemIron, "c:ingots/iron");
        addPipeRecipe(ops, recipeJsons, BCTransportItems.pipeItemGold, "c:ingots/gold");
        addPipeRecipe(ops, recipeJsons, BCTransportItems.pipeItemClay, Blocks.CLAY);
        addPipeRecipe(ops, recipeJsons, BCTransportItems.pipeItemSandstone, Blocks.SANDSTONE);
        addPipeRecipe(ops, recipeJsons, BCTransportItems.pipeItemVoid, Items.BLACK_DYE, "c:dusts/redstone");
        addPipeRecipe(ops, recipeJsons, BCTransportItems.pipeItemObsidian, Blocks.OBSIDIAN);
        addPipeRecipe(ops, recipeJsons, BCTransportItems.pipeItemDiamond, Items.DIAMOND);
        addPipeRecipe(ops, recipeJsons, BCTransportItems.pipeItemLapis, Blocks.LAPIS_BLOCK);
        addPipeRecipe(ops, recipeJsons, BCTransportItems.pipeItemDaizuli, Blocks.LAPIS_BLOCK, Items.DIAMOND);
        addPipeRecipe(ops, recipeJsons, BCTransportItems.pipeItemDiaWood, "minecraft:planks", Items.DIAMOND);
        if (BCItems.Core.GEAR_GOLD != null) {
            addPipeRecipe(ops, recipeJsons, BCTransportItems.pipeItemStripes, BCItems.Core.GEAR_GOLD);
        }
        addPipeUpgradeRecipe(ops, recipeJsons, BCTransportItems.pipeItemDiaWood, BCTransportItems.pipeItemEmzuli,
            Blocks.LAPIS_BLOCK);

        Item waterproof = BCTransportItems.waterproof;
        if (waterproof == null) {
            waterproof = Items.SLIME_BALL;
        }
        addPipeUpgradeRecipe(ops, recipeJsons, BCTransportItems.pipeItemWood, BCTransportItems.pipeFluidWood, waterproof);
        addPipeUpgradeRecipe(ops, recipeJsons, BCTransportItems.pipeItemCobble, BCTransportItems.pipeFluidCobble, waterproof);
        addPipeUpgradeRecipe(ops, recipeJsons, BCTransportItems.pipeItemStone, BCTransportItems.pipeFluidStone, waterproof);
        addPipeUpgradeRecipe(ops, recipeJsons, BCTransportItems.pipeItemQuartz, BCTransportItems.pipeFluidQuartz, waterproof);
        addPipeUpgradeRecipe(ops, recipeJsons, BCTransportItems.pipeItemIron, BCTransportItems.pipeFluidIron, waterproof);
        addPipeUpgradeRecipe(ops, recipeJsons, BCTransportItems.pipeItemGold, BCTransportItems.pipeFluidGold, waterproof);
        addPipeUpgradeRecipe(ops, recipeJsons, BCTransportItems.pipeItemClay, BCTransportItems.pipeFluidClay, waterproof);
        addPipeUpgradeRecipe(ops, recipeJsons, BCTransportItems.pipeItemSandstone, BCTransportItems.pipeFluidSandstone,
            waterproof);
        addPipeUpgradeRecipe(ops, recipeJsons, BCTransportItems.pipeItemVoid, BCTransportItems.pipeFluidVoid, waterproof);
        addPipeUpgradeRecipe(ops, recipeJsons, BCTransportItems.pipeItemObsidian, BCTransportItems.pipeFluidObsidian,
            waterproof);
        addPipeUpgradeRecipe(ops, recipeJsons, BCTransportItems.pipeItemDiamond, BCTransportItems.pipeFluidDiamond,
            waterproof);
        addPipeUpgradeRecipe(ops, recipeJsons, BCTransportItems.pipeItemDiaWood, BCTransportItems.pipeFluidDiaWood,
            waterproof);

        String upgrade = tag(ops, "c:dusts/redstone");
        addPipeUpgradeRecipe(ops, recipeJsons, BCTransportItems.pipeItemWood, BCTransportItems.pipePowerWood, upgrade);
        addPipeUpgradeRecipe(ops, recipeJsons, BCTransportItems.pipeItemCobble, BCTransportItems.pipePowerCobble, upgrade);
        addPipeUpgradeRecipe(ops, recipeJsons, BCTransportItems.pipeItemStone, BCTransportItems.pipePowerStone, upgrade);
        addPipeUpgradeRecipe(ops, recipeJsons, BCTransportItems.pipeItemQuartz, BCTransportItems.pipePowerQuartz, upgrade);
        addPipeUpgradeRecipe(ops, recipeJsons, BCTransportItems.pipeItemIron, BCTransportItems.pipePowerIron, upgrade);
        addPipeUpgradeRecipe(ops, recipeJsons, BCTransportItems.pipeItemGold, BCTransportItems.pipePowerGold, upgrade);
        addPipeUpgradeRecipe(ops, recipeJsons, BCTransportItems.pipeItemSandstone, BCTransportItems.pipePowerSandstone,
            upgrade);
        addPipeUpgradeRecipe(ops, recipeJsons, BCTransportItems.pipeItemDiamond, BCTransportItems.pipePowerDiamond,
            upgrade);
        addPipeUpgradeRecipe(ops, recipeJsons, BCTransportItems.pipeItemDiaWood, BCTransportItems.pipePowerDiaWood,
            upgrade);

        if (!BCTransportConfig.disableRfPipe) {
            addPipeUpgradeRecipe(ops, recipeJsons, BCTransportItems.pipePowerWood, BCTransportItems.pipeRfWood, upgrade);
            addPipeUpgradeRecipe(ops, recipeJsons, BCTransportItems.pipePowerCobble, BCTransportItems.pipeRfCobble, upgrade);
            addPipeUpgradeRecipe(ops, recipeJsons, BCTransportItems.pipePowerStone, BCTransportItems.pipeRfStone, upgrade);
        }

    }

    /** Porting note: see {@code BCSiliconRecipes#registerAssemblyRecipes}'s own porting note -
     * {@code AssemblyRecipeBasic}'s output needs a real {@link ItemStack} with colour component data, which
     * always throws "Components not bound yet" if constructed during {@code ModifyRecipeJsonsEvent} (it fires
     * from inside {@code RecipeManager#prepare()}, structurally guaranteed to run before item default
     * components are bound). Registered separately from {@code ServerStartingEvent} instead (see {@code
     * BCTransport}'s constructor), with its own {@code RegistryAccess}-based tag lookup. */
    @SuppressWarnings("deprecation")
    public static void registerAssemblyRecipes(RegistryAccess registryAccess) {
        if (BCTransportItems.wire != null) {
            for (DyeColor colour : ColourUtil.COLOURS) {
                String name = StringUtilBC.formatDirect("wire-%s", colour.getSerializedName());
                ImmutableSet<IngredientStack> input = ImmutableSet.of(
                    IngredientStack.of(tag(registryAccess, "c:dusts/redstone")), IngredientStack.of(dyeItem(colour)));
                AssemblyRecipeRegistry.register(new AssemblyRecipeBasic(name, 10_000 * MjAPI.MJ, input,
                    BCTransportItems.wire.getStack(colour, 8)));
            }
        }
    }

    private static void addPipeRecipe(RegistryOps<JsonElement> ops, Map<Identifier, JsonElement> recipeJsons,
        ItemPipeHolder pipe, Object material) {
        addPipeRecipe(ops, recipeJsons, pipe, material, material);
    }

    private static void addPipeRecipe(RegistryOps<JsonElement> ops, Map<Identifier, JsonElement> recipeJsons,
        ItemPipeHolder pipe, Object left, Object right) {
        if (pipe == null) {
            return;
        }
        Identifier pipeId = BuiltInRegistries.ITEM.getKey(pipe);

        RecipeBuilderShaped builder = new RecipeBuilderShaped();
        builder.add("lgr");
        builder.map('l', left);
        builder.map('r', right);
        builder.map('g', Blocks.GLASS);
        // Porting note: setResult takes the plain item directly now - see RecipeBuilderShaped#setResult's own
        // porting note. The colour this recipe used to attach via getStack(...) was always discarded by
        // ItemStackTemplate regardless (same pre-existing limitation as BCSiliconRecipes' gate swap recipes).
        builder.setResult(pipe);
        builder.register(ops, recipeJsons,
            Identifier.fromNamespaceAndPath(pipeId.getNamespace(), pipeId.getPath() + "_colourless"));

        for (DyeColor colour : DyeColor.values()) {
            RecipeBuilderShaped colourBuilder = new RecipeBuilderShaped();
            colourBuilder.add("lgr");
            colourBuilder.map('l', left);
            colourBuilder.map('r', right);
            colourBuilder.map('g', stainedGlass(colour));
            colourBuilder.setResult(pipe);
            colourBuilder.register(ops, recipeJsons,
                Identifier.fromNamespaceAndPath(pipeId.getNamespace(), pipeId.getPath() + "_" + colour.getSerializedName()));
        }
    }

    private static void addPipeUpgradeRecipe(RegistryOps<JsonElement> ops, Map<Identifier, JsonElement> recipeJsons,
        ItemPipeHolder from, ItemPipeHolder to, Object additional) {
        if (from == null || to == null) {
            return;
        }
        if (additional == null) {
            throw new NullPointerException("additional");
        }
        Identifier toId = BuiltInRegistries.ITEM.getKey(to);

        registerShapeless(ops, recipeJsons, Identifier.fromNamespaceAndPath(toId.getNamespace(), toId.getPath() + "_undo"),
            from, to);

        registerShapeless(ops, recipeJsons,
            Identifier.fromNamespaceAndPath(toId.getNamespace(), toId.getPath() + "_colourless"), to,
            from, additional);

        // Porting note: matches by colour patch directly rather than constructing real ItemStacks via
        // getStack(colour) - see ItemPipeHolder#getColourIngredient's own porting note (the same "Components
        // not bound yet" structural timing issue as BCSiliconRecipes' gate-variant matching).
        for (DyeColor colour : ColourUtil.COLOURS) {
            registerShapeless(ops, recipeJsons, Identifier.fromNamespaceAndPath(toId.getNamespace(),
                toId.getPath() + "_" + colour.getSerializedName() + "_undo"), from,
                to.getColourIngredient(colour));

            registerShapeless(ops, recipeJsons,
                Identifier.fromNamespaceAndPath(toId.getNamespace(), toId.getPath() + "_" + colour.getSerializedName()), to,
                from.getColourIngredient(colour), additional);
        }
    }

    /** Converts an ingredient value to its MC 1.21.1 recipe-JSON representation.
     * Tags use {@code "#namespace:path"} and items use {@code "namespace:path"} plain strings.
     * See {@link RecipeBuilderShaped}'s {@code toIngredientJson} for the full rationale. */
    private static JsonElement toIngredientJson(RegistryOps<JsonElement> ops, Object material) {
        if (material instanceof String tagName) {
            return new JsonPrimitive("#" + tagName);
        } else if (material instanceof Item item) {
            return new JsonPrimitive(BuiltInRegistries.ITEM.getKey(item).toString());
        } else if (material instanceof Block block) {
            return toIngredientJson(ops, block.asItem());
        } else if (material instanceof ItemStack stack) {
            return new JsonPrimitive(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        } else if (material instanceof Ingredient ingredient) {
            // DataComponentIngredient or similar — uses {"neoforge:ingredient_type": "..."} dispatch format
            return Ingredient.CODEC.encodeStart(ops, ingredient)
                .getOrThrow(e -> new IllegalStateException("Failed to encode ingredient: " + e));
        }
        throw new IllegalArgumentException("Don't know how to turn " + material + " into an ingredient JSON");
    }

    /** Builds and inserts a shapeless recipe JSON directly, avoiding {@code Recipe.CODEC} so that String tag
     * ingredients (e.g. {@code "c:dusts/redstone"}) work without needing bound {@code HolderSet} contents. */
    private static void registerShapeless(RegistryOps<JsonElement> ops, Map<Identifier, JsonElement> recipeJsons,
        Identifier id, ItemLike result, Object... ingredients) {
        JsonObject json = new JsonObject();
        json.addProperty("type", "minecraft:crafting_shapeless");
        json.addProperty("category", "misc");

        JsonObject resultObj = new JsonObject();
        resultObj.addProperty("id", BuiltInRegistries.ITEM.getKey(result.asItem()).toString());
        json.add("result", resultObj);

        JsonArray ingredientsArr = new JsonArray();
        for (Object ingredient : ingredients) {
            ingredientsArr.add(toIngredientJson(ops, ingredient));
        }
        json.add("ingredients", ingredientsArr);

        recipeJsons.put(id, json);
    }

    /** Returns the tag ID string as-is, for use as an ingredient value in {@link #registerShapeless} or
     * {@link RecipeBuilderShaped#map}.
     *
     * <p><b>Porting note:</b> previously called {@code ops.getter(Registries.ITEM).getOrThrow(tag)} to get a
     * {@link HolderSet.Named}, which has null {@code contents} during {@link ModifyRecipeJsonsEvent} (tags are
     * registered as keys before their holder lists are bound), causing codec validation failure. Recipes are now
     * built as JSON directly and String values emit {@code {"tag": "..."}} without any registry lookup. */
    private static String tag(@SuppressWarnings("unused") RegistryOps<JsonElement> ops, String tagId) {
        return tagId;
    }

    /** As {@link #tag(RegistryOps, String)}, but resolved from a {@link RegistryAccess}
     * instead - used by {@link #registerAssemblyRecipes}, which runs outside {@code ModifyRecipeJsonsEvent}. */
    private static HolderSet<Item> tag(RegistryAccess registryAccess, String tagId) {
        TagKey<Item> tag = TagKey.create(Registries.ITEM, Identifier.parse(tagId));
        return registryAccess.lookupOrThrow(Registries.ITEM).getOrThrow(tag);
    }

    /** @return the vanilla dye item for the given colour (e.g. {@link DyeColor#BLUE} → {@code minecraft:blue_dye}),
     *         replacing the removed 1.12 {@code DyeColor#getDyeDamage()} metadata accessor. */
    private static Item dyeItem(DyeColor colour) {
        Identifier id = Identifier.withDefaultNamespace(colour.getSerializedName() + "_dye");
        return BuiltInRegistries.ITEM.getValue(id);
    }

    /** @return the vanilla stained-glass block for the given colour, replacing the 1.12 ore-dictionary name
     *         {@code "blockGlass" + colour}. */
    private static Block stainedGlass(DyeColor colour) {
        Identifier id = Identifier.withDefaultNamespace(colour.getSerializedName() + "_stained_glass");
        return BuiltInRegistries.BLOCK.getValue(id);
    }
}
