/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.tile.item;

import javax.annotation.Nonnull;

import net.minecraft.world.item.ItemStack;

/** <b>Porting note:</b> the {@code itemHandler} parameter used to be typed as the now-deprecated-for-removal
 * {@code IItemHandlerModifiable}. The only real implementor/caller is {@link ItemHandlerSimple} itself (which
 * no longer implements that NeoForge interface at all after migrating to the new transfer API), so this is
 * typed directly as {@link ItemHandlerSimple} now rather than to some shared NeoForge interface. */
@FunctionalInterface
public interface StackChangeCallback {
    void onStackChange(ItemHandlerSimple itemHandler, int slot, @Nonnull ItemStack before, @Nonnull ItemStack after);
}
