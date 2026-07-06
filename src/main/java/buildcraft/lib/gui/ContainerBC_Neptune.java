/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.gui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.annotation.Nullable;

import com.google.common.collect.ImmutableList;

import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import buildcraft.api.core.BCDebugging;
import buildcraft.api.core.BCLog;

import buildcraft.lib.gui.slot.IPhantomSlot;
import buildcraft.lib.gui.slot.SlotPhantom;
import buildcraft.lib.misc.StackUtil;
import buildcraft.lib.misc.data.IdAllocator;
import buildcraft.lib.net.IPayloadWriter;
import buildcraft.lib.net.MessageContainer;
import buildcraft.lib.net.MessageManager;
import buildcraft.lib.net.PacketBufferBC;
import buildcraft.lib.tile.item.ItemHandlerSimple;

/** <b>Porting note:</b> {@code net.minecraft.world.inventory} is {@code @NullMarked} (JSpecify) upstream, but
 * this codebase doesn't use JSpecify annotations elsewhere - adopting it package-wide is out of scope for this
 * port, so the resulting "override doesn't repeat the @NullMarked contract" nags are suppressed here rather
 * than mixing annotation systems for just this one class. */
@SuppressWarnings("NullableProblems")
public abstract class ContainerBC_Neptune extends AbstractContainerMenu {
    public static final boolean DEBUG = BCDebugging.shouldDebugLog("lib.container");

    protected static final IdAllocator IDS = new IdAllocator("container");
    /** Generic "data" id. Used by all containers which only have 1 id to write out. */
    public static final int NET_DATA = IDS.allocId("DATA");
    public static final int NET_WIDGET = IDS.allocId("WIDGET");
    public static final int NET_SET_PHANTOM = IDS.allocId("SET_PHANTOM");
    public static final int NET_SET_PHANTOM_MULTI = IDS.allocId("NET_SET_PHANTOM_MULTI");

    public final Player player;
    private final List<Widget_Neptune<?>> widgets = new ArrayList<>();

    /** <b>Porting note (Forge 1.12.2 -&gt; NeoForge 1.21+):</b> {@code AbstractContainerMenu#containerId} is
     * {@code final} and is the real, server-allocated window ID handed out by {@code ServerPlayer#openMenu}
     * (see {@code BCEnergyGuis}/etc for the call site) - it can no longer be hardcoded to {@code 0} here and
     * patched later. Every subclass constructor (all the way down through {@code ContainerBCTile}/{@code
     * ContainerPipe} to each concrete container) now takes {@code windowId} as its first parameter and
     * forwards it up to this constructor. */
    private MenuType<?> bcMenuType;

    /** Class -&gt; registered {@link MenuType} lookup, populated by each {@code *Menus.register} call. Needed
     * because the server-side containers are constructed directly by the {@code *Guis.simpleProvider} lambdas
     * (not by the client {@code MenuType} factory), so they never pass through {@code setMenuType} - yet
     * {@code ServerPlayer#openMenu} calls {@link #getType()} on them to tell the client which menu to open. */
    private static final java.util.Map<Class<?>, java.util.function.Supplier<MenuType<?>>> TYPE_BY_CLASS =
        new java.util.concurrent.ConcurrentHashMap<>();

    public static void registerType(Class<? extends ContainerBC_Neptune> clazz,
        java.util.function.Supplier<? extends MenuType<?>> type) {
        TYPE_BY_CLASS.put(clazz, type::get);
    }

    public ContainerBC_Neptune(int windowId, Player player) {
        super(null, windowId);
        this.player = player;
    }

    /** Called by each {@code *Menus.createXxx} factory so that {@link #getType()} returns the registered type
     * instead of throwing — {@code AbstractContainerMenu} stores {@code menuType} as a private field set only
     * in the constructor, and every BC container passes {@code null} there (old Forge pattern). */
    public void setMenuType(MenuType<?> type) {
        this.bcMenuType = type;
    }

    @Override
    public MenuType<?> getType() {
        if (bcMenuType == null) {
            java.util.function.Supplier<MenuType<?>> lookup = TYPE_BY_CLASS.get(getClass());
            if (lookup != null) {
                bcMenuType = lookup.get();
            }
        }
        if (bcMenuType != null) return bcMenuType;
        return super.getType();
    }

    /** @return The {@link IdAllocator} that allocates all IDs for this class and its parents. */
    public IdAllocator getIdAllocator() {
        return IDS;
    }

    protected void addFullPlayerInventory(int startX, int startY) {
        for (int sy = 0; sy < 3; sy++) {
            for (int sx = 0; sx < 9; sx++) {
                addSlot(new Slot(player.getInventory(), sx + sy * 9 + 9, startX + sx * 18, startY + sy * 18));
            }
        }
        for (int sx = 0; sx < 9; sx++) {
            addSlot(new Slot(player.getInventory(), sx, startX + sx * 18, startY + 58));
        }
    }

    protected void addFullPlayerInventory(int startY) {
        addFullPlayerInventory(8, startY);
    }

    protected <W extends Widget_Neptune<?>> W addWidget(W widget) {
        if (widget == null) throw new NullPointerException("widget");
        widgets.add(widget);
        return widget;
    }

    public ImmutableList<Widget_Neptune<?>> getWidgets() {
        return ImmutableList.copyOf(widgets);
    }

    @Override
    public void clicked(int slotId, int buttonNum, ContainerInput containerInput, Player player) {
        Slot slot = slotId < 0 ? null : this.slots.get(slotId);
        if (slot instanceof IPhantomSlot phantom) {
            ItemStack playerStack = player.containerMenu.getCarried();
            if (playerStack.isEmpty()) {
                slot.set(ItemStack.EMPTY);
            } else if (!StackUtil.canMerge(playerStack, StackUtil.asNonNull(slot.getItem()))) {
                ItemStack copy = playerStack.copy();
                copy.setCount(1);
                slot.set(copy);
            } else if (phantom.canAdjustCount()) {
                ItemStack stack = slot.getItem();
                if (stack.getCount() < stack.getMaxStackSize()) {
                    stack.grow(1);
                    slot.set(stack);
                }
            }
            return;
        }
        super.clicked(slotId, buttonNum, containerInput, player);
    }

    @Override
    public ItemStack quickMoveStack(Player playerIn, int index) {
        ItemStack itemStack = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        Slot firstSlot = this.slots.getFirst();
        int playerInventorySize = 36;
        boolean playerInventoryFirst = firstSlot.container instanceof Inventory;

        if (slot.hasItem()) {
            ItemStack itemStack1 = slot.getItem();
            itemStack = itemStack1.copy();

            if (slots.size() == playerInventorySize) return ItemStack.EMPTY;
            if (playerInventoryFirst) {
                if (index < playerInventorySize) {
                    if (!this.moveItemStackTo(itemStack1, playerInventorySize, this.slots.size(), false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (!this.moveItemStackTo(itemStack1, 0, playerInventorySize, true)) {
                    return ItemStack.EMPTY;
                }
            } else {
                if (index < this.slots.size() - playerInventorySize) {
                    if (!this.moveItemStackTo(itemStack1, this.slots.size() - playerInventorySize,
                        this.slots.size(), false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (!this.moveItemStackTo(itemStack1, 0, this.slots.size() - playerInventorySize, true)) {
                    return ItemStack.EMPTY;
                }
            }

            if (itemStack1.isEmpty()) {
                slot.set(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
        }

        return itemStack;
    }

    public static ItemStack safeCopy(ItemStack in) {
        return in == null ? null : in.copy();
    }

    // Package-private so that the widget itself can send this
    void sendWidgetData(Widget_Neptune<?> widget, IPayloadWriter writer) {
        int widgetId = widgets.indexOf(widget);
        if (widgetId == -1) {
            if (DEBUG) {
                throw new IllegalArgumentException(
                    "Invalid Widget Request! (" + (widget == null ? "null" : widget.getClass()) + ")");
            } else {
                BCLog.logger.warn("[lib.container] Received an invalid widget sending request!");
                BCLog.logger.warn("[lib.container]   Widget {id = {}, class = {}}", widgetId, widget.getClass());
                BCLog.logger.warn("[lib.container]   AbstractContainerMenu {class = {}}", getClass());
                BCLog.logger.warn("[lib.container]   Player {class = {}, name = {}}",
                    player.getClass(), player.getName().getString());
            }
        } else {
            sendMessage(NET_WIDGET, (buffer) -> {
                buffer.writeShort(widgetId);
                writer.write(buffer);
            });
        }
    }

    /** {@code Level} implements {@code AutoCloseable} now (closed by the server on unload), but that's purely
     * an internal lifecycle detail - calling code reading {@link Player#level()} should never try to close it
     * itself, so the "resource not used in try-with-resources" inspection is a false positive here. */
    @SuppressWarnings("resource")
    public final void sendMessage(int id) {
        boolean isClient = player.level().isClientSide();
        sendMessage(id, (buffer) -> writeMessage(id, buffer, isClient));
    }

    @SuppressWarnings("resource")
    public final void sendMessage(int id, IPayloadWriter writer) {
        PacketBufferBC payload = PacketBufferBC.write(writer);
        MessageContainer message = new MessageContainer(containerId, id, payload);
        if (player.level().isClientSide()) {
            MessageManager.sendToServer(message);
        } else {
            MessageManager.sendTo(message, (ServerPlayer) player);
        }
    }

    /** @param isClientSide true if called on the logical client side */
    public void writeMessage(int id, PacketBufferBC buffer, boolean isClientSide) {}

    /** @param isClientSide true if called on the logical client side
     *  @param sender       the sending player (non-null on server, null on client) */
    public void readMessage(int id, PacketBufferBC buffer, boolean isClientSide, @Nullable ServerPlayer sender) {
        if (id == NET_WIDGET) {
            int widgetId = buffer.readUnsignedShort();
            if (widgetId < 0 || widgetId >= widgets.size()) {
                if (DEBUG) {
                    if (!isClientSide) {
                        BCLog.logger.warn(
                            "Received unknown or invalid widget ID {} on side SERVER (for player {})",
                            widgetId, player.getName().getString());
                    } else {
                        BCLog.logger.warn("Received unknown or invalid widget ID {} on side CLIENT", widgetId);
                    }
                }
            } else {
                Widget_Neptune<?> widget = widgets.get(widgetId);
                if (!isClientSide) {
                    widget.handleWidgetDataServer(sender, buffer);
                } else {
                    widget.handleWidgetDataClient(buffer);
                }
            }
        } else if (!isClientSide) {
            if (id == NET_SET_PHANTOM) {
                readSingleSetPhantom(buffer, sender);
            } else if (id == NET_SET_PHANTOM_MULTI) {
                int count = buffer.readUnsignedByte();
                for (int i = 0; i < count; i++) {
                    readSingleSetPhantom(buffer, sender);
                }
            }
        }
    }

    private void readSingleSetPhantom(PacketBufferBC buffer, @Nullable ServerPlayer sender) {
        int idx = buffer.readVarInt();
        ItemStack stack = buffer.readItemStack();
        if (idx >= 0 && idx < slots.size()) {
            Slot s = slots.get(idx);
            if (s instanceof SlotPhantom ph) {
                ItemHandlerSimple handler = ph.itemHandler;
                if (handler.canSet(ph.handlerIndex, stack)) {
                    handler.setStackInSlot(ph.handlerIndex, stack);
                } else {
                    String senderName = sender != null ? sender.getName().getString() : "unknown";
                    BCLog.logger.warn(
                        "[lib.container] Received an illegal phantom slot setting request! "
                            + "[The item handler disallowed the replacement] (Client = {}, slot_index = {}, stack = {})",
                        senderName, idx, stack);
                }
                return;
            }
        }
        String senderName = sender != null ? sender.getName().getString() : "unknown";
        BCLog.logger.warn(
            "[lib.container] Received an illegal phantom slot setting request! "
                + "[Didn't find a phantom slot for the given index] (Client = {}, slot_index = {})",
            senderName, idx);
    }

    /** @throws IllegalArgumentException if a {@link SlotPhantom} couldn't be found with that handler and index */
    public void sendSetPhantomSlot(ItemHandlerSimple handler, int index, ItemStack to) {
        sendSetPhantomSlot(findPhantomSlot(handler, index), to);
    }

    /** @param stacks The list of stacks to send. NOTE: this list CAN include nulls — that means no change. */
    public void sendSetPhantomSlots(ItemHandlerSimple handler, List<ItemStack> stacks) {
        if (handler.size() < stacks.size()) {
            throw new IllegalStateException("Too many ItemStacks in the list to change, compared to the "
                + "size of the inventory! (list = " + stacks + ", handler = " + handler + ")");
        }
        int[] indexes = new int[stacks.size()];
        NonNullList<ItemStack> destinationStacks = NonNullList.create();
        int i2 = 0;
        for (int i = 0; i < stacks.size(); i++) {
            ItemStack stack = stacks.get(i);
            if (stack == null) continue;
            destinationStacks.add(stack);
            indexes[i2] = findPhantomSlot(handler, i);
            i2++;
        }
        indexes = Arrays.copyOf(indexes, i2);
        sendSetPhantomSlots(indexes, destinationStacks);
    }

    private int findPhantomSlot(ItemHandlerSimple handler, int index) {
        int i = 0;
        for (Slot slot : slots) {
            if (slot instanceof SlotPhantom ph) {
                if (ph.itemHandler == handler && ph.handlerIndex == index) {
                    return i;
                }
            }
            i++;
        }
        throw new IllegalArgumentException("Couldn't find a slot for " + index + " @ " + handler + " in " + getClass());
    }

    public void sendSetPhantomSlot(SlotPhantom slot, ItemStack to) {
        int index = slots.indexOf(slot);
        if (index == -1) {
            throw new IllegalArgumentException("Couldn't find a slot for " + slot + " in " + getClass());
        }
        sendSetPhantomSlot(index, to);
    }

    private void sendSetPhantomSlot(int phIndex, ItemStack to) {
        sendMessage(NET_SET_PHANTOM, (buffer) -> {
            buffer.writeVarInt(phIndex);
            buffer.writeItemStack(to);
        });
    }

    private void sendSetPhantomSlots(int[] indexes, NonNullList<ItemStack> stacks) {
        if (indexes.length != stacks.size()) {
            throw new IllegalArgumentException("Sizes don't match! (" + indexes.length + " vs " + stacks.size() + ")");
        }
        sendMessage(NET_SET_PHANTOM_MULTI, (buffer) -> {
            buffer.writeByte(indexes.length);
            for (int i = 0; i < indexes.length; i++) {
                buffer.writeVarInt(indexes[i]);
                buffer.writeItemStack(stacks.get(i));
            }
        });
    }
}
