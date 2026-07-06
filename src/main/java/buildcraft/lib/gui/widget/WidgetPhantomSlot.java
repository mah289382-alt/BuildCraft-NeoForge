/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.gui.widget;

import java.util.List;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;


import buildcraft.api.core.BCLog;

import buildcraft.lib.gui.BuildCraftGui;
import buildcraft.lib.gui.ContainerBC_Neptune;
import buildcraft.lib.gui.GuiElementSimple;
import buildcraft.lib.gui.IInteractionElement;
import buildcraft.lib.gui.Widget_Neptune;
import buildcraft.lib.gui.elem.ToolTip;
import buildcraft.lib.gui.pos.IGuiArea;
import buildcraft.lib.misc.GuiUtil;
import buildcraft.lib.misc.StackUtil;
import buildcraft.lib.net.PacketBufferBC;

/** Defines a widget that represents a phantom slot. */
public class WidgetPhantomSlot extends Widget_Neptune<ContainerBC_Neptune> {
    private static final byte NET_CLIENT_TO_SERVER_CLICK = 0;
    private static final byte NET_SERVER_TO_CLIENT_ITEM = 0;

    private static final byte CLICK_FLAG_SHIFT = 1;
    private static final byte CLICK_FLAG_SINGLE = 2;
    private static final byte CLICK_FLAG_CLONE = 4;

    @Nonnull
    private ItemStack stack = StackUtil.EMPTY;

    public WidgetPhantomSlot(ContainerBC_Neptune container) {
        super(container);
    }

    @Override
    public void handleWidgetDataServer(@Nullable ServerPlayer sender, PacketBufferBC buffer) {
        byte id = buffer.readByte();
        if (id == NET_CLIENT_TO_SERVER_CLICK) {
            byte flags = buffer.readByte();
            tryMouseClick(flags);
        }
    }

    void tryMouseClick(int flags) {
        boolean shift = (flags & CLICK_FLAG_SHIFT) == CLICK_FLAG_SHIFT;
        boolean single = (flags & CLICK_FLAG_SINGLE) == CLICK_FLAG_SINGLE;
        boolean clone = (flags & CLICK_FLAG_CLONE) == CLICK_FLAG_CLONE;
        if (clone) {
            if (container.player.isCreative()) {
                ItemStack get = getStack();
                if (!get.isEmpty() && container.player.containerMenu.getCarried().isEmpty()) {
                    container.player.containerMenu.setCarried(get.copy());
                }
            }
        } else if (shift) {
            setStack(StackUtil.EMPTY, true);
        } else {
            ItemStack toSet = container.player.containerMenu.getCarried();
            if (toSet.isEmpty()) {
                setStack(StackUtil.EMPTY, true);
            } else {
                toSet = toSet.copy();
                if (single) {
                    toSet.setCount(1);
                }
                setStack(toSet, true);
            }
        }
    }

    @Override

    public void handleWidgetDataClient(PacketBufferBC buffer) {
        byte id = buffer.readByte();
        if (id == NET_SERVER_TO_CLIENT_ITEM) {
            stack = StackUtil.asNonNull(buffer.readItemStack());
            onSetStack();
        }
    }

    protected int getMaxStackSize(ItemStack stack) {
        return stack.getMaxStackSize();
    }

    @Nonnull
    public ItemStack getStack() {
        return stack;
    }

    /** {@code Level} implements {@code AutoCloseable} now (closed by the server on unload), but that's purely
     * an internal lifecycle detail - calling code reading {@code container.player.level()} should never try to
     * close it itself, so the "resource not used in try-with-resources" inspection is a false positive here
     * (same as elsewhere in this port, e.g. {@code Tank#transferStackToTank}). */
    @SuppressWarnings("resource")
    public final void setStack(@Nonnull ItemStack stack, boolean tellClient) {
        this.stack = StackUtil.asNonNull(stack);
        int max = getMaxStackSize(stack);
        if (stack.getCount() > max) {
            this.stack.setCount(max);
        }
        if (tellClient && !container.player.level().isClientSide()) {
            sendWidgetData(buffer -> {
                buffer.writeByte(NET_SERVER_TO_CLIENT_ITEM);
                buffer.writeItemStack(stack);
            });
        }
        onSetStack();
    }

    protected void onSetStack() {}


    public class GuiElementPhantomSlot extends GuiElementSimple implements IInteractionElement {
        private final ToolTip tooltip = GuiUtil.createToolTip(this::getStack);

        public GuiElementPhantomSlot(BuildCraftGui gui, IGuiArea area) {
            super(gui, area);
        }

        @Override
        public void drawForeground(GuiGraphicsExtractor graphics, float partialTicks) {
            // GuiGraphicsExtractor.item(...) handles GUI item lighting itself - no separate RenderHelper calls
            // needed any more.
            graphics.item(getStack(), (int) getX(), (int) getY());
            if (contains(gui.mouse) && shouldDrawHighlight()) {
                GuiUtil.drawRect(graphics, this, 0x70_FF_FF_FF);
            }
        }

        protected boolean shouldDrawHighlight() {
            return true;
        }

        @Nonnull
        public ItemStack getStack() {
            return WidgetPhantomSlot.this.getStack();
        }

        /** <b>Porting note:</b> {@code Screen.isShiftKeyDown()} (a static poll, 1.16-1.20) is gone - modern
         * {@code Screen} has no static modifier-key helper at all any more (shift/ctrl/alt state is only
         * exposed per-event, via {@code MouseButtonEvent}/{@code KeyEvent}'s {@code hasShiftDown()}), but this
         * callback only receives a bare {@code int button}, no live input event - so the real GLFW key state is
         * polled directly instead, via {@code InputConstants.isKeyDown(Window, int)} (checking both shift keys,
         * matching what the old static helper covered). {@code Minecraft#gameSettings} -&gt; {@code
         * Minecraft#options} (renamed). {@code KeyMapping#isActiveAndMatches(int)} (matching a raw input code
         * against a binding) doesn't exist any more either - {@code KeyMapping#isDown()} (the binding's current
         * held-down state) is used instead, since there's no live event here to extract an input code from to
         * match against in the first place. */
        @Override
        public void onMouseClicked(int button) {
            if (contains(gui.mouse)) {
                byte flags = 0;
                if (button == 1) flags |= CLICK_FLAG_SINGLE;
                Window window = gui.mc.getWindow();
                boolean shiftDown = InputConstants.isKeyDown(window, InputConstants.KEY_LSHIFT)
                    || InputConstants.isKeyDown(window, InputConstants.KEY_RSHIFT);
                if (shiftDown) flags |= CLICK_FLAG_SHIFT;
                if (gui.mc.options.keyPickItem.isDown()) {
                    flags |= CLICK_FLAG_CLONE;
                    BCLog.logger.info("clone");
                }
                final byte writtenFlags = flags;
                // Pretend what we did was right
                WidgetPhantomSlot.this.tryMouseClick(flags);
                // Tell the server what we just did so we can get confirmation that it was right
                WidgetPhantomSlot.this.sendWidgetData(buffer -> {
                    buffer.writeByte(NET_CLIENT_TO_SERVER_CLICK);
                    buffer.writeByte(writtenFlags);
                });
            }
        }

        @Override
        public void addToolTips(List<ToolTip> tooltips) {
            if (contains(gui.mouse) && !getStack().isEmpty()) {
                tooltips.add(tooltip);
                tooltip.refresh();
            }
        }
    }
}
