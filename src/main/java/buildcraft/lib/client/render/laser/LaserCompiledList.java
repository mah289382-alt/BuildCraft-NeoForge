/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.client.render.laser;

import it.unimi.dsi.fastutil.doubles.DoubleArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;

import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.world.phys.Vec3;


/** Holds a baked, replayable list of laser vertices.
 * <p>
 * <b>Porting note:</b> MC 1.21's core GL profile has no display lists ({@code glNewList}/{@code glCallList}) and no
 * client-state vertex arrays ({@code glVertexPointer}/{@code glColorPointer}), which the original implementation
 * relied on for caching. The modern equivalent of "compile this geometry once, redraw it many times" is to bake the
 * vertex data once (as done here) and replay it into a {@link VertexConsumer} every time {@link #render()} is
 * called - the render pipeline itself batches/caches GPU-side buffers, so there is no need (or way) to manage a raw
 * GL handle by hand any more. */

public class LaserCompiledList {
    private static final RenderType RENDER_TYPE = RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);

    private static final int DOUBLE_STRIDE = 5;
    private static final int INT_STRIDE = 2;
    private final int vertices;
    private final double[] da;
    private final int[] ia;

    private LaserCompiledList(int vertices, double[] da, int[] ia) {
        this.vertices = vertices;
        this.da = da;
        this.ia = ia;
    }

    public void render() {
        // The baked positions are absolute world-space coordinates, but VertexConsumer.addVertex(x, y, z) (the
        // non-pose-aware overload) expects camera-relative coordinates - so the camera offset that used to be
        // applied via GL11.glTranslated before drawing now has to be subtracted per-vertex instead.
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().position();
        MultiBufferSource.BufferSource bufferSource = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer vc = bufferSource.getBuffer(RENDER_TYPE);
        for (int i = 0; i < vertices; i++) {
            float x = (float) (da[DOUBLE_STRIDE * i + 0] - camera.x);
            float y = (float) (da[DOUBLE_STRIDE * i + 1] - camera.y);
            float z = (float) (da[DOUBLE_STRIDE * i + 2] - camera.z);
            float u = (float) da[DOUBLE_STRIDE * i + 3];
            float v = (float) da[DOUBLE_STRIDE * i + 4];

            int c = ia[INT_STRIDE * i + 0];
            int lmap = ia[INT_STRIDE * i + 1];

            vc.addVertex(x, y, z)
                .setColor(c & 0xFF, (c >> 8) & 0xFF, (c >> 16) & 0xFF, (c >> 24) & 0xFF)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setUv2((lmap >> 16) & 0xFFFF, lmap & 0xFFFF)
                .setNormal(0, 1, 0);
        }
        bufferSource.endBatch(RENDER_TYPE);
    }

    public void delete() {
        // The baked-vertex representation used in 1.21 doesn't retain any GPU-side handles to free.
    }

    public static class Builder implements ILaserRenderer, AutoCloseable {
        private final boolean useColour;
        private final DoubleArrayList doubleData = new DoubleArrayList();
        private final IntArrayList intData = new IntArrayList();
        private int vertices = 0;

        public Builder(boolean useNormalColour) {
            this.useColour = useNormalColour;
        }

        @Override
        public void vertex(double x, double y, double z, double u, double v, int lmap, float nx, float ny, float nz,
            float diffuse) {
            doubleData.add(x);
            doubleData.add(y);
            doubleData.add(z);
            doubleData.add(u);
            doubleData.add(v);

            if (useColour) {
                int c = (int) (diffuse * 0xFF);
                intData.add(c | c << 8 | c << 16 | 0xFF << 24);
            } else {
                intData.add(0xFF_FF_FF_FF);
            }
            intData.add(lmap);

            vertices++;
        }

        public LaserCompiledList build() {
            return new LaserCompiledList(vertices, doubleData.toDoubleArray(), intData.toIntArray());
        }

        @Override
        public void close() {
            // No tessellator resources to release in the 1.21 baked-vertex representation.
        }
    }
}
