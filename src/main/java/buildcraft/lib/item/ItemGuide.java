/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */
package buildcraft.lib.item;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;


import buildcraft.lib.guide.GuideBook;
import buildcraft.lib.guide.GuideBookRegistry;
import buildcraft.lib.misc.AdvancementUtil;

public class ItemGuide extends ItemBC_Neptune {
    private static final String DEFAULT_BOOK = "buildcraftcore:main";
    private static final Identifier ADVANCEMENT = Identifier.fromNamespaceAndPath("buildcraftcore", "guide");
    private static final String TAG_BOOK_NAME = "BookName";

    public ItemGuide(String id) {
        super(id);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        AdvancementUtil.unlockAdvancement(player, ADVANCEMENT);
        if (level.isClientSide()) {
            openGuideScreen(player.getItemInHand(hand));
        }
        return InteractionResult.SUCCESS;
    }


    private static void openGuideScreen(ItemStack stack) {
        String bookName = getBookName(stack);
        net.minecraft.client.Minecraft.getInstance().setScreen(
            new buildcraft.lib.client.guide.GuiGuide(bookName)
        );
    }

    @Override
    public Component getName(ItemStack itemStack) {
        String bookName = getBookName(itemStack);
        GuideBook book = GuideBookRegistry.INSTANCE.getBook(bookName);
        if (book != null) {
            return book.title;
        }
        return super.getName(itemStack);
    }

    public static String getBookName(ItemStack stack) {
        CustomData data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTagReader reader = new CompoundTagReader(data);
        if (!reader.contains(TAG_BOOK_NAME)) {
            return ItemGuide.DEFAULT_BOOK;
        }
        return reader.getString(TAG_BOOK_NAME);
    }

    public static void setBookName(ItemStack stack, String book) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString(TAG_BOOK_NAME, book));
    }

    // ---- inner helper to avoid pulling NBTUtilBC in before it's ported ----

    private static final class CompoundTagReader {
        private final net.minecraft.nbt.CompoundTag tag;

        CompoundTagReader(CustomData data) {
            this.tag = data.copyTag();
        }

        boolean contains(String key) {
            return tag.contains(key);
        }

        String getString(String key) {
            return tag.getString(key).orElse("");
        }
    }
}
