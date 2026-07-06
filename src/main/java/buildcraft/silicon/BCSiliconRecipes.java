/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.silicon;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import com.google.common.collect.ImmutableSet;
import com.google.common.collect.ImmutableSet.Builder;
import com.google.gson.JsonElement;
import com.mojang.serialization.DataResult;

import net.minecraft.core.RegistryAccess;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.resources.Identifier;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import net.neoforged.neoforge.event.ModifyRecipeJsonsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import buildcraft.api.BCItems;
import buildcraft.api.core.BCLog;
import buildcraft.api.enums.EnumEngineType;
import buildcraft.api.enums.EnumRedstoneChipset;
import buildcraft.api.mj.MjAPI;
import buildcraft.api.recipes.AssemblyRecipe;
import buildcraft.api.recipes.AssemblyRecipeBasic;
import buildcraft.api.recipes.IngredientStack;

import buildcraft.lib.misc.ColourUtil;
import buildcraft.lib.misc.StringUtilBC;
import buildcraft.lib.recipe.AssemblyRecipeRegistry;
import buildcraft.lib.recipe.RecipeBuilderShaped;

import buildcraft.core.BCCoreBlocks;
import buildcraft.core.BCCoreItems;
import buildcraft.silicon.gate.EnumGateLogic;
import buildcraft.silicon.gate.EnumGateMaterial;
import buildcraft.silicon.gate.EnumGateModifier;
import buildcraft.silicon.gate.GateVariant;
import buildcraft.silicon.item.ItemPluggableGate;
import buildcraft.silicon.recipe.FacadeAssemblyRecipes;
import buildcraft.silicon.recipe.FacadeSwapRecipe;

/** <b>Porting note:</b> see {@link RecipeBuilderShaped}'s class javadoc for the full explanation of the
 * crafting-table-recipe registration redesign this file follows ({@code RegistryEvent.Register<Recipe>} →
 * {@link ModifyRecipeJsonsEvent}; constructed {@code Recipe} objects are encoded to JSON via their own codec and
 * inserted into the event's map, since there's no longer a way to register a recipe instance directly).
 * <p>
 * 1.12 ore-dictionary name strings (e.g. {@code "ingotIron"}, {@code "dustRedstone"}) passed to
 * {@code IngredientStack.of(String)} are gone - {@link IngredientStack#of(Object)} no longer accepts a bare
 * {@code String} at all (confirmed by reading its own already-ported source), so each is resolved here to either
 * a real common item tag (via {@link net.neoforged.neoforge.common.Tags.Items}, confirmed against the real
 * NeoForge {@code Tags.java} source) or a specific vanilla item, instead.
 * <p>
 * {@code DyeColor#getDyeDamage()} (1.12 dye-as-metadata) is gone - dyes are separate registered items now,
 * resolved here via {@code <colour>_dye} naming. {@code DyeColor#getUnlocalizedName()} → {@code getSerializedName()}
 * (established earlier in this port, see {@code LocaleUtil}).
 * <p>
 * <b>Known remaining gap (intentionally not addressed here):</b> {@code scanForJsonRecipes()} (BC's own custom
 * {@code assembly_recipes_pre_mj} JSON format, unrelated to vanilla crafting recipes) is commented out below -
 * it needs a proper {@code SimpleJsonResourceReloadListener} registered via {@code AddServerReloadListenersEvent}
 * instead of manually walking {@code ModList} mod files - tracked separately rather than guessed at here.
 * {@link FacadeSwapRecipe} itself has been fully ported off the removed 1.12 {@code IRecipe} interface (see its
 * own class javadoc) and its {@link RecipeSerializer} is registered below via {@link #RECIPE_SERIALIZERS} - but
 * the recipe only actually exists in-game once a {@code data/buildcraftsilicon/recipe/facade_swap.json} file
 * (referencing the registered serializer id) is added, which is asset work out of scope here.
 * <p>
 * <b>Event registration:</b> {@code @Mod.EventBusSubscriber}/{@code @SubscribeEvent} class-level
 * auto-registration isn't the convention this port actually uses anywhere else (every other module registers
 * listeners explicitly via {@code modBus.addListener(...)}/{@code NeoForge.EVENT_BUS.addListener(...)} from its
 * {@code BCXxx} constructor) - confirmed {@link ModifyRecipeJsonsEvent}'s own javadoc states it fires "on the
 * logical server via {@code NeoForge.EVENT_BUS}" (a global-bus event, not mod-bus), so {@link #onModifyRecipeJsons}
 * is registered the same explicit way via {@code NeoForge.EVENT_BUS.addListener(BCSiliconRecipes
 * ::onModifyRecipeJsons)} from {@code BCSilicon}'s constructor instead.
 * <p>
 * {@link buildcraft.api.recipes.AssemblyRecipe}/{@link buildcraft.api.recipes.AssemblyRecipeBasic} are marked
 * {@code @Deprecated} ("TEMPORARY CLASS DO NOT USE!") in BC's own API - this predates the NeoForge port entirely
 * (it's BC's own pre-existing internal warning against extending the assembly-recipe system further, not a
 * removed/changed Forge API), and there's no alternative class to migrate to, so the warning is suppressed at
 * class level here rather than worked around. */
public class BCSiliconRecipes {

    private static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
        DeferredRegister.create(BuiltInRegistries.RECIPE_SERIALIZER, BCSilicon.MODID);
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<FacadeSwapRecipe>> FACADE_SWAP =
        RECIPE_SERIALIZERS.register("facade_swap", () -> FacadeSwapRecipe.SERIALIZER);

    public static void register(IEventBus modBus) {
        RECIPE_SERIALIZERS.register(modBus);
    }

    public static void onModifyRecipeJsons(ModifyRecipeJsonsEvent event) {
        RegistryOps<JsonElement> ops = event.getOps();
        Map<Identifier, JsonElement> recipeJsons = event.getRecipeJsons();

        if (BCSiliconItems.plugGate != null) {
            // You can craft some of the basic gate types in a normal crafting table
            RecipeBuilderShaped builder = new RecipeBuilderShaped();
            builder.add(" m ");
            builder.add("mrm");
            builder.add(" b ");
            builder.map('r', tag(ops, "c:dusts/redstone"));
            builder.map('b', BCItems.Transport.PLUG_BLOCKER, Blocks.COBBLESTONE);

            // Base craftable types

            builder.map('m', Items.BRICK);
            makeGateRecipe(builder, ops, recipeJsons, EnumGateMaterial.CLAY_BRICK, EnumGateModifier.NO_MODIFIER);

            builder.map('m', tag(ops, "c:ingots/iron"));
            makeGateRecipe(builder, ops, recipeJsons, EnumGateMaterial.IRON, EnumGateModifier.NO_MODIFIER);

            builder.map('m', Items.NETHER_BRICK);
            makeGateRecipe(builder, ops, recipeJsons, EnumGateMaterial.NETHER_BRICK, EnumGateModifier.NO_MODIFIER);

            // Iron modifier addition
            GateVariant variant =
                new GateVariant(EnumGateLogic.AND, EnumGateMaterial.IRON, EnumGateModifier.NO_MODIFIER);
            builder = new RecipeBuilderShaped();
            builder.add(" m ");
            builder.add("mgm");
            builder.add(" m ");
            builder.map('g', gateVariantIngredient(variant));

            builder.map('m', dyeItem(DyeColor.BLUE));
            makeGateRecipe(builder, ops, recipeJsons, EnumGateMaterial.IRON, EnumGateModifier.LAPIS);

            builder.map('m', Items.QUARTZ);
            makeGateRecipe(builder, ops, recipeJsons, EnumGateMaterial.IRON, EnumGateModifier.QUARTZ);

            // And Gate <-> Or Gate (shapeless)
            // TODO: Create a recipe class for this instead!
            for (EnumGateMaterial material : EnumGateMaterial.VALUES) {
                if (material == EnumGateMaterial.CLAY_BRICK) {
                    continue;
                }
                for (EnumGateModifier modifier : EnumGateModifier.VALUES) {
                    GateVariant varAnd = new GateVariant(EnumGateLogic.AND, material, modifier);
                    GateVariant varOr = new GateVariant(EnumGateLogic.OR, material, modifier);

                    String regNamePrefix =
                        BuiltInRegistries.ITEM.getKey(BCSiliconItems.plugGate.get()) + "_" + modifier.tag + "_" + material.tag;
                    registerSwapRecipe(ops, recipeJsons, regNamePrefix + "_or", varAnd);
                    registerSwapRecipe(ops, recipeJsons, regNamePrefix + "_and", varOr);
                }
            }
        }

        // TODO: scanForJsonRecipes() (BC's own custom assembly_recipes_pre_mj JSON format) needs porting to a
        // real SimpleJsonResourceReloadListener registered via AddServerReloadListenersEvent instead of manually
        // walking ModList's mod files - tracked separately (see class javadoc).
    }

    /** Porting note: {@link buildcraft.api.recipes.AssemblyRecipeBasic}'s {@code output}/{@code input} need real
     * {@link ItemStack}s with actual component data (colours, gate variants, redstone-chipset tiers, etc.) -
     * unlike the vanilla crafting-table recipes above, this can't be reduced to a plain Item+count. Since {@code
     * ModifyRecipeJsonsEvent} fires from inside {@code RecipeManager#prepare()}, which is <i>structurally
     * guaranteed</i> to run before {@code ReloadableServerResources#updateComponentsAndStaticRegistryTags()}
     * binds every item's default components (confirmed by reading {@code ReloadableServerResources}'s own
     * source: {@code loadResources(...)} only computes the pending bindings and stores them on the result -
     * binding only actually happens later, in a separate method NeoForge calls once the reload itself
     * completes) - constructing an {@code ItemStack} here always throws "Components not bound yet", regardless
     * of timing tricks. This is therefore registered separately, from {@code ServerStartingEvent} (fired well
     * after that binding step; see {@code BCSilicon}'s constructor), with its own {@code RegistryAccess}-based
     * tag lookup since {@code ModifyRecipeJsonsEvent}'s {@code RegistryOps} isn't available there. */
    @SuppressWarnings("deprecation")
    public static void registerAssemblyRecipes(RegistryAccess registryAccess) {
        if (BCSiliconItems.plugPulsar != null) {
            ItemStack output = new ItemStack(BCSiliconItems.plugPulsar.get());

            ItemStack redstoneEngine;
            if (BCCoreBlocks.engine != null) {
                redstoneEngine = BCCoreBlocks.engine.get().getStack(EnumEngineType.WOOD);
            } else {
                redstoneEngine = new ItemStack(Blocks.REDSTONE_BLOCK);
            }

            Set<IngredientStack> input = new HashSet<>();
            input.add(new IngredientStack(Ingredient.of(redstoneEngine.getItem())));
            input.add(new IngredientStack(Ingredient.of(tag(registryAccess, "c:ingots/iron")), 2));
            AssemblyRecipe recipe = new AssemblyRecipeBasic("plug_pulsar", 1000 * MjAPI.MJ, input, output);
            AssemblyRecipeRegistry.register(recipe);
        }
        if (BCSiliconItems.plugGate != null) {
            IngredientStack lapis = IngredientStack.of(tag(registryAccess, "c:gems/lapis"));
            makeGateAssembly(20_000, EnumGateMaterial.IRON, EnumGateModifier.NO_MODIFIER, EnumRedstoneChipset.IRON);
            makeGateAssembly(40_000, EnumGateMaterial.NETHER_BRICK, EnumGateModifier.NO_MODIFIER,
                EnumRedstoneChipset.IRON, IngredientStack.of(new ItemStack(Blocks.NETHER_BRICKS)));
            makeGateAssembly(80_000, EnumGateMaterial.GOLD, EnumGateModifier.NO_MODIFIER, EnumRedstoneChipset.GOLD);

            makeGateModifierAssembly(40_000, EnumGateMaterial.IRON, EnumGateModifier.LAPIS, lapis);
            makeGateModifierAssembly(60_000, EnumGateMaterial.IRON, EnumGateModifier.QUARTZ,
                IngredientStack.of(EnumRedstoneChipset.QUARTZ.getStack()));
            makeGateModifierAssembly(80_000, EnumGateMaterial.IRON, EnumGateModifier.DIAMOND,
                IngredientStack.of(EnumRedstoneChipset.DIAMOND.getStack()));

            makeGateModifierAssembly(80_000, EnumGateMaterial.NETHER_BRICK, EnumGateModifier.LAPIS, lapis);
            makeGateModifierAssembly(100_000, EnumGateMaterial.NETHER_BRICK, EnumGateModifier.QUARTZ,
                IngredientStack.of(EnumRedstoneChipset.QUARTZ.getStack()));
            makeGateModifierAssembly(120_000, EnumGateMaterial.NETHER_BRICK, EnumGateModifier.DIAMOND,
                IngredientStack.of(EnumRedstoneChipset.DIAMOND.getStack()));

            makeGateModifierAssembly(100_000, EnumGateMaterial.GOLD, EnumGateModifier.LAPIS, lapis);
            makeGateModifierAssembly(140_000, EnumGateMaterial.GOLD, EnumGateModifier.QUARTZ,
                IngredientStack.of(EnumRedstoneChipset.QUARTZ.getStack()));
            makeGateModifierAssembly(180_000, EnumGateMaterial.GOLD, EnumGateModifier.DIAMOND,
                IngredientStack.of(EnumRedstoneChipset.DIAMOND.getStack()));
        }

        if (BCSiliconItems.plugLightSensor != null) {
            AssemblyRecipeRegistry.register(new AssemblyRecipeBasic("light-sensor", 500 * MjAPI.MJ,
                ImmutableSet.of(IngredientStack.of(Blocks.DAYLIGHT_DETECTOR)),
                new ItemStack(BCSiliconItems.plugLightSensor.get())));
        }

        if (BCSiliconItems.plugTimer != null) {
            AssemblyRecipeRegistry.register(new AssemblyRecipeBasic("timer", 500 * MjAPI.MJ,
                ImmutableSet.of(IngredientStack.of(Items.CLOCK)),
                new ItemStack(BCSiliconItems.plugTimer.get())));
        }

        if (BCSiliconItems.plugFacade != null) {
            AssemblyRecipeRegistry.register(FacadeAssemblyRecipes.INSTANCE);
            // FacadeSwapRecipe's RecipeSerializer is registered via RECIPE_SERIALIZERS (see class javadoc) -
            // the recipe itself still needs a data/buildcraftsilicon/recipe/facade_swap.json on disk to exist
            // in-game, which is asset work out of scope here.
        }

        if (BCSiliconItems.plugLens != null) {
            for (DyeColor colour : ColourUtil.COLOURS) {
                String name = StringUtilBC.formatDirect("lens-regular-%s", colour.getSerializedName());
                IngredientStack stainedGlass = IngredientStack.of(stainedGlassItem(colour));
                ImmutableSet<IngredientStack> input = ImmutableSet.of(stainedGlass);
                ItemStack output = BCSiliconItems.plugLens.get().getStack(colour, false);
                AssemblyRecipeRegistry.register(new AssemblyRecipeBasic(name, 500 * MjAPI.MJ, input, output));

                name = StringUtilBC.formatDirect("lens-filter-%s", colour.getSerializedName());
                output = BCSiliconItems.plugLens.get().getStack(colour, true);
                input = ImmutableSet.of(stainedGlass, IngredientStack.of(new ItemStack(Blocks.IRON_BARS)));
                AssemblyRecipeRegistry.register(new AssemblyRecipeBasic(name, 500 * MjAPI.MJ, input, output));
            }

            IngredientStack glass = IngredientStack.of(Items.GLASS);
            ImmutableSet<IngredientStack> input = ImmutableSet.of(glass);
            ItemStack output = BCSiliconItems.plugLens.get().getStack(null, false);
            AssemblyRecipeRegistry.register(new AssemblyRecipeBasic("lens-regular", 500 * MjAPI.MJ, input, output));

            output = BCSiliconItems.plugLens.get().getStack(null, true);
            input = ImmutableSet.of(glass, IngredientStack.of(new ItemStack(Blocks.IRON_BARS)));
            AssemblyRecipeRegistry.register(new AssemblyRecipeBasic("lens-filter", 500 * MjAPI.MJ, input, output));
        }

        if (BCSiliconItems.redstoneChipset != null) {
            ImmutableSet<IngredientStack> input = ImmutableSet.of(IngredientStack.of(tag(registryAccess, "c:dusts/redstone")));
            ItemStack output = EnumRedstoneChipset.RED.getStack(1);
            AssemblyRecipeRegistry
                .register(new AssemblyRecipeBasic("redstone_chipset", 10000 * MjAPI.MJ, input, output));

            input = ImmutableSet.of(IngredientStack.of(tag(registryAccess, "c:dusts/redstone")), IngredientStack.of(tag(registryAccess, "c:ingots/iron")));
            output = EnumRedstoneChipset.IRON.getStack(1);
            AssemblyRecipeRegistry.register(new AssemblyRecipeBasic("iron_chipset", 20000 * MjAPI.MJ, input, output));

            input = ImmutableSet.of(IngredientStack.of(tag(registryAccess, "c:dusts/redstone")), IngredientStack.of(tag(registryAccess, "c:ingots/gold")));
            output = EnumRedstoneChipset.GOLD.getStack(1);
            AssemblyRecipeRegistry.register(new AssemblyRecipeBasic("gold_chipset", 40000 * MjAPI.MJ, input, output));

            input = ImmutableSet.of(IngredientStack.of(tag(registryAccess, "c:dusts/redstone")), IngredientStack.of(tag(registryAccess, "c:gems/quartz")));
            output = EnumRedstoneChipset.QUARTZ.getStack(1);
            AssemblyRecipeRegistry.register(new AssemblyRecipeBasic("quartz_chipset", 60000 * MjAPI.MJ, input, output));

            input = ImmutableSet.of(IngredientStack.of(tag(registryAccess, "c:dusts/redstone")), IngredientStack.of(tag(registryAccess, "c:gems/diamond")));
            output = EnumRedstoneChipset.DIAMOND.getStack(1);
            AssemblyRecipeRegistry
                .register(new AssemblyRecipeBasic("diamond_chipset", 80000 * MjAPI.MJ, input, output));
        }

        if (BCSiliconItems.gateCopier != null) {
            ImmutableSet.Builder<IngredientStack> input = ImmutableSet.builder();
            if (BCCoreItems.wrench != null) {
                input.add(IngredientStack.of(BCCoreItems.wrench.get()));
            } else {
                input.add(IngredientStack.of(Items.STICK));
                input.add(IngredientStack.of(Items.IRON_INGOT));
            }

            if (BCSiliconItems.redstoneChipset != null) {
                input.add(IngredientStack.of(EnumRedstoneChipset.IRON.getStack(1)));
            } else {
                input.add(IngredientStack.of(tag(registryAccess, "c:dusts/redstone")));
                input.add(IngredientStack.of(tag(registryAccess, "c:dusts/redstone")));
                input.add(IngredientStack.of(tag(registryAccess, "c:ingots/gold")));
            }

            AssemblyRecipeRegistry.register(
                new AssemblyRecipeBasic(
                    "gate_copier", 500 * MjAPI.MJ, input.build(), new ItemStack(BCSiliconItems.gateCopier.get())
                )
            );
        }

        // TODO: scanForJsonRecipes() (BC's own custom assembly_recipes_pre_mj JSON format) needs porting to a
        // real SimpleJsonResourceReloadListener registered via AddServerReloadListenersEvent instead of manually
        // walking ModList's mod files - tracked separately (see class javadoc).
    }

    /** Resolves a 1.12-style ore-dictionary name to a real modern item tag's {@link HolderSet}, e.g.
     * {@code "c:ingots/iron"}. See the class javadoc for why this replaces {@code IngredientStack.of(String)}.
     *
     * <p><b>Porting note:</b> {@code RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY)} (the
     * previous implementation) is the raw built-in registry view with no tag data merged in at all - tags are
     * loaded separately from datapacks and only resolvable through a registry access that's actually been bound
     * with that data, which is exactly what {@code ops} (passed in from {@code ModifyRecipeJsonsEvent} itself)
     * provides for this specific reload pass. */
    /** Returns the tag ID string as-is, for use as a {@link RecipeBuilderShaped#map} value.
     *
     * <p><b>Porting note:</b> previously called {@code ops.getter(Registries.ITEM).getOrThrow(tag)} to resolve
     * a {@link HolderSet.Named}, which returns null {@code contents} during {@link ModifyRecipeJsonsEvent}
     * (tags are registered as keys before their holder lists are bound), causing codec validation failure.
     * {@link RecipeBuilderShaped} now builds recipe JSON directly and emits {@code {"tag": "..."}} for String
     * values, so the tag ID string is all that's needed here — no resolution at event time. */
    private static String tag(@SuppressWarnings("unused") RegistryOps<JsonElement> ops, String tagId) {
        return tagId;
    }

    /** As {@link #tag(RegistryOps, String)}, but resolved from a {@link RegistryAccess}
     * instead - used by {@link #registerAssemblyRecipes}, which runs outside {@code ModifyRecipeJsonsEvent} (so
     * no {@code RegistryOps} is available) but still needs tag-aware item lookups. */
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

    /** @return the vanilla stained-glass block item for the given colour, replacing the 1.12 ore-dictionary name
     *         {@code "blockGlass" + colour}. */
    private static Item stainedGlassItem(DyeColor colour) {
        Identifier id = Identifier.withDefaultNamespace(colour.getSerializedName() + "_stained_glass");
        return BuiltInRegistries.ITEM.getValue(id);
    }

    /** Builds a 1x1 shaped "swap" recipe (matching a specific gate variant → the plain gate item) and inserts it
     * into the event's recipe-JSON map. Used for the AND-gate ↔ OR-gate conversion recipes, which need to match
     * the input by exact component data (the gate's encoded variant), not just by item.
     *
     * <p><b>Porting note:</b> takes the {@link GateVariant} directly rather than a constructed {@link ItemStack}
     * - see {@link #gateVariantIngredient}'s own porting note for why ({@code ModifyRecipeJsonsEvent} can never
     * safely construct one). The output is always just the plain gate item - {@link ItemStackTemplate} discards
     * component data regardless (matching the original behaviour, which built an AND/OR-specific output stack
     * only to have its variant NBT silently dropped at this exact spot anyway). */
    private static void registerSwapRecipe(RegistryOps<JsonElement> ops, Map<Identifier, JsonElement> recipeJsons,
        String id, GateVariant inputVariant) {
        Ingredient ingredient = gateVariantIngredient(inputVariant);
        ShapedRecipePattern pattern = ShapedRecipePattern.of(Map.of('i', ingredient), "i");
        ShapedRecipe recipe = new ShapedRecipe(
            new Recipe.CommonInfo(true), new CraftingRecipe.CraftingBookInfo(CraftingBookCategory.MISC, ""), pattern,
            new ItemStackTemplate(BCSiliconItems.plugGate.get(), 1)
        );
        DataResult<JsonElement> encoded = Recipe.CODEC.encodeStart(ops, recipe);
        Identifier recipeId = Identifier.parse(id);
        encoded.ifSuccess(json -> recipeJsons.put(recipeId, json)).ifError(
            error -> BCLog.logger.error("[silicon.recipe] Failed to encode swap recipe {}: {}", id, error.message())
        );
    }

    /** Builds a {@link DataComponentPatch} carrying the same "gate" {@link CompoundTag} that {@link
     * ItemPluggableGate#getStack} would attach to a real stack (see its {@code NBTUtilBC.getItemData(stack)
     * .put("gate", variant.writeToNBT())} call), without ever constructing an {@link ItemStack}.
     *
     * <p><b>Porting note:</b> {@code ModifyRecipeJsonsEvent} fires from inside {@code RecipeManager#prepare()},
     * which is structurally guaranteed to run before item default components are bound (see {@link
     * #registerAssemblyRecipes}'s own porting note) - so {@code new ItemStack(item)} (which {@code getStack}
     * calls internally) always throws "Components not bound yet" here, no matter when within this event it's
     * called. {@link DataComponentPatch}/{@link CustomData} are plain data holders that don't touch {@code
     * Holder#components()} at all, so building the patch directly (mirroring the same {@code CUSTOM_DATA}
     * component {@code NBTUtilBC} itself is built on) sidesteps the problem entirely instead of chasing a "safe
     * point" that doesn't exist for this event. */
    private static DataComponentPatch gateVariantPatch(GateVariant variant) {
        CompoundTag root = new CompoundTag();
        root.put("gate", variant.writeToNBT());
        return DataComponentPatch.builder()
            .set(DataComponents.CUSTOM_DATA, CustomData.of(root))
            .build();
    }

    /** @return an exact-component-match {@link Ingredient} for the plain gate item carrying the given variant's
     *         NBT - see {@link #gateVariantPatch}'s porting note. */
    private static Ingredient gateVariantIngredient(GateVariant variant) {
        return DataComponentIngredient.of(true, gateVariantPatch(variant), BCSiliconItems.plugGate.get());
    }

    @SuppressWarnings("deprecation")
    private static void makeGateModifierAssembly(int multiplier, EnumGateMaterial material, EnumGateModifier modifier,
        IngredientStack... mods) {
        for (EnumGateLogic logic : EnumGateLogic.VALUES) {
            String name = StringUtilBC.formatDirect("gate-modifier-%s-%s-%s", logic.tag, material.tag, modifier.tag);
            GateVariant variantFrom = new GateVariant(logic, material, EnumGateModifier.NO_MODIFIER);
            ItemStack toUpgrade = BCSiliconItems.plugGate.get().getStack(variantFrom);
            ItemStack output = BCSiliconItems.plugGate.get().getStack(new GateVariant(logic, material, modifier));
            Builder<IngredientStack> inputBuilder = new ImmutableSet.Builder<>();
            inputBuilder.add(new IngredientStack(DataComponentIngredient.of(true, toUpgrade)));
            inputBuilder.add(mods);
            ImmutableSet<IngredientStack> input = inputBuilder.build();
            AssemblyRecipeRegistry.register((new AssemblyRecipeBasic(name, MjAPI.MJ * multiplier, input, output)));
        }
    }

    @SuppressWarnings("deprecation")
    private static void makeGateAssembly(int multiplier, EnumGateMaterial material, EnumGateModifier modifier,
        EnumRedstoneChipset chipset, IngredientStack... additional) {
        ImmutableSet.Builder<IngredientStack> temp = ImmutableSet.builder();
        temp.add(new IngredientStack(DataComponentIngredient.of(true, chipset.getStack())));
        temp.add(additional);
        ImmutableSet<IngredientStack> input = temp.build();

        String name = StringUtilBC.formatDirect("gate-and-%s-%s", material.tag, modifier.tag);
        ItemStack output = BCSiliconItems.plugGate.get().getStack(new GateVariant(EnumGateLogic.AND, material, modifier));
        AssemblyRecipeRegistry.register((new AssemblyRecipeBasic(name, MjAPI.MJ * multiplier, input, output)));

        name = StringUtilBC.formatDirect("gate-or-%s-%s", material.tag, modifier.tag);
        output = BCSiliconItems.plugGate.get().getStack(new GateVariant(EnumGateLogic.OR, material, modifier));
        AssemblyRecipeRegistry.register((new AssemblyRecipeBasic(name, MjAPI.MJ * multiplier, input, output)));
    }

    private static void makeGateRecipe(RecipeBuilderShaped builder, RegistryOps<JsonElement> ops,
        Map<Identifier, JsonElement> recipeJsons, EnumGateMaterial material, EnumGateModifier modifier) {
        // Porting note: the result is always reduced to a plain Item+count (see RecipeBuilderShaped#setResult's
        // own porting note) regardless of registerNbtAware - the GateVariant NBT this used to attach via
        // getStack(variant) was already silently discarded, so it's not constructed at all any more.
        builder.setResult(BCSiliconItems.plugGate.get());
        builder.registerNbtAware(ops, recipeJsons,
            Identifier.parse("buildcraftsilicon:plug_gate_create_" + material.tag + "_" + modifier.tag));
    }

    /* TODO: port scanForJsonRecipes()/readAndAddJsonRecipe() - BC's own custom assembly_recipes_pre_mj JSON
     * format. The 1.12 implementation walked every loaded mod's jar directly via Loader.instance()
     * .getActiveModList() + Forge's CraftingHelper.findFiles/getItemStack/getIngredient, none of which exist any
     * more. The modern replacement is a real SimpleJsonResourceReloadListener (which receives a ResourceManager
     * that already aggregates every mod's resources, so no manual jar-walking is needed) registered via
     * AddServerReloadListenersEvent - this is a substantial separate port, tracked outside this file (see class
     * javadoc), since it needs its own reload-listener class plus codec-based ingredient/itemstack parsing using
     * Ingredient.CODEC instead of the removed CraftingHelper helpers. The config-folder-scanning half (reading
     * user-editable recipe JSON from BCCoreConfig.configFolder) is unrelated to ResourceManager and would still
     * use Files.walkFileTree directly, same as before. */
}
