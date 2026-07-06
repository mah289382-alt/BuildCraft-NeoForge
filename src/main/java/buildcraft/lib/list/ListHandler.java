/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.list;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.annotation.Nonnull;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.core.NonNullList;

import net.minecraft.core.registries.BuiltInRegistries;


import buildcraft.api.lists.ListMatchHandler;
import buildcraft.api.lists.ListMatchHandler.Type;
import buildcraft.api.lists.ListRegistry;

import buildcraft.lib.misc.NBTUtilBC;
import buildcraft.lib.misc.StackUtil;

public final class ListHandler {
    public static final int WIDTH = 9;
    public static final int HEIGHT = 2;

    public static class Line {
        public final NonNullList<ItemStack> stacks;
        public boolean precise, byType, byMaterial;

        public Line() {
            stacks = NonNullList.withSize(WIDTH, StackUtil.EMPTY);
        }

        /** Checks to see if this line is completely blank, and no data would be lost if this line was not saved. */
        public boolean isDefault() {
            if (precise || byType || byMaterial) return false;
            return !hasItems();
        }

        /** Checks to see if this line has any items */
        public boolean hasItems() {
            for (ItemStack stack : stacks) {
                if (!stack.isEmpty()) return true;
            }
            return false;
        }

        public boolean isOneStackMode() {
            return byType || byMaterial;
        }

        public boolean getOption(int id) {
            return id == 0 ? precise : (id == 1 ? byType : byMaterial);
        }

        public void toggleOption(int id) {
            if (!byType && !byMaterial && (id == 1 || id == 2)) {
                for (int i = 1; i < stacks.size(); i++) {
                    stacks.set(i, StackUtil.EMPTY);
                }
            }
            switch (id) {
                case 0:
                    precise = !precise;
                    break;
                case 1:
                    byType = !byType;
                    break;
                case 2:
                    byMaterial = !byMaterial;
                    break;
            }
        }

        /** <b>Porting note:</b> {@code ItemStack#getHasSubtypes()} (1.12.2, whether an item had multiple
         * metadata-distinguished variants) is gone - metadata-based item sub-types don't exist any more (every
         * variant is its own distinct {@code Item} now), so the old {@code && target.getHasSubtypes()} guard is
         * always true in spirit; dropped instead of porting it 1:1 to a tautology. */
        public boolean matches(@Nonnull ItemStack target) {
            if (byType || byMaterial) {
                ItemStack compare = stacks.getFirst();
                if (compare.isEmpty()) {
                    return false;
                }

                List<ListMatchHandler> handlers = ListRegistry.getHandlers();
                ListMatchHandler.Type type = getSortingType();
                boolean anyHandled = false;
                for (ListMatchHandler h : handlers) {
                    if (h.matches(type, compare, target, precise)) {
                        return true;
                    } else if (h.isValidSource(type, target)) {
                        anyHandled = true;
                    }
                }
                if (!anyHandled && type == Type.TYPE) {
                    return StackUtil.isMatchingItem(compare, target, false, false);
                }
            } else {
                for (ItemStack s : stacks) {
                    if (s != null && StackUtil.isMatchingItem(s, target, true, precise)) {
                        // If precise, re-check damage
                        if (!precise || s.getDamageValue() == target.getDamageValue()) {
                            return true;
                        }
                    }
                }
            }
            return false;
        }

        public ListMatchHandler.Type getSortingType() {
            return byType ? (byMaterial ? ListMatchHandler.Type.CLASS : ListMatchHandler.Type.TYPE)
                : ListMatchHandler.Type.MATERIAL;
        }

        public static Line fromNBT(CompoundTag data) {
            Line line = new Line();

            if (data != null && data.contains("st")) {
                ListTag l = data.getListOrEmpty("st");
                for (int i = 0; i < l.size(); i++) {
                    ItemStack stack = ItemStack.OPTIONAL_CODEC.parse(NbtOps.INSTANCE, l.getCompoundOrEmpty(i))
                        .result().orElse(StackUtil.EMPTY);
                    line.stacks.set(i, stack);
                }

                line.precise = data.getBooleanOr("Fp", false);
                line.byType = data.getBooleanOr("Ft", false);
                line.byMaterial = data.getBooleanOr("Fm", false);
            }

            return line;
        }

        public CompoundTag toNBT() {
            CompoundTag data = new CompoundTag();
            ListTag stackList = new ListTag();
            for (ItemStack stack1 : stacks) {
                Tag tag = stack1 != null
                    ? ItemStack.OPTIONAL_CODEC.encodeStart(NbtOps.INSTANCE, stack1).getOrThrow()
                    : new CompoundTag();
                stackList.add(tag);
            }
            data.put("st", stackList);
            data.putBoolean("Fp", precise);
            data.putBoolean("Ft", byType);
            data.putBoolean("Fm", byMaterial);
            return data;
        }

        public void setStack(int slotIndex, @Nonnull ItemStack stack) {
            if (slotIndex == 0 || (!byType && !byMaterial)) {
                if (stack.isEmpty()) {
                    stacks.set(slotIndex, StackUtil.EMPTY);
                } else {
                    stack = stack.copy();
                    stack.setCount(1);
                    stacks.set(slotIndex, stack);
                }
            }
        }

        @Nonnull
        public ItemStack getStack(int i) {
            if (i < 0 || i >= stacks.size()) {
                return StackUtil.EMPTY;
            } else {
                return stacks.get(i);
            }
        }

        /** <b>Porting note:</b> {@code Item#getSubItems(CreativeModeTab, NonNullList)} (1.12.2, enumerating an
         * item's metadata-distinguished variants) is gone - metadata-based item sub-types don't exist any more,
         * so each {@code Item} only has a single canonical stack now ({@code new ItemStack(i)}) rather than a
         * list of sub-variants to gather. */

        public NonNullList<ItemStack> getExamples() {
            ItemStack firstStack = stacks.getFirst();
            if (firstStack.isEmpty()) {
                return NonNullList.withSize(0, StackUtil.EMPTY);
            }
            NonNullList<ItemStack> stackList = NonNullList.create();
            List<ListMatchHandler> handlers = ListRegistry.getHandlers();
            List<ListMatchHandler> handlersCustom = new ArrayList<>();
            ListMatchHandler.Type type = getSortingType();
            for (ListMatchHandler h : handlers) {
                if (h.isValidSource(type, firstStack)) {
                    NonNullList<ItemStack> examples = h.getClientExamples(type, firstStack);
                    if (examples != null) {
                        stackList.addAll(examples);
                    } else {
                        handlersCustom.add(h);
                    }
                }
            }
            if (!handlersCustom.isEmpty()) {
                for (Item i : BuiltInRegistries.ITEM) {
                    ItemStack s = new ItemStack(i);
                    for (ListMatchHandler mh : handlersCustom) {
                        if (mh.matches(type, firstStack, s, false)) {
                            stackList.add(s);
                            break;
                        }
                    }
                }
            }
            Collections.shuffle(stackList);
            return stackList;
        }
    }

    private ListHandler() {

    }

    public static boolean hasItems(@Nonnull ItemStack stack) {
        if (!NBTUtilBC.hasItemData(stack)) return false;
        for (Line l : getLines(stack)) {
            if (l.hasItems()) return true;
        }
        return false;
    }

    public static boolean isDefault(@Nonnull ItemStack stack) {
        if (!NBTUtilBC.hasItemData(stack)) return true;
        for (Line l : getLines(stack)) {
            if (!l.isDefault()) return false;
        }
        return true;
    }

    public static Line[] getLines(@Nonnull ItemStack item) {
        CompoundTag data = NBTUtilBC.getItemData(item);
        if (data.contains("written") && data.contains("lines")) {
            ListTag list = data.getListOrEmpty("lines");
            Line[] lines = new Line[list.size()];
            for (int i = 0; i < lines.length; i++) {
                lines[i] = Line.fromNBT(list.getCompoundOrEmpty(i));
            }
            return lines;
        } else {
            Line[] lines = new Line[HEIGHT];
            for (int i = 0; i < lines.length; i++) {
                lines[i] = new Line();
            }
            return lines;
        }
    }

    public static void saveLines(@Nonnull ItemStack stackList, Line[] lines) {
        boolean hasLine = false;

        for (Line l : lines) {
            if (!l.isDefault()) {
                hasLine = true;
                break;
            }
        }

        if (hasLine) {
            CompoundTag data = NBTUtilBC.getItemData(stackList);
            data.putBoolean("written", true);
            ListTag lineList = new ListTag();
            for (Line saving : lines) {
                lineList.add(saving.toNBT());
            }
            data.put("lines", lineList);
            NBTUtilBC.setItemData(stackList, data);
        } else if (NBTUtilBC.hasItemData(stackList)) {
            CompoundTag data = NBTUtilBC.getItemData(stackList);
            // No non-default lines, we can remove the old NBT data
            data.remove("written");
            data.remove("lines");
            if (data.isEmpty()) {
                // We can safely remove the
                NBTUtilBC.removeItemData(stackList);
            } else {
                NBTUtilBC.setItemData(stackList, data);
            }
        }
    }

    public static boolean matches(@Nonnull ItemStack stackList, @Nonnull ItemStack item) {
        CompoundTag data = NBTUtilBC.getItemData(stackList);
        if (data.contains("written") && data.contains("lines")) {
            ListTag list = data.getListOrEmpty("lines");
            for (int i = 0; i < list.size(); i++) {
                Line line = Line.fromNBT(list.getCompoundOrEmpty(i));
                if (line.matches(item)) {
                    return true;
                }
            }
        }

        return false;
    }
}
