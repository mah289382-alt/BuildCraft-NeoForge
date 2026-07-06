/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.client.render;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import net.minecraft.world.entity.player.Player;


/** Dispatches "detached renderer elements" - rendering that does not require a specific tile or entity in the world
 * (perhaps held item HUD elements) */

public enum DetachedRenderer {
    INSTANCE;

    public enum RenderMatrixType implements IGlPre, IGLPost {
        FROM_PLAYER(null, null),
        FROM_WORLD_ORIGIN(DetachedRenderer::fromWorldOriginPre, DetachedRenderer::fromWorldOriginPost);

        public final IGlPre pre;
        public final IGLPost post;

        RenderMatrixType(IGlPre pre, IGLPost post) {
            this.pre = pre;
            this.post = post;
        }

        @Override
        public void glPre(Player clientPlayer, float partialTicks) {
            if (pre != null) pre.glPre(clientPlayer, partialTicks);
        }

        @Override
        public void glPost() {
            if (post != null) post.glPost();
        }
    }

    @FunctionalInterface
    public interface IGlPre {
        void glPre(Player clientPlayer, float partialTicks);
    }

    @FunctionalInterface
    public interface IGLPost {
        void glPost();
    }

    @FunctionalInterface
    public interface IDetachedRenderer {
        void render(Player player, float partialTicks);
    }

    private final Map<RenderMatrixType, List<IDetachedRenderer>> renders = new EnumMap<>(RenderMatrixType.class);

    DetachedRenderer() {
        for (RenderMatrixType type : RenderMatrixType.values()) {
            renders.put(type, new ArrayList<>());
        }
    }

    public void addRenderer(RenderMatrixType type, IDetachedRenderer renderer) {
        renders.get(type).add(renderer);
    }

    public void renderWorldLastEvent(Player player, float partialTicks) {
        for (RenderMatrixType type : RenderMatrixType.values()) {
            List<IDetachedRenderer> rendersForType = this.renders.get(type);
            if (rendersForType.isEmpty()) continue;
            type.glPre(player, partialTicks);
            for (IDetachedRenderer render : rendersForType) {
                render.render(player, partialTicks);
            }
            type.glPost();
        }
    }

    /** <b>Porting note:</b> in 1.12 this pushed a GL matrix and translated it to the player's feet position, so that
     * {@code FROM_WORLD_ORIGIN} renderers (which draw using absolute world coordinates) would end up in the right
     * place once GL's then-current matrix (player/camera-relative) was applied on top. MC 1.21 has no GL matrix
     * stack any more, and {@link com.mojang.blaze3d.vertex.VertexConsumer#addVertex(float, float, float)} expects
     * camera-relative coordinates directly - so every {@code FROM_WORLD_ORIGIN} renderer (see
     * {@code RenderArchitectTables}, {@code DebugRenderHelper}, {@code LaserCompiledList}) now subtracts the camera
     * position itself, per-vertex, right before submitting. There is nothing left for this hook to do. */
    public static void fromWorldOriginPre(Player player, float partialTicks) {
        // Intentionally empty - see porting note above.
    }

    public static void fromWorldOriginPost() {
        // Intentionally empty - see porting note above.
    }
}
