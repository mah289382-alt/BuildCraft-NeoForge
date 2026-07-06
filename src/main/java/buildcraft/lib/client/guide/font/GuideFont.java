/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.client.guide.font;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import buildcraft.lib.client.guide.node.FormatString;
import buildcraft.lib.client.sprite.DynamicTextureBC;
import buildcraft.lib.misc.ColourUtil;

/** <b>Porting note:</b> {@link IFontRenderer#drawString} has no {@link GuiGraphicsExtractor} parameter in its
 * contract (see {@link MinecraftFont}'s own porting note on this), so callers must set the current frame's
 * graphics via {@link #setGraphics} immediately before calling {@link #drawString}. */
public class GuideFont implements IFontRenderer {

    private final DynamicTextureBC tex = new DynamicTextureBC(512, 512);
    private final BufferedImage img;
    private final Graphics2D g2d;

    private final Font font;

    private GuiGraphicsExtractor graphics;

    public GuideFont(Font font) {
        this.font = font;
        this.img = new BufferedImage(512, 512, BufferedImage.TYPE_INT_ARGB);
        this.g2d = img.createGraphics();
    }

    public void setGraphics(GuiGraphicsExtractor graphics) {
        this.graphics = graphics;
    }

    @Override
    public int getStringWidth(String text) {
        FontMetrics metrics = g2d.getFontMetrics(font);
        Rectangle2D rect = metrics.getStringBounds(ColourUtil.stripAllFormatCodes(text), g2d);
        return (int) rect.getWidth();
    }

    @Override
    public int getFontHeight(String text) {
        FontMetrics metrics = g2d.getFontMetrics(font);
        Rectangle2D rect = metrics.getStringBounds(ColourUtil.stripAllFormatCodes(text), g2d);
        return (int) rect.getHeight();
    }

    @Override
    public int getMaxFontHeight() {
        return g2d.getFontMetrics().getMaxAscent() + g2d.getFontMetrics().getMaxDescent();
    }

    @Override
    public int drawString(String text, int x, int y, int shade, boolean shadow, boolean centered, float scale) {
        if (graphics == null) {
            return 0;
        }
        text = ColourUtil.stripAllFormatCodes(text);
        Minecraft mc = Minecraft.getInstance();
        double scaleFactor = mc.getWindow().getGuiScale();

        g2d.setColor(new Color(0, 0, 0, 255));
        g2d.fillRect(0, 0, 512, 512);
        g2d.setColor(new Color(0xFF_FF_FF));
        Font f2 = font.deriveFont(font.getSize2D() * scale * (float) scaleFactor);
        if (shadow) {
            f2 = f2.deriveFont(Font.BOLD);
        }
        FontMetrics metrics = g2d.getFontMetrics(f2);
        g2d.setFont(f2);
        Rectangle2D rect = metrics.getStringBounds(text, g2d);
        int font_height = metrics.getMaxAscent() + metrics.getMaxDescent();
        g2d.drawString(text, 0, metrics.getMaxAscent());

        for (int _x = 0; _x < 512; _x++) {
            for (int _y = 0; _y <= font_height; _y++) {
                int rgb = img.getRGB(_x, _y);
                if ((rgb & 0xFF) == 0) rgb = 0;
                tex.setColor(_x, _y, rgb);
            }
        }
        tex.updateTexture();
        if (centered) {
            x -= (int) (rect.getWidth() / 2 / scaleFactor);
        }

        // Porting note: DynamicTextureBC#draw(...) doesn't exist anymore - the immediate-mode GL draw it used
        // to do is gone, see that class's own porting note. Blit the baked-glyph sub-rectangle of the backing
        // texture through GuiGraphicsExtractor instead, the same way GuiIcon does for sprite-backed icons.
        int drawX = x;
        int drawY = (int) (y - metrics.getMaxDescent() / scaleFactor);
        int drawWidth = (int) (rect.getWidth() / scaleFactor);
        int drawHeight = (int) ((rect.getHeight() + 1) / scaleFactor);
        float u1 = (drawWidth / (float) tex.width) * tex.getMaxU();
        float v1 = (drawHeight / (float) tex.height) * tex.getMaxV();
        graphics.blit(tex.getLocation(), drawX, drawY, drawX + drawWidth, drawY + drawHeight, 0f, u1, 0f, v1);

        return (int) rect.getWidth();
    }

    /** Porting note: this used to be an unimplemented stub (always returning the whole string as one "line",
     * with a {@code FontState} helper built and then discarded without ever being used for anything). Real
     * wrapping just needed {@link FormatString#wrap(IFontRenderer, int)} - the same general-purpose,
     * format-aware word-wrap algorithm {@code GuidePart#renderLine} already uses against any {@link
     * IFontRenderer} - called here in a loop until nothing more needs splitting off. */
    @Override
    public List<String> wrapString(String text, int maxWidth, boolean shadow, float scale) {
        List<String> lines = new ArrayList<>();
        int scaledWidth = (int) (maxWidth / scale);
        FormatString next = FormatString.split(text);
        while (next != null) {
            FormatString[] split = next.wrap(this, scaledWidth);
            lines.add(split[0].getFormatted());
            next = split.length == 1 ? null : split[1];
        }
        return lines;
    }
}
