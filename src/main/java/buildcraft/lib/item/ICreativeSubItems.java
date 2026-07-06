/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.lib.item;

import java.util.List;

import net.minecraft.world.item.ItemStack;

/** <b>Porting note:</b> modern replacement for 1.12.2's {@code Item#getSubItems}/{@code addSubItems}
 * (meta-based sub-item expansion in the creative inventory, which no longer exists as an Item hook).
 * Items with multiple NBT-variant sub-stacks (e.g. {@code ItemEngine_BC8}'s five engine types) implement
 * this; {@code CreativeTabManager#onBuildContents} calls it instead of adding the single plain item. */
public interface ICreativeSubItems {
    /** Adds one {@link ItemStack} per displayable variant of this item. Called once per matching creative
     * tab build; implementations must add at least one stack. */
    void addCreativeSubItems(List<ItemStack> items);
}
