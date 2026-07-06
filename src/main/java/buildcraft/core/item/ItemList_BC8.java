/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.core.item;

import java.util.function.Consumer;

import javax.annotation.Nonnull;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import buildcraft.api.items.IList;

import buildcraft.lib.item.ItemBC_Neptune;
import buildcraft.lib.list.ListHandler;
import buildcraft.lib.misc.AdvancementUtil;
import buildcraft.lib.misc.NBTUtilBC;
import buildcraft.lib.misc.StackUtil;

import buildcraft.core.BCCoreGuis;

/** <b>Porting note:</b> the "clean"/"used" metadata model-variant system ({@code setHasSubtypes},
 * {@code addModelVariants}/{@code addVariant}, {@code getMetadata}) was purely a visual icon swap based on whether
 * the list has stored items - removed entirely (model variants are now JSON-only), with no replacement needed since
 * nothing else depended on the metadata value. {@code IList}/{@code INamedItem}'s {@code getName}/{@code setName}
 * were renamed to {@code getLabel}/{@code setLabel} to avoid an unfixable clash with {@code Item.getName(ItemStack)}
 * (which now returns a {@code Component}, not a {@code String}). */
public class ItemList_BC8 extends ItemBC_Neptune implements IList {
    private static final Identifier ADVANCEMENT = Identifier.parse("buildcraftcore:list");

    public ItemList_BC8(String id) {
        super(id, new Item.Properties().stacksTo(1));
    }

    @Override
    public InteractionResult use(Level world, Player player, InteractionHand hand) {
        AdvancementUtil.unlockAdvancement(player, ADVANCEMENT);
        BCCoreGuis.LIST.openGUI(player);
        return InteractionResult.SUCCESS;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(
        ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag
    ) {
        String name = getLabel(StackUtil.asNonNull(stack));
        if (name == null || name.isEmpty()) return;
        builder.accept(Component.literal(name).withStyle(ChatFormatting.ITALIC));
    }

    // IList

    @Override
    public String getLabel(@Nonnull ItemStack stack) {
        return NBTUtilBC.getItemData(stack).getStringOr("label", "");
    }

    @Override
    public boolean setLabel(@Nonnull ItemStack stack, String name) {
        CompoundTag nbt = NBTUtilBC.getItemData(stack);
        nbt.putString("label", name);
        // NBTUtilBC.getItemData returns a copy - write the mutated compound back to the stack.
        NBTUtilBC.setItemData(stack, nbt);
        return true;
    }

    @Override
    public boolean matches(@Nonnull ItemStack stackList, @Nonnull ItemStack item) {
        return ListHandler.matches(stackList, item);
    }
}
