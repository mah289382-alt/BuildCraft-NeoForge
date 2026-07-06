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
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;



public class LaserCompiledBuffer {
    private static final int DOUBLE_STRIDE = 5;
    private static final int INT_STRIDE = 2;
    private final int vertices;
    private final double[] da;
    private final int[] ia;

    public LaserCompiledBuffer(int vertices, double[] da, int[] ia) {
        this.vertices = vertices;
        this.da = da;
        this.ia = ia;
    }

    public void render(VertexConsumer vc) {
        // The baked positions are absolute world-space coordinates (LaserData_BC8 start/end are absolute), but
        // VertexConsumer.addVertex(x, y, z) (the non-pose-aware overload) expects camera-relative coordinates.
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().position();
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
    }

    public static class Builder implements ILaserRenderer {
        private final boolean useNormalColour;
        private final DoubleArrayList doubleData = new DoubleArrayList();
        private final IntArrayList intData = new IntArrayList();
        private int vertices = 0;

        public Builder(boolean useNormalColour) {
            this.useNormalColour = useNormalColour;
        }

        @Override
        public void vertex(double x, double y, double z, double u, double v, int lmap, float nx, float ny, float nz, float diffuse) {
            // POSITION_3F
            doubleData.add(x);
            doubleData.add(y);
            doubleData.add(z);

            // COLOR_4UB
            if (useNormalColour) {
                int c = (int) (diffuse * 0xFF);
                intData.add(c | c << 8 | c << 16 | 0xFF << 24);
            } else {
                intData.add(0xFF_FF_FF_FF);
            }

            // TEX_2F
            doubleData.add(u);
            doubleData.add(v);

            // TEX_2S
            intData.add(lmap);

            vertices++;
        }

        public LaserCompiledBuffer build() {
            return new LaserCompiledBuffer(vertices, doubleData.toDoubleArray(), intData.toIntArray());
        }
    }
}
