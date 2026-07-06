/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.inventory.filter;

import java.util.Arrays;
import java.util.stream.StreamSupport;

import javax.annotation.Nonnull;

import net.minecraft.core.Holder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import buildcraft.api.core.IStackFilter;
import buildcraft.api.recipes.StackDefinition;

import buildcraft.lib.misc.StackUtil;

/** Returns true if the stack matches any one of the filter stacks.
 *
 * <p><b>Porting note:</b> 1.12's ore dictionary ({@code OreDictionary.getOreIDs}/{@code getOreID}/{@code
 * getOres}) is gone entirely - it was replaced by vanilla's item tag system, so each {@code ores} entry is now
 * an item tag's {@link Identifier} (e.g. "forge:ingots/iron") rather than an ore dictionary name. */
public class OreStackFilter implements IStackFilter {

    private final TagKey<Item>[] tags;

    @SuppressWarnings("unchecked")
    public OreStackFilter(String... iOres) {
        tags = Arrays.stream(iOres)
            .map(ore -> TagKey.create(Registries.ITEM, Identifier.parse(ore)))
            .toArray(TagKey[]::new);
    }

    @Override
    public boolean matches(@Nonnull ItemStack stack) {
        Holder<Item> holder = stack.getItem().builtInRegistryHolder();
        for (TagKey<Item> tag : tags) {
            if (holder.is(tag)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public NonNullList<ItemStack> getExamples() {
        return Arrays.stream(tags)
            .flatMap(tag -> StreamSupport.stream(BuiltInRegistries.ITEM.getTagOrEmpty(tag).spliterator(), false))
            .map(holder -> new ItemStack(holder.value()))
            .distinct()
            .collect(StackUtil.nonNullListCollector());
    }

    @SuppressWarnings("deprecation") // StackDefinition is deprecated but still the live IStackFilter+count pairing
    public static StackDefinition definition(int count, String... ores) {
        return new StackDefinition(new OreStackFilter(ores), count);
    }

    @SuppressWarnings("deprecation")
    public static StackDefinition definition(String... ores) {
        return definition(1, ores);
    }
}
