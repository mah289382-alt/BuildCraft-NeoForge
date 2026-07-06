/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.client.guide.parts;

import java.util.List;

import net.minecraft.client.gui.GuiGraphicsExtractor;

import buildcraft.lib.client.guide.GuiGuide;
import buildcraft.lib.client.guide.PageLine;

public class GuideText extends GuidePart {
    public final PageLine text;

    public GuideText(GuiGuide gui, String text) {
        this(gui, new PageLine(0, text, false));
    }

    public GuideText(GuiGuide gui, PageLine text) {
        super(gui);
        this.text = text;
    }

    @Override
    public PagePosition renderIntoArea(GuiGraphicsExtractor graphics, int x, int y, int width, int height,
        PagePosition current, int index) {
        PagePosition newPos = renderLine(graphics, current, text, x, y, width, height, index);
        if (wasHovered && didRender) {
            List<String> tooltip = text.getTooltip();
            if (tooltip != null && !tooltip.isEmpty()) {
                gui.tooltips.add(tooltip);
            }
        }
        return newPos;
    }

    @Override
    public PagePosition handleMouseClick(int x, int y, int width, int height, PagePosition current, int index,
        int mouseX, int mouseY) {
        // null graphics: pageRenderIndex=-1 never matches a real PagePosition.page, so renderLine's
        // graphics-dependent drawing branches never execute here - this call is purely for the position/hover
        // math, matching how it was already used for hit-testing (see GuidePart#renderLine's pageRenderIndex
        // param doc).
        return renderLine(null, current, text, x, y, width, height, -1);
    }

    @Override
    public String toString() {
        return text.toString();
    }
}
