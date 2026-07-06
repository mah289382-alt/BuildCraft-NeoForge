/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.list;

import javax.annotation.Nonnull;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;

import buildcraft.api.lists.ListMatchHandler;

/** <b>New, not a 1.12 port:</b> 1.12's "match any food item" worked by grouping every item that extended the
 * {@code ItemFood} Java class under {@link ListMatchHandlerClass} (via {@code ListRegistry.itemClassAsType.add
 * (ItemFood.class)}). That mechanism no longer applies at all - food is now plain {@link ItemStack} data (the
 * {@code DataComponents.FOOD} component), not a separate {@code Item} subclass, so every food item (apples,
 * bread, modded foods, etc.) is just an ordinary {@code Item} differentiated by component data. This is a small
 * standalone handler restoring the same player-facing "match any food" behaviour through the component check
 * instead. */
public class ListMatchHandlerFood extends ListMatchHandler {
    @Override
    public boolean matches(Type type, @Nonnull ItemStack stack, @Nonnull ItemStack target, boolean precise) {
        if (type == Type.TYPE) {
            return stack.has(DataComponents.FOOD) && target.has(DataComponents.FOOD);
        }
        return false;
    }

    @Override
    public boolean isValidSource(Type type, @Nonnull ItemStack stack) {
        return type == Type.TYPE && stack.has(DataComponents.FOOD);
    }
}
