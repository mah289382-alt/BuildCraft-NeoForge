/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.client.guide.parts;

import net.minecraft.client.gui.GuiGraphicsExtractor;

import buildcraft.api.core.render.ISprite;

import buildcraft.lib.client.guide.GuiGuide;
import buildcraft.lib.gui.GuiSpriteScaled;

public class GuideImage extends GuidePart {
    public static final int PIXEL_HEIGHT = 42;
    final ISprite sprite;
    final GuiSpriteScaled icon, full;
    final int width, height;

    public GuideImage(GuiGuide gui, ISprite sprite, int srcWidth, int srcHeight, int width, int height) {
        super(gui);
        this.sprite = sprite;
        // Porting note: the old auto-scaling fallback for width<=0/height<=0 that used to live here is gone -
        // GuideImageFactory (this class's only caller) already resolves both to real positive values itself
        // before constructing this, so it was dead code even before the port.
        this.width = width;
        this.height = height;
        icon = new GuiSpriteScaled(sprite, width, height);
        full = new GuiSpriteScaled(sprite, srcWidth, srcHeight);
    }

    @Override
    public PagePosition renderIntoArea(GuiGraphicsExtractor graphics, int x, int y, int width, int height,
        PagePosition current, int index) {
        if (height - current.pixel < this.height) {
            current = current.nextPage();
        }
        if (index == current.page) {
            y += current.pixel;
            int w = this.width;
            int h = this.height;
            icon.drawAt(graphics, x, y);

            GuiGuide.BORDER_TOP_LEFT.drawAt(graphics, x, y);
            GuiGuide.BORDER_TOP_RIGHT.drawAt(graphics, x + w - GuiGuide.BORDER_TOP_RIGHT.width, y);
            GuiGuide.BORDER_BOTTOM_LEFT.drawAt(graphics, x, y + h - GuiGuide.BORDER_BOTTOM_LEFT.height);
            GuiGuide.BORDER_BOTTOM_RIGHT.drawAt(
                graphics, x + w - GuiGuide.BORDER_BOTTOM_RIGHT.width, y + h - GuiGuide.BORDER_BOTTOM_RIGHT.height
            );
        }
        return current.nextLine(this.height + 1, height);
    }

    @Override
    public PagePosition handleMouseClick(int x, int y, int unusedWidth, int height, PagePosition current, int index,
        int mouseX, int mouseY) {
        if (height - current.pixel < this.height) {
            current = current.nextPage();
        }
        return current.nextLine(this.height + 1, height);
    }
}
