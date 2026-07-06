/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.core.list;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.ChatFormatting;

import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.bus.api.SubscribeEvent;

import buildcraft.api.items.IList;

import buildcraft.lib.misc.LocaleUtil;

/** <b>Porting note:</b> {@code ItemTooltipEvent#getEntityPlayer()} (1.12.2) -&gt; {@code #getEntity()} (renamed,
 * inherited from {@code PlayerEvent}). {@code Player#openContainer} -&gt; {@code Player#containerMenu}
 * (renamed). {@code ItemTooltipEvent#getToolTip()} returns {@code List<Component>} now, not {@code
 * List<String>} - {@code Component.literal(...)} wraps the plain string. */
public enum ListTooltipHandler {
    INSTANCE;

    @SubscribeEvent
    public void itemTooltipEvent(ItemTooltipEvent event) {
        final Player player = event.getEntity();
        final ItemStack stack = event.getItemStack();
        if (!stack.isEmpty() && player != null && player.containerMenu instanceof ContainerList) {
            ItemStack list = player.getMainHandItem();
            if (!list.isEmpty() && list.getItem() instanceof IList) {
                if (((IList) list.getItem()).matches(list, stack)) {
                    event.getToolTip().add(Component.literal(
                        ChatFormatting.GREEN + LocaleUtil.localize("tip.list.matches")));
                }
            }
        }
    }
}
