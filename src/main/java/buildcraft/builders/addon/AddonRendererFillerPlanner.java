/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.builders.addon;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.util.profiling.Profiler;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import buildcraft.core.marker.volume.IFastAddonRenderer;

public class AddonRendererFillerPlanner implements IFastAddonRenderer<AddonFillerPlanner> {
    @Override
    @SuppressWarnings("resource")
    public void renderAddonFast(AddonFillerPlanner addon, Player player, float partialTicks, VertexConsumer vb) {
        if (addon.buildingInfo == null) {
            return;
        }
        Profiler.get().push("filler_planner");

        Profiler.get().push("iter");
        List<BlockPos> list = StreamSupport.stream(
            BlockPos.betweenClosed(addon.buildingInfo.box.min(), addon.buildingInfo.box.max()).spliterator(),
            false
        )
            .filter(blockPos ->
                addon.buildingInfo.getSnapshot().data.get(
                    addon.buildingInfo.getSnapshot().posToIndex(
                        addon.buildingInfo.fromWorld(blockPos)
                    )
                )
            )
            .filter(blockPos -> player.level().getBlockState(blockPos).isAir())
            .map(BlockPos::immutable)
            .collect(Collectors.toCollection(ArrayList::new));
        Profiler.get().pop();

        Profiler.get().push("sort");
        Vec3 eye = player.position();
        list.sort(Comparator.<BlockPos>comparingDouble(p -> eye.distanceToSqr(new Vec3(p))).reversed());
        Profiler.get().pop();

        // UV coords: using 0,0 since the render type provides a white/solid texture
        float u = 0f, v = 0f;

        Profiler.get().push("render");
        for (BlockPos p : list) {
            AABB bb = new AABB(p).inflate(-0.1);

            // North face
            vb.addVertex((float) bb.minX, (float) bb.maxY, (float) bb.minZ).setColor(204, 204, 204, 127).setUv(u, v).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setUv2(240, 0).setNormal(0, 1, 0);
            vb.addVertex((float) bb.maxX, (float) bb.maxY, (float) bb.minZ).setColor(204, 204, 204, 127).setUv(u, v).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setUv2(240, 0).setNormal(0, 1, 0);
            vb.addVertex((float) bb.maxX, (float) bb.minY, (float) bb.minZ).setColor(204, 204, 204, 127).setUv(u, v).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setUv2(240, 0).setNormal(0, 1, 0);
            vb.addVertex((float) bb.minX, (float) bb.minY, (float) bb.minZ).setColor(204, 204, 204, 127).setUv(u, v).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setUv2(240, 0).setNormal(0, 1, 0);

            // South face
            vb.addVertex((float) bb.minX, (float) bb.minY, (float) bb.maxZ).setColor(204, 204, 204, 127).setUv(u, v).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setUv2(240, 0).setNormal(0, 1, 0);
            vb.addVertex((float) bb.maxX, (float) bb.minY, (float) bb.maxZ).setColor(204, 204, 204, 127).setUv(u, v).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setUv2(240, 0).setNormal(0, 1, 0);
            vb.addVertex((float) bb.maxX, (float) bb.maxY, (float) bb.maxZ).setColor(204, 204, 204, 127).setUv(u, v).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setUv2(240, 0).setNormal(0, 1, 0);
            vb.addVertex((float) bb.minX, (float) bb.maxY, (float) bb.maxZ).setColor(204, 204, 204, 127).setUv(u, v).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setUv2(240, 0).setNormal(0, 1, 0);

            // Bottom face
            vb.addVertex((float) bb.minX, (float) bb.minY, (float) bb.minZ).setColor(127, 127, 127, 127).setUv(u, v).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setUv2(240, 0).setNormal(0, 1, 0);
            vb.addVertex((float) bb.maxX, (float) bb.minY, (float) bb.minZ).setColor(127, 127, 127, 127).setUv(u, v).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setUv2(240, 0).setNormal(0, 1, 0);
            vb.addVertex((float) bb.maxX, (float) bb.minY, (float) bb.maxZ).setColor(127, 127, 127, 127).setUv(u, v).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setUv2(240, 0).setNormal(0, 1, 0);
            vb.addVertex((float) bb.minX, (float) bb.minY, (float) bb.maxZ).setColor(127, 127, 127, 127).setUv(u, v).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setUv2(240, 0).setNormal(0, 1, 0);

            // Top face
            vb.addVertex((float) bb.minX, (float) bb.maxY, (float) bb.maxZ).setColor(255, 255, 255, 127).setUv(u, v).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setUv2(240, 0).setNormal(0, 1, 0);
            vb.addVertex((float) bb.maxX, (float) bb.maxY, (float) bb.maxZ).setColor(255, 255, 255, 127).setUv(u, v).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setUv2(240, 0).setNormal(0, 1, 0);
            vb.addVertex((float) bb.maxX, (float) bb.maxY, (float) bb.minZ).setColor(255, 255, 255, 127).setUv(u, v).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setUv2(240, 0).setNormal(0, 1, 0);
            vb.addVertex((float) bb.minX, (float) bb.maxY, (float) bb.minZ).setColor(255, 255, 255, 127).setUv(u, v).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setUv2(240, 0).setNormal(0, 1, 0);

            // West face
            vb.addVertex((float) bb.minX, (float) bb.minY, (float) bb.maxZ).setColor(153, 153, 153, 127).setUv(u, v).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setUv2(240, 0).setNormal(0, 1, 0);
            vb.addVertex((float) bb.minX, (float) bb.maxY, (float) bb.maxZ).setColor(153, 153, 153, 127).setUv(u, v).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setUv2(240, 0).setNormal(0, 1, 0);
            vb.addVertex((float) bb.minX, (float) bb.maxY, (float) bb.minZ).setColor(153, 153, 153, 127).setUv(u, v).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setUv2(240, 0).setNormal(0, 1, 0);
            vb.addVertex((float) bb.minX, (float) bb.minY, (float) bb.minZ).setColor(153, 153, 153, 127).setUv(u, v).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setUv2(240, 0).setNormal(0, 1, 0);

            // East face
            vb.addVertex((float) bb.maxX, (float) bb.minY, (float) bb.minZ).setColor(153, 153, 153, 127).setUv(u, v).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setUv2(240, 0).setNormal(0, 1, 0);
            vb.addVertex((float) bb.maxX, (float) bb.maxY, (float) bb.minZ).setColor(153, 153, 153, 127).setUv(u, v).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setUv2(240, 0).setNormal(0, 1, 0);
            vb.addVertex((float) bb.maxX, (float) bb.maxY, (float) bb.maxZ).setColor(153, 153, 153, 127).setUv(u, v).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setUv2(240, 0).setNormal(0, 1, 0);
            vb.addVertex((float) bb.maxX, (float) bb.minY, (float) bb.maxZ).setColor(153, 153, 153, 127).setUv(u, v).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setUv2(240, 0).setNormal(0, 1, 0);
        }
        Profiler.get().pop();

        Profiler.get().pop();
    }
}
