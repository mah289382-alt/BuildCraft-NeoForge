/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.builders.client.render;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;


import buildcraft.lib.client.model.ModelUtil;
import buildcraft.lib.client.render.DetachedRenderer;

import buildcraft.builders.client.ClientArchitectTables;

// Stencil buffer removed in MC 1.21 — scan overlay is drawn without masking.

public enum RenderArchitectTables implements DetachedRenderer.IDetachedRenderer {
    INSTANCE;

    private static final Identifier SCAN_TEXTURE =
        Identifier.fromNamespaceAndPath("buildcraftbuilders", "textures/blocks/scan.png");

    @Override
    public void render(Player player, float partialTicks) {
        List<AABB> boxes = new ArrayList<>(ClientArchitectTables.BOXES.keySet());
        boxes.sort(
            Comparator.<AABB>comparingDouble(bb ->
                bb.getCenter().distanceTo(player.position())
            ).reversed()
        );
        List<BlockPos> poses = new ArrayList<>(ClientArchitectTables.SCANNED_BLOCKS.keySet());
        poses.sort(
            Comparator.<BlockPos>comparingDouble(pos ->
                new Vec3(pos.getX(), pos.getY(), pos.getZ()).distanceTo(player.position())
            ).reversed()
        );

        // vc.addVertex(x, y, z) (the non-pose-aware overload) expects camera-relative coordinates, not absolute
        // world coordinates - this used to be handled by a GL11.glTranslated camera offset applied by the caller.
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().position();

        RenderType renderType = RenderTypes.entityTranslucent(SCAN_TEXTURE);
        MultiBufferSource.BufferSource bufferSource = Minecraft.getInstance().renderBuffers().bufferSource();

        for (AABB bb : boxes) {
            GlStateManager._disableDepthTest();
            GlStateManager._enableBlend();
            GlStateManager._blendFuncSeparate(
                GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA,
                GL11.GL_ONE, GL11.GL_ZERO
            );

            VertexConsumer buffer = bufferSource.getBuffer(renderType);
            for (BlockPos pos : poses) {
                if (!bb.intersects(new AABB(pos))) {
                    continue;
                }
                for (Direction face : Direction.values()) {
                    ModelUtil.createFace(
                        face,
                        new Vector3f(pos.getX() + 0.5F, pos.getY() + 0.5F, pos.getZ() + 0.5F),
                        new Vector3f(0.5F, 0.5F, 0.5F),
                        new ModelUtil.UvFaceData(0, 0, 1, 1)
                    )
                        .translated(-camera.x, -camera.y, -camera.z)
                        .lighti(15, 15)
                        .colouri(
                            255,
                            255,
                            255,
                            ClientArchitectTables.SCANNED_BLOCKS.get(pos)
                                * 50
                                / ClientArchitectTables.START_SCANNED_BLOCK_VALUE
                        )
                        .render(buffer);
                }
            }

            bufferSource.endBatch(renderType);
            GlStateManager._disableBlend();
            GlStateManager._enableDepthTest();
        }
    }
}
