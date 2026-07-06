/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.client.sprite;

import java.util.concurrent.atomic.AtomicLong;

import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** A mutable, CPU-side-painted texture (BuildCraft draws into it pixel-by-pixel, e.g. baked AWT font glyphs or the
 * zone planner minimap), uploaded to the GPU on demand.
 *
 * <p><b>Porting note:</b> 1.12's raw GL texture handle ({@code getGlTextureId}/{@code deleteGlTexture}) and the
 * immediate-mode {@code Tesselator}/{@code BufferBuilder}/{@code GlStateManager} draw helper are both gone -
 * modern rendering only draws textures through a {@code RenderType}+{@code VertexConsumer} (3D) or a
 * {@code GuiGraphicsExtractor} (2D), and which one applies is entirely up to the caller (this class has callers
 * doing both - {@code GuideFont} draws to the screen, {@code RenderZonePlanner} draws a quad in the world). So
 * instead of a single {@code draw(...)} method, this class now just exposes the registered {@link #getLocation()}
 * {@link Identifier} that either kind of caller can bind to, plus {@link #getMaxU()}/{@link #getMaxV()} for UV
 * math against the power-of-two backing image. */
public class DynamicTextureBC implements AutoCloseable {
    private static final AtomicLong NEXT_ID = new AtomicLong();

    public final int width, height;
    private final int widthPow2, heightPow2;

    private final NativeImage image;
    private final DynamicTexture texture;
    private final Identifier location;

    public DynamicTextureBC(int iWidth, int iHeight) {
        width = iWidth;
        height = iHeight;
        widthPow2 = Mth.smallestEncompassingPowerOfTwo(iWidth);
        heightPow2 = Mth.smallestEncompassingPowerOfTwo(iHeight);
        image = new NativeImage(widthPow2, heightPow2, true);
        String label = "buildcraft_dynamic_" + NEXT_ID.getAndIncrement();
        texture = new DynamicTexture(() -> label, image);
        location = Identifier.fromNamespaceAndPath("buildcraft", "dynamic/" + label);
        Minecraft.getInstance().getTextureManager().register(location, texture);
    }

    public void setColord(int x, int y, double r, double g, double b, double a) {
        int a2 = (int) (a * 255.0F);
        int r2 = (int) (r * 255.0F);
        int g2 = (int) (g * 255.0F);
        int b2 = (int) (b * 255.0F);
        setColor(x, y, a2 << 24 | r2 << 16 | g2 << 8 | b2);
    }

    public void setColori(int x, int y, int r, int g, int b, int a) {
        setColor(x, y, (a & 255) << 24 | (r & 255) << 16 | (g & 255) << 8 | (b & 255));
    }

    public void setColor(int x, int y, int color, float alpha) {
        int a = (int) (alpha * 255.0F);

        setColor(x, y, a << 24 | (color & 0xFF_FF_FF));
    }

    public void setColor(int x, int y, int color) {
        image.setPixel(x, y, color);
    }

    public void updateTexture() {
        texture.upload();
    }

    /** The location this texture is registered under. Bind via a {@code RenderType} (for 3D world rendering) or
     * pass to {@code GuiGraphicsExtractor#blit} (for 2D screen rendering) - which one is correct depends on the
     * caller. */
    public Identifier getLocation() {
        return location;
    }

    public float getMaxU() {
        return width / (float) widthPow2;
    }

    public float getMaxV() {
        return height / (float) heightPow2;
    }

    @Override
    public void close() {
        Minecraft.getInstance().getTextureManager().release(location);
        texture.close();
    }
}
