/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.transport.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.Identifier;

import buildcraft.lib.gui.GuiBC8;
import buildcraft.lib.gui.GuiIcon;

import buildcraft.transport.BCTransportSprites;
import buildcraft.transport.container.ContainerFilteredBuffer_BC8;

public class GuiFilteredBuffer extends GuiBC8<ContainerFilteredBuffer_BC8> {
    private static final Identifier TEXTURE_BASE = Identifier.parse("buildcrafttransport:textures/gui/filtered_buffer.png");
    private static final int SIZE_X = 176, SIZE_Y = 169;
    private static final GuiIcon ICON_GUI = new GuiIcon(TEXTURE_BASE, 0, 0, SIZE_X, SIZE_Y);

    public GuiFilteredBuffer(ContainerFilteredBuffer_BC8 container) {
        super(container, SIZE_X, SIZE_Y);
    }

    @Override
    protected void drawBackgroundLayer(GuiGraphicsExtractor graphics, float partialTicks) {
        ICON_GUI.drawAt(graphics, mainGui.rootElement);
        // GuiGraphicsExtractor.item(...) handles GUI item lighting itself - no separate RenderHelper calls needed.
        for (int i = 0; i < 9; i++) {
            ItemStack stack = container.tile.invFilter.getStackInSlot(i);
            double currentX = mainGui.rootElement.getX() + 8 + i * 18;
            double currentY = mainGui.rootElement.getY() + 61;
            if (!stack.isEmpty()) {
                graphics.item(stack, (int) currentX, (int) currentY);
            } else {
                // Porting note: GuiIcon#drawAt(..., ISprite, ...) wants the ISprite directly - SpriteHolder
                // itself already implements ISprite, so .getSprite() (the resolved TextureAtlasSprite instead)
                // was the wrong type to pass here.
                GuiIcon.drawAt(
                    graphics, BCTransportSprites.NOTHING_FILTERED_BUFFER_SLOT, currentX, currentY, 16, 16
                );
            }
        }
        // The old code redrew ICON_GUI a second time at 70% alpha on top of everything (a GlStateManager.color
        // trick) - 1.21's raw-texture blit has no per-call alpha (see SpriteNineSliced's porting note), and since
        // the redraw used the exact same icon/position, it was visually a no-op once the trick is gone, so it's
        // dropped rather than drawn fully-opaque (which would do nothing but waste a draw call).
    }

    @Override
    protected void drawForegroundLayer(GuiGraphicsExtractor graphics) {
        int x = leftPos;
        int y = topPos;
        // Porting note: I18n#format(String) was renamed to get(String, Object...).
        String title = I18n.get("tile.filteredBufferBlock.name");
        int xPos = (imageWidth - font.width(title)) / 2;
        graphics.text(font, title, x + xPos, y + 10, 0x404040);
    }
}
