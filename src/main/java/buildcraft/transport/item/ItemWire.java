/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.transport.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;

import buildcraft.lib.item.ItemBC_Neptune;
import buildcraft.lib.misc.ColourUtil;
import buildcraft.lib.misc.NBTUtilBC;

/** <b>Porting note:</b> same shape as the already-ported {@code ItemRedstoneChipset}/{@code ItemPluggableLens}
 * - 1.12 metadata variants ({@code setHasSubtypes}/{@code addModelVariants}/{@code addSubItems}/per-stack
 * {@code getMetadata()}) are gone entirely. Kept one registered item with the colour stored as plain stack NBT
 * (the {@code NBTUtilBC#getItemData} pattern) instead of either damage-value abuse or a brand-new
 * {@code DataComponentType}. {@code addModelVariants}/{@code addSubItems} dropped - neither has a per-Item
 * override hook any more (per-colour models/creative-tab population both need to happen elsewhere now).
 * {@code getItemStackDisplayName} -&gt; {@code Item#getName(ItemStack)}. {@code getFontRenderer} (a 1.12 hook
 * letting an item supply a custom inventory tooltip font) has no modern equivalent - dropped, same conclusion
 * already reached for {@code ItemPluggableLens}. {@code SpecialColourFontRenderer} has since been deleted
 * entirely and replaced by real {@code Component}/{@code Style} RGB colouring. {@code DyeColor#getMetadata()}/{@code
 * byMetadata(int)} -&gt; {@code getId()}/{@code byId(int)} (the modern names for the same ordinal-like id, kept
 * for other purposes like map colours even though it's no longer an item-damage value). */
public class ItemWire extends ItemBC_Neptune {
    private static final String NBT_COLOUR = "colour";

    public ItemWire(String id) {
        super(id);
    }

    public static DyeColor getColour(ItemStack stack) {
        return DyeColor.byId(NBTUtilBC.getItemData(stack).getIntOr(NBT_COLOUR, 0));
    }

    public ItemStack getStack(DyeColor colour, int count) {
        ItemStack stack = new ItemStack(this, count);
        NBTUtilBC.getItemData(stack).putInt(NBT_COLOUR, colour.getId());
        return stack;
    }

    @Override
    public Component getName(ItemStack stack) {
        return ColourUtil.getTextFullTooltipSpecial(getColour(stack)).copy().append(" ").append(super.getName(stack));
    }
}
