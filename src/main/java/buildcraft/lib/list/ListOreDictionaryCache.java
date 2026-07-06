/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.list;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/** <b>Porting note:</b> 1.12's ore dictionary used flat camelCase string names (e.g. {@code "ingotIron"}), so
 * {@code getType}/{@code getMaterial} split them by finding uppercase-letter boundaries. The vanilla tag system
 * that replaced it uses {@code namespace:category/material}-style identifiers instead (e.g.
 * {@code "c:ingots/iron"}) - so this now splits a tag's path on its last {@code '/'} instead of an uppercase
 * boundary. Tags themselves are already unique, comparable keys, so the synthetic integer IDs
 * ({@code OreDictionary.getOreID}) are gone entirely - {@link TagKey} is used directly as the cache value. */
public final class ListOreDictionaryCache {
    public static final ListOreDictionaryCache INSTANCE = new ListOreDictionaryCache();
    private final Map<String, Set<TagKey<Item>>> namingCache = new HashMap<>();
    private final Set<TagKey<Item>> registeredTags = new HashSet<>();

    private ListOreDictionaryCache() {

    }

    public Set<TagKey<Item>> getListOfPartialMatches(String part) {
        return namingCache.get(part);
    }

    private void addToNamingCache(String s, TagKey<Item> tag) {
        if (s == null) {
            return;
        }
        namingCache.computeIfAbsent(s, key -> new HashSet<>()).add(tag);
    }

    /** @return Everything before the last {@code '/'} in the tag's path (e.g. {@code "ingots"} for
     *         {@code "ingots/iron"}), or the whole path if there's no {@code '/'}. */
    public static String getType(TagKey<Item> tag) {
        String path = tag.location().getPath();
        int splitLocation = path.lastIndexOf('/');
        return splitLocation >= 0 ? path.substring(0, splitLocation) : path;
    }

    /** @return Everything after the last {@code '/'} in the tag's path (e.g. {@code "iron"} for
     *         {@code "ingots/iron"}), or {@code null} if there's no {@code '/'} (no material to extract). */
    public static String getMaterial(TagKey<Item> tag) {
        String path = tag.location().getPath();
        int splitLocation = path.lastIndexOf('/');
        return splitLocation >= 0 ? path.substring(splitLocation + 1) : null;
    }

    public void registerTag(TagKey<Item> tag) {
        if (registeredTags.contains(tag)) {
            return;
        }

        addToNamingCache(getType(tag), tag);
        addToNamingCache(getMaterial(tag), tag);

        registeredTags.add(tag);
    }
}
