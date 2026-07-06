/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.gui.button;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;


import buildcraft.lib.gui.BuildCraftGui;
import buildcraft.lib.gui.pos.GuiRectangle;
import buildcraft.lib.misc.GuiUtil;

/** An image button that draws its states downwards, starting at baseU. */

@Deprecated
public class GuiImageButton extends GuiAbstractButton {
    private final int u, v, baseU, baseV;
    private final Identifier texture;

    public GuiImageButton(BuildCraftGui gui, int id, int x, int y, int size, Identifier texture, int u, int v) {
        this(gui, id, x, y, size, texture, 0, 0, u, v);
    }

    public GuiImageButton(BuildCraftGui gui, int id, int x, int y, int size, Identifier texture, int baseU, int baseV, int u, int v) {
        super(gui, "" + id, new GuiRectangle(x, y, size, size));
        this.u = u;
        this.v = v;
        this.baseU = baseU;
        this.baseV = baseV;
        this.texture = texture;
    }

    @Override
    public void drawBackground(GuiGraphicsExtractor graphics, float partialTicks) {
        if (!visible) {
            return;
        }

        int buttonState = getButtonState();

        // GlStateManager.color/.enableAlpha/.disableBlend have no 1.21 equivalent - see ISprite's porting note.
        // 256x256 matches the standard BC GUI texture sheet size convention (see GuiIcon's default texSize).
        GuiUtil.drawTexturedModalRect(
            graphics, texture, getX(), getY(), baseU + buttonState * getWidth(), baseV, getWidth(), getHeight(), 256, 256
        );
        GuiUtil.drawTexturedModalRect(
            graphics, texture, getX() + 1, getY() + 1, u, v, getWidth() - 2, getHeight() - 2, 256, 256
        );
    }

    private int getButtonState() {
        if (!this.enabled) {
            return 0;
        }

        if (isMouseOver()) {
            if (!this.active) {
                return 2;
            } else {
                return 4;
            }
        }

        if (!this.active) {
            return 1;
        } else {
            return 3;
        }
    }
}
