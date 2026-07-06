/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.transport.item;

import java.util.function.Consumer;

import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.resources.Identifier;
import net.minecraft.ChatFormatting;

import net.neoforged.neoforge.common.crafting.DataComponentIngredient;

import buildcraft.api.transport.pipe.IItemPipe;
import buildcraft.api.transport.pipe.PipeApi;
import buildcraft.api.transport.pipe.PipeDefinition;

import buildcraft.lib.item.IItemBuildCraft;
import buildcraft.lib.item.ItemBC_Neptune;
import buildcraft.lib.misc.ColourUtil;
import buildcraft.lib.misc.LocaleUtil;
import buildcraft.lib.misc.NBTUtilBC;
import buildcraft.lib.registry.TagManager;

import buildcraft.transport.BCTransportBlocks;

/** <b>Porting note:</b> {@code setMaxDamage(0)}/{@code setHasSubtypes(true)} (1.12) have no modern equivalent -
 * items are non-damageable by default now, and metadata subtypes don't exist at all. The colour encoded as
 * {@code stack.getMetadata()} (0 = uncoloured, 1-16 = {@code DyeColor.byId(meta - 1)}) moved to plain
 * stack NBT (the {@code NBTUtilBC#getItemData} pattern already used by {@code ItemWire}/{@code GateVariant}) -
 * {@link #getColour(ItemStack)}/{@link #getStack(DyeColor)} are the real read/write helpers; wherever pipe
 * items actually get dyed (a separate, not-yet-pasted recipe/crafting file) needs to be routed through
 * {@link #getStack(DyeColor)} once it's reached, rather than {@code stack.setItemDamage(...)}.
 * {@code addModelVariants}/{@code gnu.trove}/{@code ModelResourceLocation} dropped - same conclusion already
 * reached for the sibling {@code ItemRedstoneChipset}/{@code ItemWire} (no per-Item override hook exists any
 * more); doubly so here since every single variant index already pointed at the exact same shared model
 * ("pipe_item#inventory" for all 17), so nothing model-specific is actually lost. {@code getSubItems}/{@code
 * isInCreativeTab} dropped - {@code isInCreativeTab} doesn't exist on modern {@code Item} at all, and creative
 * tab population is now {@code CreativeModeTab.Builder#displayItems(...)} at tab-definition time, not a
 * per-Item override. {@code getItemStackDisplayName}/{@code getFontRenderer} -&gt; {@code
 * Item#getName(ItemStack)} (dropped {@code getFontRenderer}, no modern equivalent, same conclusion as {@code
 * ItemPluggableLens} - {@code SpecialColourFontRenderer} has since been deleted entirely and replaced by real
 * {@code Component}/{@code Style} RGB colouring via {@code ColourUtil#getTextFullTooltipSpecial}).
 * {@code setUnlocalizedName}/{@code getUnlocalizedName}/{@code getUnlocalizedName(ItemStack)}/{@code
 * setCreativeTab}/{@code getCreativeTab} - confirmed via {@link IItemBuildCraft}'s own porting-note javadoc
 * that none of these are required by the interface any more (registry name/locale/creative-tab are all handled
 * externally via {@code DeferredRegister}/lang JSON/{@code BuildCreativeModeTabContentsEvent}) - these were
 * pure overrides of now-nonexistent 1.12 {@code Item}/{@code BlockItem} methods, dropped entirely along with
 * their backing {@code unlocalizedName}/{@code creativeTab} fields. {@code addInformation} -&gt; {@code
 * appendHoverText} (matching the established {@code ItemList_BC8}/{@code ItemGateCopier} convention); its
 * tooltip-key derivation used the now-gone {@code unlocalizedName} field, rewritten to derive the same "tip."
 * key shape from {@link #id()} instead. {@code Identifier#getResourceDomain/getResourcePath} -&gt; {@code
 * getNamespace()/getPath()}. {@code I18n.format(...)} -&gt; {@code I18n.get(...)} (renamed). {@code
 * BlockItem(Block)} (1.12, single-arg) -&gt; {@code BlockItem(Block, Item.Properties)}. */
public class ItemPipeHolder extends BlockItem implements IItemBuildCraft, IItemPipe {
    private static final String NBT_COLOUR = "colour";

    public final PipeDefinition definition;
    private final String id;

    protected ItemPipeHolder(PipeDefinition definition, String tagId) {
        // Porting note: Item's own constructor (like Block's and Fluid's) creates an intrusive registry holder
        // immediately, so this can only run once BLOCK's RegisterEvent has fired (see PipeRegistry's own
        // porting note on why ~50 of these are now constructed lazily, inside their own item-registration
        // supplier, rather than eagerly during mod construction). It also calls Properties#effectiveDescriptionId(),
        // which throws "Item id not set" unless Properties#setId(...) was called first - see
        // ItemBC_Neptune#applyRegistryId's own porting note. The unnamed-construction path (tagId == "", via
        // ItemPipeHolder#create) has no tag to resolve a registry name from and is unused dead code (zero
        // callers - see PipeRegistry#createUnnamedItemForPipe), so it's left with this same pre-existing gap.
        super(BCTransportBlocks.pipeHolder.get(), ItemBC_Neptune.applyRegistryId(new Item.Properties(), tagId));
        this.definition = definition;
        this.id = tagId;
        if (!"".equals(id)) {
            init();
        }
    }

    /** Creates a new {@link ItemPipeHolder} without requiring a tag. */
    public static ItemPipeHolder create(PipeDefinition definition) {
        return new ItemPipeHolder(definition, "");
    }

    /** Creates a new {@link ItemPipeHolder} with a tag that will be taken from {@link TagManager}. */
    public static ItemPipeHolder createAndTag(PipeDefinition definition) {
        Identifier reg = definition.identifier;
        String tagId = "item.pipe." + reg.getNamespace() + "." + reg.getPath();
        return new ItemPipeHolder(definition, tagId);
    }

    public ItemPipeHolder registerWithPipeApi() {
        PipeApi.pipeRegistry.setItemForPipe(definition, this);
        return this;
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public PipeDefinition getDefinition() {
        return definition;
    }

    public static DyeColor getColour(ItemStack stack) {
        int colourId = NBTUtilBC.getItemData(stack).getIntOr(NBT_COLOUR, -1);
        return colourId >= 0 ? DyeColor.byId(colourId) : null;
    }

    public ItemStack getStack(DyeColor colour) {
        ItemStack stack = new ItemStack(this);
        if (colour != null) {
            NBTUtilBC.getItemData(stack).putInt(NBT_COLOUR, colour.getId());
        }
        return stack;
    }

    /** As {@link #getStack(DyeColor)}, but for use in recipe-ingredient matching during {@code
     * ModifyRecipeJsonsEvent} (see {@code BCTransportRecipes}), where constructing a real {@link ItemStack} via
     * {@code new ItemStack(item)} always throws "Components not bound yet" (see {@code
     * BCSiliconRecipes#gateVariantPatch}'s porting note for the full explanation - the same structural timing
     * issue applies here). {@code colour} must not be {@code null} - the colourless case needs no exact-match
     * patch at all, just a plain {@code Ingredient.of(this)}. */
    public DataComponentPatch getColourPatch(DyeColor colour) {
        CompoundTag root = new CompoundTag();
        root.putInt(NBT_COLOUR, colour.getId());
        return DataComponentPatch.builder()
            .set(DataComponents.CUSTOM_DATA, CustomData.of(root))
            .build();
    }

    /** @return an exact-component-match {@link Ingredient} for this pipe carrying the given colour - see {@link
     *         #getColourPatch}'s porting note. */
    public Ingredient getColourIngredient(DyeColor colour) {
        return DataComponentIngredient.of(true, getColourPatch(colour), this);
    }

    @Override
    public Component getName(ItemStack stack) {
        DyeColor colour = getColour(stack);
        MutableComponent name = colour == null ? Component.empty() : ColourUtil.getTextFullTooltipSpecial(colour).copy().append(" ");
        return name.append(super.getName(stack));
    }

    // Misc usefulness

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(
        ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder,
        TooltipFlag flag
    ) {
        String tipName = "tip." + id().substring("item.".length());
        String localised = I18n.get(tipName);
        if (!localised.equals(tipName)) {
            builder.accept(Component.literal(ChatFormatting.GRAY + localised));
        }
        if (definition.flowType == PipeApi.flowFluids) {
            PipeApi.FluidTransferInfo fti = PipeApi.getFluidTransferInfo(definition);
            builder.accept(Component.literal(LocaleUtil.localizeFluidFlow(fti.transferPerTick)));
        } else if (definition.flowType == PipeApi.flowPower) {
            PipeApi.PowerTransferInfo pti = PipeApi.getPowerTransferInfo(definition);
            builder.accept(Component.literal(LocaleUtil.localizeMjFlow(pti.transferPerTick)));
        } else if (definition.flowType == PipeApi.flowRf && PipeApi.flowRf != null) {
            PipeApi.RedstoneFluxTransferInfo pti = PipeApi.getRfTransferInfo(definition);
            builder.accept(Component.literal(pti.transferPerTick + " RF/t")); // TODO: Locale!
        }
    }
}
