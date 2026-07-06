/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.list;

import java.util.List;
import java.util.Set;

import javax.annotation.Nonnull;

import net.minecraft.core.Holder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;


import buildcraft.api.lists.ListMatchHandler;

/** <b>Porting note:</b> 1.12's ore dictionary ({@code OreDictionary.getOreIDs}/{@code getOreName}/{@code
 * getOres}/{@code WILDCARD_VALUE}) is gone entirely - replaced by vanilla's item tag system. Each item's set of
 * ore-dictionary entries is now its set of {@link TagKey}s, read via {@code item.builtInRegistryHolder().tags()}
 * (the reverse of the usual "which items are in this tag" lookup). The metadata/sub-item fallback path (for
 * items with no ore-dict/tag entries at all) is dropped - 1.12 metadata variants no longer exist, every variant
 * is already its own registered {@link Item} and therefore already covered by the normal tag lookup. */
public class ListMatchHandlerOreDictionary extends ListMatchHandler {
    private static List<TagKey<Item>> getTags(ItemStack stack) {
        return stack.getItem().builtInRegistryHolder().tags().toList();
    }

    @Override
    public boolean matches(Type type, @Nonnull ItemStack stack, @Nonnull ItemStack target, boolean precise) {
        List<TagKey<Item>> tags = getTags(stack);

        if (tags.isEmpty()) {
            // Unfortunately we cannot compare the items.
            return false;
        }

        List<TagKey<Item>> matchesTags = getTags(target);

        if (type == Type.CLASS) {
            for (TagKey<Item> tag : tags) {
                if (matchesTags.contains(tag)) {
                    return true;
                }
            }
        } else {
            // Always pick only the most specific tag for matching.
            // It's ugly, but should give us the most precise result for the
            // cases in which a given stone is also used for crafting equivalents.
            TagKey<Item> best = getBestOreTag(tags);
            if (best != null) {
                String key = type == Type.MATERIAL ? ListOreDictionaryCache.getMaterial(best)
                    : ListOreDictionaryCache.getType(best);
                Set<TagKey<Item>> partialMatches = ListOreDictionaryCache.INSTANCE.getListOfPartialMatches(key);
                if (partialMatches != null) {
                    for (TagKey<Item> j : partialMatches) {
                        if (matchesTags.contains(j)) {
                            return true;
                        }
                    }
                }
            }
        }

        return false;
    }

    @Override
    public boolean isValidSource(Type type, @Nonnull ItemStack stack) {
        return !getTags(stack).isEmpty();
    }

    /** @return The tag with the longest path - the modern equivalent of "most uppercase letters", since common
     *         tag paths follow a {@code category/material} convention (e.g. {@code "ingots/iron"}) rather than
     *         1.12's camelCase ore-dict names, and the more specific entries are the longer ones. */
    private static TagKey<Item> getBestOreTag(List<TagKey<Item>> tags) {
        TagKey<Item> best = null;
        int bestLength = -1;
        for (TagKey<Item> tag : tags) {
            int length = tag.location().getPath().length();
            if (best == null || length > bestLength) {
                best = tag;
                bestLength = length;
            }
        }
        return best;
    }


    @Override
    public NonNullList<ItemStack> getClientExamples(Type type, @Nonnull ItemStack stack) {
        List<TagKey<Item>> tags = getTags(stack);
        NonNullList<ItemStack> stacks = NonNullList.create();

        if (tags.isEmpty()) {
            return stacks;
        }

        if (type == Type.CLASS) {
            for (TagKey<Item> tag : tags) {
                addAllInTag(stacks, tag);
            }
        } else {
            TagKey<Item> best = getBestOreTag(tags);
            if (best != null) {
                String key = type == Type.MATERIAL ? ListOreDictionaryCache.getMaterial(best)
                    : ListOreDictionaryCache.getType(best);
                Set<TagKey<Item>> partialMatches = ListOreDictionaryCache.INSTANCE.getListOfPartialMatches(key);
                if (partialMatches != null) {
                    for (TagKey<Item> j : partialMatches) {
                        addAllInTag(stacks, j);
                    }
                }
            }
        }

        return stacks;
    }

    private static void addAllInTag(NonNullList<ItemStack> stacks, TagKey<Item> tag) {
        for (Holder<Item> holder : BuiltInRegistries.ITEM.getTagOrEmpty(tag)) {
            stacks.add(new ItemStack(holder));
        }
    }
}
