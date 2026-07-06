/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 * 
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.lib.item;

import java.util.function.Consumer;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.ChatFormatting;

import buildcraft.lib.block.BlockBCBase_Neptune;
import buildcraft.lib.misc.LocaleUtil;

public class ItemBlockBC_Neptune extends BlockItem implements IItemBuildCraft {
    public final String id;

    public ItemBlockBC_Neptune(BlockBCBase_Neptune block) {
        super(block, ItemBC_Neptune.applyRegistryId(new Item.Properties(), "item." + block.id));
        this.id = "item." + block.id;
        init();
    }

    @Override
    public String id() {
        return id;
    }

    /** <b>Porting note:</b> see {@code ItemBC_Neptune#getUnlocalizedName} - kept as a plain virtual method since
     * vanilla's modern {@code getDescriptionId()} is {@code final} and has no per-stack overload any more. */
    public String getUnlocalizedName(ItemStack stack) {
        return getDescriptionId();
    }

    /** <b>Porting note:</b> {@code Item#addInformation(ItemStack, World, List<String>, ITooltipFlag)} (1.12.2)
     * doesn't exist anymore - the real modern hook is {@code Item#appendHoverText(ItemStack, TooltipContext,
     * TooltipDisplay, Consumer<Component>, TooltipFlag)} (itself {@code @Deprecated} upstream - same situation
     * already handled the same way for {@code ItemFragileFluidContainer}). */
    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(
        ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag
    ) {
        super.appendHoverText(stack, context, display, builder, flag);
        String tipId = getUnlocalizedName(stack) + ".tip";
        if (LocaleUtil.canLocalize(tipId)) {
            builder.accept(Component.literal(ChatFormatting.GRAY + LocaleUtil.localize(tipId)));
        } else if (flag.isAdvanced()) {
            builder.accept(Component.literal(ChatFormatting.GRAY + tipId));
        }
    }
}
