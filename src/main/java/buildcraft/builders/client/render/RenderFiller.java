/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.builders.client.render;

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
import net.minecraft.world.phys.Vec3;


import buildcraft.lib.client.render.laser.LaserBoxRenderer;
import buildcraft.lib.misc.data.Box;

import buildcraft.builders.snapshot.SnapshotBuilder;
import buildcraft.builders.tile.TileFiller;
import buildcraft.core.client.BuildCraftLaserManager;


public class RenderFiller implements BlockEntityRenderer<TileFiller, RenderFiller.FillerRenderState> {
    private static final RenderType RENDER_TYPE = RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);

    @Override
    public FillerRenderState createRenderState() {
        return new FillerRenderState();
    }

    @Override
    public void extractRenderState(
        TileFiller tile, FillerRenderState state, float partialTicks, Vec3 cameraPosition,
        ModelFeatureRenderer.CrumblingOverlay breakProgress
    ) {
        BlockEntityRenderState.extractBase(tile, state, breakProgress);
        state.builder = tile.getBuilder();
        state.markerBox = tile.markerBox;
        state.box = tile.box;
        state.partialTicks = partialTicks;
    }

    @Override
    public void submit(
        FillerRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera
    ) {
        MultiBufferSource.BufferSource bufferSource = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer vc = bufferSource.getBuffer(RENDER_TYPE);

        if (state.builder != null) {
            RenderSnapshotBuilder.render(
                state.builder, state.blockPos, state.partialTicks, poseStack, submitNodeCollector, vc
            );
        }

        if (state.markerBox) {
            LaserBoxRenderer.renderLaserBoxDynamic(state.box, BuildCraftLaserManager.STRIPES_WRITE, vc, true);
        }

        bufferSource.endBatch(RENDER_TYPE);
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
    public boolean shouldRender(TileFiller tile, Vec3 cameraPosition) {
        return true;
    }

    public static class FillerRenderState extends BlockEntityRenderState {
        SnapshotBuilder<?> builder;
        boolean markerBox;
        Box box;
        float partialTicks;
    }
}
