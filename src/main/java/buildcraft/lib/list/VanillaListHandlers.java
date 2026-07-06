/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.list;

import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

import buildcraft.api.lists.ListRegistry;

/**
 * Registers BuildCraft's vanilla item-list handlers.
 *
 * <p><b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b> all handlers below have now been individually
 * ported (see each class's own porting-note javadoc) and are registered here.
 * <ul>
 *   <li>{@code OreDictionary} is gone — replaced by the vanilla/common tag system. {@link
 *       ListMatchHandlerOreDictionary} and {@link ListOreDictionaryCache} were rewritten to use {@code
 *       net.minecraft.tags.TagKey<Item>} directly. The pre-population loop below now enumerates every tag
 *       currently known to the item registry ({@code BuiltInRegistries.ITEM.getTags()}) instead of
 *       {@code OreDictionary.getOreNames()}.</li>
 *   <li>{@code net.minecraft.item.ItemFood} → food is now detected via the {@code DataComponents.FOOD} data
 *       component, not a class hierarchy - the old {@code ListRegistry.itemClassAsType.add(ItemFood.class)}
 *       approach (group all food together by Java class) has no direct equivalent any more, so "match any food"
 *       is now its own small standalone handler, {@link ListMatchHandlerFood}, rather than a fix to the
 *       class-based mechanism.</li>
 * </ul>
 */
public class VanillaListHandlers {

    public static void fmlInit() {
        ListRegistry.registerHandler(new ListMatchHandlerClass());
        ListRegistry.registerHandler(new ListMatchHandlerFluid());
        ListRegistry.registerHandler(new ListMatchHandlerTools());
        ListRegistry.registerHandler(new ListMatchHandlerArmor());
        ListRegistry.registerHandler(new ListMatchHandlerFood());
    }

    public static void fmlPostInit() {
        for (HolderSet.Named<Item> namedTag : BuiltInRegistries.ITEM.getTags().toList()) {
            TagKey<Item> tag = namedTag.key();
            ListOreDictionaryCache.INSTANCE.registerTag(tag);
        }
        ListRegistry.registerHandler(new ListMatchHandlerOreDictionary());
    }
}
