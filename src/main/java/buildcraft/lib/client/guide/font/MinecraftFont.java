/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.client.guide.font;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;

/** Implements a font that delegates to Minecraft's own {@link Font}.
 * <p>
 * <b>Porting note:</b> {@link IFontRenderer#drawString} has no {@link GuiGraphicsExtractor} parameter in its
 * contract (it's used throughout the guide book system, which doesn't thread one through), so callers must set
 * the current frame's graphics via {@link #setGraphics} immediately before calling {@link #drawString} - the same
 * "valid only for the duration of the current draw call" pattern used by
 * {@link buildcraft.lib.gui.GuiBC8#currentGraphics}. */
public enum MinecraftFont implements IFontRenderer {
    INSTANCE;

    private GuiGraphicsExtractor graphics;

    public void setGraphics(GuiGraphicsExtractor graphics) {
        this.graphics = graphics;
    }

    private static Font getFontRenderer() {
        return Minecraft.getInstance().font;
    }

    @Override
    public int getStringWidth(String text) {
        return getFontRenderer().width(text);
    }

    @Override
    public int getFontHeight(String text) {
        return getMaxFontHeight();
    }

    @Override
    public int getMaxFontHeight() {
        return getFontRenderer().lineHeight;
    }

    @Override
    public int drawString(String text, int x, int y, int colour, boolean shadow, boolean centered, float scale) {
        if (graphics == null) {
            return 0;
        }
        Font font = getFontRenderer();
        int width = font.width(text);

        boolean needsScale = scale != 1;
        int drawX = x;
        int drawY = y;
        if (needsScale) {
            graphics.pose().pushMatrix();
            graphics.pose().scale(scale, scale);
            drawX = (int) (x / scale);
            drawY = (int) (y / scale);
        }
        if (centered) {
            drawX -= width / 2;
        }

        graphics.text(font, text, drawX, drawY, colour, shadow);

        if (needsScale) {
            graphics.pose().popMatrix();
            return (int) (width * scale);
        }
        return width;
    }

    @Override
    public List<String> wrapString(String text, int maxWidth, boolean shadow, float scale) {
        List<FormattedText> lines = getFontRenderer().getSplitter().splitLines(text, (int) (maxWidth / scale), Style.EMPTY);
        List<String> result = new ArrayList<>(lines.size());
        for (FormattedText line : lines) {
            result.add(line.getString());
        }
        return result;
    }
}
