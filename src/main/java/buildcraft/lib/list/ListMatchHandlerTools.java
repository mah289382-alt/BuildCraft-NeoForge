/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.list;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import javax.annotation.Nonnull;

import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import buildcraft.api.lists.ListMatchHandler;

/** <b>Porting note:</b> 1.12 Forge's {@code Item#getToolClasses(stack)} (a free-form {@code Set<String>} of
 * arbitrary tool-category names, e.g. "pickaxe"/"axe") is gone entirely. The closest modern equivalent is item
 * tags: vanilla's own basic tool categories ({@link ItemTags#PICKAXES}/{@code AXES}/{@code SHOVELS}/
 * {@code HOES}/{@code SWORDS}) plus NeoForge's {@code c:tools/*} convention (confirmed via the real
 * {@code net.neoforged.neoforge.common.Tags} source - e.g. {@code c:tools/shield}, {@code c:tools/wrench}) for
 * everything else. This is judgement call, not a verified 1:1 mapping (there's no registry of "all tool-class
 * tags" to enumerate), but is a closer match to the original narrow "tool class" concept than treating every tag
 * the item has as a tool class. */
public class ListMatchHandlerTools extends ListMatchHandler {
    private static final List<TagKey<Item>> VANILLA_TOOL_TAGS =
        List.of(ItemTags.PICKAXES, ItemTags.AXES, ItemTags.SHOVELS, ItemTags.HOES, ItemTags.SWORDS);

    private static Set<TagKey<Item>> getToolClasses(ItemStack stack) {
        return stack.getItem().builtInRegistryHolder().tags()
            .filter(tag -> tag.location().getPath().startsWith("tools/") || VANILLA_TOOL_TAGS.contains(tag))
            .collect(Collectors.toSet());
    }

    @Override
    public boolean matches(Type type, @Nonnull ItemStack stack, @Nonnull ItemStack target, boolean precise) {
        if (type == Type.TYPE) {
            Set<TagKey<Item>> toolClassesSource = getToolClasses(stack);
            Set<TagKey<Item>> toolClassesTarget = getToolClasses(target);
            if (!toolClassesSource.isEmpty() && !toolClassesTarget.isEmpty()) {
                if (precise) {
                    if (toolClassesSource.size() != toolClassesTarget.size()) {
                        return false;
                    }
                }
                for (TagKey<Item> s : toolClassesSource) {
                    if (!toolClassesTarget.contains(s)) {
                        return false;
                    }
                }
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean isValidSource(Type type, @Nonnull ItemStack stack) {
        return !getToolClasses(stack).isEmpty();
    }
}
