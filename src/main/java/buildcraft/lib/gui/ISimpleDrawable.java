/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;

import buildcraft.lib.gui.pos.IGuiPosition;

/** <b>Porting note:</b> MC 1.21's GUI rendering is a deferred model - {@link GuiGraphicsExtractor} is a per-frame
 * instance created by the {@code Screen} and handed down through {@code extractRenderState}/
 * {@code extractContents}, with no static/singleton way to obtain one. Every drawing method here therefore takes
 * one as its first parameter now. */
@FunctionalInterface
public interface ISimpleDrawable {
    void drawAt(GuiGraphicsExtractor graphics, double x, double y);

    default void drawAt(GuiGraphicsExtractor graphics, IGuiPosition element) {
        drawAt(graphics, element.getX(), element.getY());
    }

    default ISimpleDrawable andThen(ISimpleDrawable after) {
        ISimpleDrawable t = this;
        return (graphics, x, y) -> {
            t.drawAt(graphics, x, y);
            after.drawAt(graphics, x, y);
        };
    }
}
