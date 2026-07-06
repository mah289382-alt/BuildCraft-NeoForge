/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.builders.client.render;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;


import buildcraft.lib.client.render.laser.LaserBoxRenderer;
import buildcraft.lib.misc.data.Box;

import buildcraft.builders.tile.TileArchitectTable;
import buildcraft.core.client.BuildCraftLaserManager;


public class RenderArchitectTable implements BlockEntityRenderer<TileArchitectTable, RenderArchitectTable.ArchitectTableRenderState> {

    @Override
    public ArchitectTableRenderState createRenderState() {
        return new ArchitectTableRenderState();
    }

    @Override
    public void extractRenderState(
        TileArchitectTable tile, ArchitectTableRenderState state, float partialTicks, Vec3 cameraPosition,
        ModelFeatureRenderer.CrumblingOverlay breakProgress
    ) {
        BlockEntityRenderState.extractBase(tile, state, breakProgress);
        state.markerBox = tile.markerBox;
        state.box = tile.box;
    }

    @Override
    public void submit(
        ArchitectTableRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector,
        CameraRenderState camera
    ) {
        if (!state.markerBox) {
            return;
        }
        // The static laser path (see LaserRenderer_BC8/LaserCompiledList) manages its own camera-relative
        // positioning and render type, so no poseStack/VertexConsumer plumbing is needed here.
        LaserBoxRenderer.renderLaserBoxStatic(state.box, BuildCraftLaserManager.STRIPES_READ, true);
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
    public boolean shouldRender(TileArchitectTable tile, Vec3 cameraPosition) {
        return true;
    }

    public static class ArchitectTableRenderState extends BlockEntityRenderState {
        boolean markerBox;
        Box box;
    }
}
