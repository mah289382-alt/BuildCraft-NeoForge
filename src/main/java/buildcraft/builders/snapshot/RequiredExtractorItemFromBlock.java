/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.builders.snapshot;

import java.util.Collections;
import java.util.List;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;

public class RequiredExtractorItemFromBlock extends RequiredExtractor {
    /** <b>Porting note:</b> {@code Item.getItemFromBlock(Block)} (1.12.2) -&gt; {@code Block} implements {@code
     * ItemLike} directly now, via {@code Block#asItem()}. {@code Block#damageDropped(BlockState)} (resolving
     * the metadata/damage sub-type value to drop) has nothing to port to - metadata-based item sub-types don't
     * exist anymore (see {@code ItemStackRef}'s porting note for the fuller story), and {@code ItemStack} no
     * longer has a 3-arg {@code (Item, count, meta)} constructor to pass it into anyway. */
    @Nonnull
    @Override
    public List<ItemStack> extractItemsFromBlock(@Nonnull BlockState blockState, @Nullable CompoundTag tileNbt) {
        return Collections.singletonList(new ItemStack(blockState.getBlock().asItem(), 1));
    }
}
