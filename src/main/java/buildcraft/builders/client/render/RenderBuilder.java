/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.builders.client.render;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;


import buildcraft.lib.client.render.laser.LaserBoxRenderer;
import buildcraft.lib.client.render.laser.LaserData_BC8;
import buildcraft.lib.client.render.laser.LaserRenderer_BC8;
import buildcraft.lib.misc.VecUtil;
import buildcraft.lib.misc.data.Box;

import buildcraft.builders.snapshot.SnapshotBuilder;
import buildcraft.builders.tile.TileBuilder;
import buildcraft.core.client.BuildCraftLaserManager;


public class RenderBuilder implements BlockEntityRenderer<TileBuilder, RenderBuilder.BuilderRenderState> {
    private static final double OFFSET = 0.1;
    private static final RenderType RENDER_TYPE = RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);

    @Override
    public BuilderRenderState createRenderState() {
        return new BuilderRenderState();
    }

    @Override
    public void extractRenderState(
        TileBuilder tile, BuilderRenderState state, float partialTicks, Vec3 cameraPosition,
        ModelFeatureRenderer.CrumblingOverlay breakProgress
    ) {
        BlockEntityRenderState.extractBase(tile, state, breakProgress);
        state.box = tile.getBox();
        state.path = tile.path;
        state.builder = tile.getBuilder();
        state.partialTicks = partialTicks;
    }

    @Override
    public void submit(
        BuilderRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera
    ) {
        MultiBufferSource.BufferSource bufferSource = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer vc = bufferSource.getBuffer(RENDER_TYPE);

        LaserBoxRenderer.renderLaserBoxDynamic(state.box, BuildCraftLaserManager.STRIPES_WRITE, vc, true);

        List<BlockPos> path = state.path;
        if (path != null) {
            BlockPos last = null;
            for (BlockPos p : path) {
                if (last != null) {
                    Vec3 from = new Vec3(last).add(VecUtil.VEC_HALF);
                    Vec3 to = new Vec3(p).add(VecUtil.VEC_HALF);
                    Vec3 one = offset(from, to);
                    Vec3 two = offset(to, from);
                    LaserData_BC8 data =
                        new LaserData_BC8(BuildCraftLaserManager.STRIPES_WRITE_DIRECTION, one, two, 1 / 16.1);
                    LaserRenderer_BC8.renderLaserDynamic(data, vc);
                }
                last = p;
            }
        }

        if (state.builder != null) {
            RenderSnapshotBuilder.render(
                state.builder, state.blockPos, state.partialTicks, poseStack, submitNodeCollector, vc
            );
        }

        bufferSource.endBatch(RENDER_TYPE);
    }

    private static Vec3 offset(Vec3 from, Vec3 to) {
        Vec3 dir = to.subtract(from).normalize();
        return from.add(VecUtil.scale(dir, OFFSET));
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    // Porting note: shouldRenderOffScreen() alone doesn't bypass BlockEntityRenderer's default
    // shouldRender(T, Vec3) distance check (64 blocks from the block entity's own position) - large
    // structures rendered far from their own block (e.g. a quarry frame/laser) would silently stop
    // rendering once the camera passed that radius, even with shouldRenderOffScreen() true.
    @Override
    public boolean shouldRender(TileBuilder tile, Vec3 cameraPosition) {
        return true;
    }

    public static class BuilderRenderState extends BlockEntityRenderState {
        Box box;
        List<BlockPos> path;
        SnapshotBuilder<?> builder;
        float partialTicks;
    }
}
