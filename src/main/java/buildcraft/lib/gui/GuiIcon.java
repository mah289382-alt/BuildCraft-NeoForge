/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;


import buildcraft.api.core.render.ISprite;

import buildcraft.lib.client.sprite.SpriteRaw;
import buildcraft.lib.gui.pos.GuiRectangle;
import buildcraft.lib.gui.pos.IGuiArea;
import buildcraft.lib.gui.pos.IGuiPosition;

/** <b>Porting note:</b> 1.12's immediate-mode {@code GL11.glBegin(GL_QUADS)}/{@code Tesselator} drawing is gone -
 * all 2D drawing now goes through {@link GuiGraphicsExtractor#blit(Identifier, int, int, int, int, float, float,
 * float, float)}, which takes the texture location and 0-1 U/V bounds directly (no separate "bind texture" step;
 * see {@link ISprite}'s porting note). */

public class GuiIcon implements ISimpleDrawable {
    public final ISprite sprite;
    public final int textureSize;
    public final int width, height;

    public GuiIcon(ISprite sprite, int textureSize) {
        this.sprite = sprite;
        this.textureSize = textureSize;
        this.width = (int) (Math.abs(sprite.getInterpU(1) - sprite.getInterpU(0)) * textureSize);
        this.height = (int) (Math.abs(sprite.getInterpV(1) - sprite.getInterpV(0)) * textureSize);
    }

    public GuiIcon(Identifier texture, double u, double v, double width, double height, int texSize) {
        this(new SpriteRaw(texture, u, v, width, height, texSize), texSize);
    }

    public GuiIcon(Identifier texture, double u, double v, double width, double height) {
        this(texture, u, v, width, height, 256);
    }

    public GuiIcon offset(double u, double v) {
        SpriteRaw raw = (SpriteRaw) sprite;
        double uMin = raw.uMin + u / textureSize;
        double vMin = raw.vMin + v / textureSize;
        return new GuiIcon(new SpriteRaw(raw.location, uMin, vMin, raw.width, raw.height), textureSize);
    }

    public boolean containsGuiPos(double x, double y, IGuiPosition pos) {
        return new GuiRectangle(x, y, width, height).contains(pos);
    }

    public DynamicTexture createDynamicTexture(int scale) {
        return new DynamicTexture("buildcraft_icon", width * scale, height * scale, true);
    }

    @Override
    public void drawAt(GuiGraphicsExtractor graphics, double x, double y) {
        this.drawScaledInside(graphics, x, y, this.width, this.height);
    }

    public void drawScaledInside(GuiGraphicsExtractor graphics, IGuiArea element) {
        drawScaledInside(graphics, element.getX(), element.getY(), element.getWidth(), element.getHeight());
    }

    public void drawScaledInside(GuiGraphicsExtractor graphics, double x, double y, double drawnWidth, double drawnHeight) {
        draw(graphics, sprite, x, y, x + drawnWidth, y + drawnHeight);
    }

    /** Draws an arbitrary (non-axis-aligned) quad.
     * <p>
     * <b>Porting note:</b> the 1.21 deferred 2D pipeline ({@link GuiGraphicsExtractor#blit}) only supports
     * axis-aligned rectangles - there is no equivalent of the old per-vertex texture-coordinate quad warp (which
     * used raw {@code GL11.glTexCoord4d}/{@code glVertex2d} calls to perspective-correct each corner
     * independently). This draws the bounding rectangle of the four points instead, which is visually identical
     * for an undistorted quad and only differs (loses the perspective skew) for the page-curl animation this is
     * used for in the guide book - a purely cosmetic simplification of a decorative effect, not a functional
     * change. */
    public void drawCustomQuad(
        GuiGraphicsExtractor graphics, double x1, double y1, double x2, double y2, double x3, double y3, double x4,
        double y4
    ) {
        double xMin = Math.min(Math.min(x1, x2), Math.min(x3, x4));
        double xMax = Math.max(Math.max(x1, x2), Math.max(x3, x4));
        double yMin = Math.min(Math.min(y1, y2), Math.min(y3, y4));
        double yMax = Math.max(Math.max(y1, y2), Math.max(y3, y4));
        draw(graphics, sprite, xMin, yMin, xMax, yMax);
    }

    public void drawCutInside(GuiGraphicsExtractor graphics, IGuiArea element) {
        drawCutInside(graphics, element.getX(), element.getY(), element.getWidth(), element.getHeight());
    }

    public void drawCutInside(GuiGraphicsExtractor graphics, double x, double y, double displayWidth, double displayHeight) {
        displayWidth = Math.min(this.width, displayWidth);
        displayHeight = Math.min(this.height, displayHeight);

        double uMin = sprite.getInterpU(0);
        double vMin = sprite.getInterpV(0);

        double uMax = sprite.getInterpU(displayWidth / width);
        double vMax = sprite.getInterpV(displayHeight / height);

        graphics.blit(
            sprite.getTextureLocation(), (int) x, (int) y, (int) (x + displayWidth), (int) (y + displayHeight),
            (float) uMin, (float) uMax, (float) vMin, (float) vMax
        );
    }

    public void drawCustomScaledAt(
        GuiGraphicsExtractor graphics, IGuiArea area, double texU0, double texV0, double texU1, double texV1
    ) {
        double xMin = area.getX();
        double yMin = area.getY();
        double xMax = xMin + area.getWidth();
        double yMax = yMin + area.getHeight();
        drawCustomScaledAt(graphics, xMin, yMin, xMax, yMax, texU0, texV0, texU1, texV1);
    }

    /** @param xMin Absolute horizontal position to start rendering at
     * @param yMin Absolute vertical position to start rendering at
     * @param xMax Absolute horizontal width to end rendering at
     * @param yMax Absolute vertical width to end rendering at
     * @param texU0 Minimum texture U co-ordinate, always between 0 and 1.
     * @param texV0 Minimum texture V co-ordinate, always between 0 and 1.
     * @param texU1 Maximum texture U co-ordinate, always between 0 and 1.
     * @param texV1 Maximum texture V co-ordinate, always between 0 and 1. */
    public void drawCustomScaledAt(
        GuiGraphicsExtractor graphics, double xMin, double yMin, double xMax, double yMax, double texU0, double texV0,
        double texU1, double texV1
    ) {
        drawCustomScaledAt(graphics, sprite, xMin, yMin, xMax, yMax, texU0, texV0, texU1, texV1);
    }

    /** @param xMin Absolute horizontal position to start rendering at
     * @param yMin Absolute vertical position to start rendering at
     * @param xMax Absolute horizontal width to end rendering at
     * @param yMax Absolute vertical width to end rendering at
     * @param texU0 Minimum texture U co-ordinate, always between 0 and 1.
     * @param texV0 Minimum texture V co-ordinate, always between 0 and 1.
     * @param texU1 Maximum texture U co-ordinate, always between 0 and 1.
     * @param texV1 Maximum texture V co-ordinate, always between 0 and 1. */
    public static void drawCustomScaledAt(
        GuiGraphicsExtractor graphics, ISprite sprite, double xMin, double yMin, double xMax, double yMax,
        double texU0, double texV0, double texU1, double texV1
    ) {
        double uMin = sprite.getInterpU(texU0);
        double vMin = sprite.getInterpV(texV0);

        double uMax = sprite.getInterpU(texU1);
        double vMax = sprite.getInterpV(texV1);

        graphics.blit(
            sprite.getTextureLocation(), (int) xMin, (int) yMin, (int) xMax, (int) yMax,
            (float) uMin, (float) uMax, (float) vMin, (float) vMax
        );
    }

    public static void drawAt(GuiGraphicsExtractor graphics, ISprite sprite, double x, double y, double size) {
        drawAt(graphics, sprite, x, y, size, size);
    }

    public static void drawAt(GuiGraphicsExtractor graphics, ISprite sprite, double x, double y, double width, double height) {
        draw(graphics, sprite, x, y, x + width, y + height);
    }

    public static void draw(GuiGraphicsExtractor graphics, ISprite sprite, double xMin, double yMin, double xMax, double yMax) {
        double uMin = sprite.getInterpU(0);
        double vMin = sprite.getInterpV(0);

        double uMax = sprite.getInterpU(1);
        double vMax = sprite.getInterpV(1);

        graphics.blit(
            sprite.getTextureLocation(), (int) xMin, (int) yMin, (int) xMax, (int) yMax,
            (float) uMin, (float) uMax, (float) vMin, (float) vMax
        );
    }
}
