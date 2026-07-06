/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.core.list;


import javax.annotation.Nonnull;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

import net.minecraft.server.level.ServerPlayer;

import buildcraft.api.lists.ListMatchHandler;
import buildcraft.api.lists.ListMatchHandler.Type;

import buildcraft.lib.gui.ContainerBC_Neptune;
import buildcraft.lib.gui.widget.WidgetPhantomSlot;
import buildcraft.lib.list.ListHandler;
import buildcraft.lib.misc.StackUtil;
import buildcraft.lib.misc.data.IdAllocator;
import buildcraft.lib.net.PacketBufferBC;

import buildcraft.core.BCCoreItems;
import buildcraft.core.item.ItemList_BC8;

/** <b>Porting note:</b> {@code net.minecraft.world.inventory} is {@code @NullMarked} (JSpecify) upstream, but
 * this codebase doesn't use JSpecify annotations elsewhere - adopting it project-wide is out of scope for this
 * port, so the resulting "override doesn't repeat the @NullMarked contract" nag on {@link #stillValid} is
 * suppressed here rather than mixing annotation systems for just this one class (same choice already made for
 * {@code ContainerBC_Neptune} itself, and again here since a subclass's own override needs its own
 * suppression). {@code Level} implements {@code AutoCloseable} now (closed by the server on unload), but that's
 * purely an internal lifecycle detail - calling code reading {@code player.level()} should never try to close
 * it itself, so the "resource not used in try-with-resources" inspection is a false positive too (same as
 * elsewhere in this port, e.g. {@code Tank#transferStackToTank}). */
@SuppressWarnings({"NullableProblems", "resource"})
public class ContainerList extends ContainerBC_Neptune {
    // Network ID's

    protected static final IdAllocator IDS = ContainerBC_Neptune.IDS.makeChild("list");
    private static final int ID_LABEL = IDS.allocId("LABEL");
    private static final int ID_BUTTON = IDS.allocId("BUTTON");

    @Override
    public IdAllocator getIdAllocator() {
        return IDS;
    }

    // Main container list

    public ListHandler.Line[] lines;

    final WidgetListSlot[][] slots;

    class WidgetListSlot extends WidgetPhantomSlot {
        final int lineIndex, slotIndex;

        public WidgetListSlot(int lineIndex, int slotIndex) {
            super(ContainerList.this);
            this.lineIndex = lineIndex;
            this.slotIndex = slotIndex;
        }

        @Override
        protected void onSetStack() {
            ContainerList.this.setStack(lineIndex, slotIndex, getStack());
        }
    }

    public ContainerList(int windowId, Player iPlayer) {
        super(windowId, iPlayer);

        lines = ListHandler.getLines(getListItemStack());

        slots = new WidgetListSlot[lines.length][ListHandler.WIDTH];
        for (int line = 0; line < lines.length; line++) {
            for (int slot = 0; slot < ListHandler.WIDTH; slot++) {
                WidgetListSlot widget = new WidgetListSlot(line, slot);
                slots[line][slot] = addWidget(widget);
                widget.setStack(lines[line].getStack(slot), false);
            }
        }

        addFullPlayerInventory(103);
    }

    @Override
    public boolean stillValid(Player player) {
        return !getListItemStack().isEmpty();
    }

    @Nonnull
    public ItemStack getListItemStack() {
        ItemStack toTry = player.getMainHandItem();
        if (!toTry.isEmpty() && toTry.getItem() instanceof ItemList_BC8) {
            return toTry;
        }

        toTry = player.getOffhandItem();
        if (!toTry.isEmpty() && toTry.getItem() instanceof ItemList_BC8) {
            return toTry;
        }
        return StackUtil.EMPTY;
    }

    void setStack(final int lineIndex, final int slotIndex, @Nonnull final ItemStack stack) {
        lines[lineIndex].setStack(slotIndex, stack);
        ListHandler.saveLines(getListItemStack(), lines);
    }

    public void switchButton(final int lineIndex, final int button) {
        lines[lineIndex].toggleOption(button);

        if (player.level().isClientSide()) {
            sendMessage(ID_BUTTON, (buffer) -> {
                buffer.writeByte(lineIndex);
                buffer.writeByte(button);
            });
        } else if (button == 1 || button == 2) {
            ListMatchHandler.Type type = lines[lineIndex].getSortingType();
            if (type == Type.MATERIAL || type == Type.TYPE) {
                WidgetListSlot[] widgetSlots = slots[lineIndex];
                for (int i = 1; i < widgetSlots.length; i++) {
                    widgetSlots[i].setStack(StackUtil.EMPTY, true);
                }
            }
        }

        ListHandler.saveLines(getListItemStack(), lines);
    }

    public void setLabel(final String text) {
        BCCoreItems.list.get().setLabel(getListItemStack(), text);

        if (player.level().isClientSide()) {
            sendMessage(ID_LABEL, (buffer) -> buffer.writeString(text));
        }
    }

    @Override
    public void readMessage(int id, PacketBufferBC buffer, boolean isClientSide, @Nullable ServerPlayer sender) {
        super.readMessage(id, buffer, isClientSide, sender);
        if (!isClientSide) {
            if (id == ID_BUTTON) {
                int lineIndex = buffer.readUnsignedByte();
                int button = buffer.readUnsignedByte();
                switchButton(lineIndex, button);
            } else if (id == ID_LABEL) {
                setLabel(buffer.readString());
            }
        }
    }
}
