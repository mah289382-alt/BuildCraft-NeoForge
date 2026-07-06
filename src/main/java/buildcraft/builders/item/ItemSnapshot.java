/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.builders.item;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.Level;

import buildcraft.api.enums.EnumSnapshotType;

import buildcraft.lib.item.ItemBC_Neptune;
import buildcraft.lib.misc.HashUtil;
import buildcraft.lib.misc.LocaleUtil;
import buildcraft.lib.misc.NBTUtilBC;

import buildcraft.builders.snapshot.Snapshot;
import buildcraft.builders.snapshot.Snapshot.Header;

public class ItemSnapshot extends ItemBC_Neptune {
    private static final String TAG_SNAPSHOT_TYPE = "snapshotType";

    public ItemSnapshot(String id) {
        super(id);
    }

    public ItemStack getClean(EnumSnapshotType snapshotType) {
        ItemStack stack = new ItemStack(this, 1);
        CompoundTag nbt = NBTUtilBC.getItemData(stack);
        nbt.putString(TAG_SNAPSHOT_TYPE, EnumItemSnapshotType.get(snapshotType, false).getSerializedName());
        NBTUtilBC.setItemData(stack, nbt);
        return stack;
    }

    public ItemStack getUsed(EnumSnapshotType snapshotType, Header header) {
        ItemStack stack = new ItemStack(this, 1);
        CompoundTag nbt = NBTUtilBC.getItemData(stack);
        nbt.putString(TAG_SNAPSHOT_TYPE, EnumItemSnapshotType.get(snapshotType, true).getSerializedName());
        nbt.put("header", header.serializeNBT());
        NBTUtilBC.setItemData(stack, nbt);
        return stack;
    }

    public Header getHeader(ItemStack stack) {
        if (stack.getItem() instanceof ItemSnapshot) {
            if (EnumItemSnapshotType.getFromStack(stack).used) {
                CompoundTag nbt = NBTUtilBC.getItemData(stack);
                if (nbt.get("header") instanceof CompoundTag) {
                    return new Header(nbt.getCompoundOrEmpty("header"));
                }
            }
        }
        return null;
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        return EnumItemSnapshotType.getFromStack(stack).used ? 1 : 16;
    }

    @Override
    public Component getName(ItemStack stack) {
        EnumItemSnapshotType type = EnumItemSnapshotType.getFromStack(stack);
        if (type.snapshotType == EnumSnapshotType.BLUEPRINT) {
            return Component.translatable("item.blueprintItem");
        }
        return Component.translatable("item.templateItem");
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display,
            Consumer<Component> tooltip, TooltipFlag flag) {
        Snapshot.Header header = getHeader(stack);
        if (header == null) {
            tooltip.accept(Component.translatable("item.blueprint.blank"));
        } else {
            tooltip.accept(Component.literal(header.name));
            Level world = context.level();
            if (world != null) {
                Player owner = header.getOwnerPlayer(world);
                if (owner != null) {
                    tooltip.accept(Component.translatable("item.blueprint.author")
                        .append(Component.literal(" " + owner.getName().getString())));
                }
            }
            if (flag.isAdvanced()) {
                tooltip.accept(Component.literal("Hash: " + HashUtil.convertHashToString(header.key.hash)));
                tooltip.accept(Component.literal("Date: " + header.created));
                tooltip.accept(Component.literal("Owner UUID: " + header.owner));
            }
        }
    }

    public enum EnumItemSnapshotType implements StringRepresentable {
        TEMPLATE_CLEAN(EnumSnapshotType.TEMPLATE, false),
        TEMPLATE_USED(EnumSnapshotType.TEMPLATE, true),
        BLUEPRINT_CLEAN(EnumSnapshotType.BLUEPRINT, false),
        BLUEPRINT_USED(EnumSnapshotType.BLUEPRINT, true);

        public final EnumSnapshotType snapshotType;
        public final boolean used;

        EnumItemSnapshotType(EnumSnapshotType snapshotType, boolean used) {
            this.snapshotType = snapshotType;
            this.used = used;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static EnumItemSnapshotType get(EnumSnapshotType snapshotType, boolean used) {
            if (snapshotType == EnumSnapshotType.TEMPLATE) {
                return !used ? TEMPLATE_CLEAN : TEMPLATE_USED;
            } else if (snapshotType == EnumSnapshotType.BLUEPRINT) {
                return !used ? BLUEPRINT_CLEAN : BLUEPRINT_USED;
            } else {
                throw new IllegalArgumentException();
            }
        }

        public static EnumItemSnapshotType getFromStack(ItemStack stack) {
            CompoundTag nbt = NBTUtilBC.getItemData(stack);
            String typeName = nbt.getString(ItemSnapshot.TAG_SNAPSHOT_TYPE).orElse("");
            for (EnumItemSnapshotType type : values()) {
                if (type.getSerializedName().equals(typeName)) {
                    return type;
                }
            }
            return BLUEPRINT_CLEAN;
        }
    }
}
