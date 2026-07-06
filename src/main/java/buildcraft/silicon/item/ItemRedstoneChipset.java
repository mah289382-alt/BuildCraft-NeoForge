/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.silicon.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import buildcraft.api.enums.EnumRedstoneChipset;

import buildcraft.lib.item.ItemBC_Neptune;
import buildcraft.lib.misc.NBTUtilBC;

/** <b>Porting note:</b> 1.12 metadata variants ({@code setHasSubtypes}/{@code addModelVariants}/per-stack
 * {@code getMetadata()}) are gone entirely. Rather than splitting into 5 separate registered items, this keeps
 * one item and encodes the chipset colour as plain stack NBT (the same {@code NBTUtilBC#getItemData} pattern
 * already used by {@code GateVariant}), which {@link EnumRedstoneChipset}'s own porting note anticipates
 * ("replaced with a data component once the silicon module's redstone chipset item is ported" - NBT-backed
 * {@code CustomData} achieves the same round-trip without needing a brand new {@code DataComponentType}
 * registration). {@code addModelVariants} (per-metadata baked-model selection) has no replacement here - giving
 * each chipset colour a distinct appearance now needs a custom {@code ItemModel}/tint mechanism keyed off this
 * NBT value, which is asset/rendering work outside this fix's scope. {@code addSubItems} (creative-tab metadata
 * enumeration) is dropped for the same reason {@code setHasSubtypes} is - there's no per-Item override hook for
 * "show several stacks of myself in the creative menu" any more; creative tab contents are now built once via
 * {@code CreativeModeTab.Builder#displayItems(...)} at tab-definition time, not per-Item. {@code
 * getUnlocalizedName(ItemStack)} (per-stack translation key) has no modern equivalent - per {@code
 * ItemBC_Neptune}'s own porting note, {@code Item#getDescriptionId()} is {@code final} now - so per-variant
 * naming moved to the real modern per-stack display-name hook instead, {@code Item#getName(ItemStack)}. */
public class ItemRedstoneChipset extends ItemBC_Neptune {
    private static final String NBT_CHIPSET = "chipset";

    public ItemRedstoneChipset(String id) {
        super(id);
    }

    public static EnumRedstoneChipset getChipset(ItemStack stack) {
        return EnumRedstoneChipset.fromOrdinal(NBTUtilBC.getItemData(stack).getIntOr(NBT_CHIPSET, 0));
    }

    public ItemStack getStack(EnumRedstoneChipset chipset, int count) {
        ItemStack stack = new ItemStack(this, count);
        NBTUtilBC.getItemData(stack).putInt(NBT_CHIPSET, chipset.ordinal());
        return stack;
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable("item.redstone_" + getChipset(stack).getSerializedName() + "_chipset");
    }
}
