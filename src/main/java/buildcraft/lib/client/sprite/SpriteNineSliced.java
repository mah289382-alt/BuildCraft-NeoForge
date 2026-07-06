/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.client.sprite;

import net.minecraft.client.gui.GuiGraphicsExtractor;


import buildcraft.api.core.render.ISprite;

import buildcraft.lib.gui.pos.IGuiArea;

/** Defines and draws a 9-sliced sprite. */

public class SpriteNineSliced {
    public final ISprite sprite;
    public final double xMin, yMin, xMax, yMax;
    public final double xScale, yScale;

    public SpriteNineSliced(ISprite sprite, int xMin, int yMin, int xMax, int yMax, int textureSize) {
        this(sprite, xMin, yMin, xMax, yMax, textureSize, textureSize);
    }

    public SpriteNineSliced(ISprite sprite, int xMin, int yMin, int xMax, int yMax, int xScale, int yScale) {
        this.sprite = sprite;
        this.xMin = xMin / (double) xScale;
        this.yMin = yMin / (double) yScale;
        this.xMax = xMax / (double) xScale;
        this.yMax = yMax / (double) yScale;
        this.xScale = xScale;
        this.yScale = yScale;
    }

    public SpriteNineSliced(ISprite sprite, double xMin, double yMin, double xMax, double yMax, double scale) {
        this(sprite, xMin, yMin, xMax, yMax, scale, scale);
    }

    public SpriteNineSliced(ISprite sprite, double xMin, double yMin, double xMax, double yMax, double xScale,
        double yScale) {
        this.sprite = sprite;
        this.xMin = xMin;
        this.yMin = yMin;
        this.xMax = xMax;
        this.yMax = yMax;
        this.xScale = xScale;
        this.yScale = yScale;
    }

    public void draw(GuiGraphicsExtractor graphics, IGuiArea element) {
        draw(graphics, element.getX(), element.getY(), element.getWidth(), element.getHeight());
    }

    /** <b>Porting note:</b> the old version of this took an implicit GL colour-tint from whatever
     * {@code GlStateManager.color(...)} the caller had set beforehand - {@link GuiGraphicsExtractor}'s
     * {@code blit(Identifier, ...)} overload that accepts raw 0-1 U/V fractions (which is what {@link
     * net.minecraft.resources.Identifier}-based, atlas-coordinate-agnostic {@link ISprite}s need) has no colour
     * parameter; only the pixel-offset/atlas-sprite blit overloads do. There is no way to tint this without
     * dropping down to a custom {@code RenderPipeline}, so the tint is no longer applied - a minor cosmetic
     * simplification (see {@code Ledger_Neptune}, the only caller that used to tint this). */
    public void draw(GuiGraphicsExtractor graphics, double x, double y, double width, double height) {
        double sx = xScale;
        double sy = yScale;
        double[] xa = { 0, xMin * sx, width + (xMax - 1) * sx, width };
        double[] ya = { 0, yMin * sy, height + (yMax - 1) * sy, height };

        double[] ua = { 0, xMin, xMax, 1 };
        double[] va = { 0, yMin, yMax, 1 };

        for (int xi = 0; xi < 3; xi++) {
            for (int yi = 0; yi < 3; yi++) {
                quad(graphics, x, y, xa, ya, ua, va, xi, yi);
            }
        }
    }

    private void quad(
        GuiGraphicsExtractor graphics, double offX, double offY, double[] x, double[] y, double[] u, double[] v,
        int xIndex, int yIndex
    ) {
        int xIB = xIndex + 1;
        int yIB = yIndex + 1;

        double x0 = offX + x[xIndex];
        double y0 = offY + y[yIndex];
        double x1 = offX + x[xIB];
        double y1 = offY + y[yIB];

        float u0 = (float) sprite.getInterpU(u[xIndex]);
        float u1 = (float) sprite.getInterpU(u[xIB]);
        float v0 = (float) sprite.getInterpV(v[yIndex]);
        float v1 = (float) sprite.getInterpV(v[yIB]);

        graphics.blit(sprite.getTextureLocation(), (int) x0, (int) y0, (int) x1, (int) y1, u0, u1, v0, v1);
    }
}
