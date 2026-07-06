/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.misc;

import com.mojang.blaze3d.vertex.Tesselator;

import net.minecraft.client.Minecraft;

public class RenderUtil {

    private static final ThreadLocal<TessellatorQueue> threadLocalTessellators =
        ThreadLocal.withInitial(TessellatorQueue::new);

    /** Takes _RGB (alpha is set to 1). No-op in 1.21 — global GL color state has been removed. */
    public static void setGLColorFromInt(int color) {
        // Global GL color state (GlStateManager.color) no longer exists in 1.21.
        // Callers must switch to per-draw color via PoseStack/ShaderInstance uniforms.
    }

    /** Takes ARGB. No-op in 1.21 — global GL color state has been removed. */
    public static void setGLColorFromIntPlusAlpha(int color) {
        // Global GL color state (GlStateManager.color) no longer exists in 1.21.
        // Callers must switch to per-draw color via PoseStack/ShaderInstance uniforms.
    }

    public static int swapARGBforABGR(int argb) {
        int a = (argb >>> 24) & 255;
        int r = (argb >> 16) & 255;
        int g = (argb >> 8) & 255;
        int b = argb & 255;
        return (a << 24) | (b << 16) | (g << 8) | r;
    }

    /** @return true if this thread is the main minecraft thread. */
    public static boolean isMainRenderThread() {
        return Minecraft.getInstance().isSameThread();
    }

    /** @return The first unused {@link Tesselator} for the current thread. */
    public static AutoTessellator getThreadLocalUnusedTessellator() {
        return threadLocalTessellators.get().nextFreeTessellator();
    }

    static class TessellatorQueue {
        private static final int BUFFER_COUNT = 20;

        final Tesselator[] tessellators = new Tesselator[BUFFER_COUNT];
        final boolean[] tessellatorInUse = new boolean[BUFFER_COUNT];

        AutoTessellator nextFreeTessellator() {
            for (int i = 0; i < tessellators.length; i++) {
                if (tessellatorInUse[i]) continue;
                if (tessellators[i] == null) {
                    tessellators[i] = new Tesselator();
                }
                return new AutoTessellator(this, i);
            }
            throw new Error("Too many tessellators in use simultaneously!");
        }
    }

    public static final class AutoTessellator implements AutoCloseable {
        private final TessellatorQueue queue;
        private final int index;
        public final Tesselator tessellator;

        public AutoTessellator(TessellatorQueue queue, int index) {
            this.queue = queue;
            this.index = index;
            this.tessellator = queue.tessellators[index];
            queue.tessellatorInUse[index] = true;
        }

        @Override
        public void close() {
            queue.tessellatorInUse[index] = false;
        }
    }
}
