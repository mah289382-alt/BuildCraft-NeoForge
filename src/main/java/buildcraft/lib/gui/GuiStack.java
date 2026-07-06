/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

public class GuiStack implements ISimpleDrawable {
    private final ItemStack stack;

    public GuiStack(ItemStack stack) {
        this.stack = stack;
    }

    @Override
    public void drawAt(GuiGraphicsExtractor graphics, double x, double y) {
        // GuiGraphicsExtractor.item(...) handles GUI item lighting/the item model render state itself - no
        // separate RenderHelper.enableGUIStandardItemLighting()/disableStandardItemLighting() or colour reset is
        // needed any more (those had no 1.21 equivalent regardless - see ISprite's porting note).
        graphics.item(stack, (int) x, (int) y);
    }
}
