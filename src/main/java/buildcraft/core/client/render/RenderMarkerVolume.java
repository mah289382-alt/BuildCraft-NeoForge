/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.core.client.render;

import java.util.Set;

import com.google.common.collect.ImmutableSet;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.phys.Vec3;


import buildcraft.lib.client.render.laser.LaserData_BC8;
import buildcraft.lib.client.render.laser.LaserData_BC8.LaserType;
import buildcraft.lib.client.render.laser.LaserRenderer_BC8;
import buildcraft.lib.misc.VecUtil;

import buildcraft.core.BCCoreConfig;
import buildcraft.core.client.BuildCraftLaserManager;
import buildcraft.core.marker.VolumeConnection;
import buildcraft.core.tile.TileMarkerVolume;


public class RenderMarkerVolume implements BlockEntityRenderer<TileMarkerVolume, RenderMarkerVolume.MarkerVolumeRenderState> {
    private static final double SCALE = 1 / 16.2; // smaller than normal lasers

    private static final LaserType LASER_TYPE = BuildCraftLaserManager.MARKER_VOLUME_SIGNAL;
    private static final Vec3 VEC_HALF = new Vec3(0.5, 0.5, 0.5);

    @Override
    public MarkerVolumeRenderState createRenderState() {
        return new MarkerVolumeRenderState();
    }

    @Override
    public void extractRenderState(
        TileMarkerVolume marker, MarkerVolumeRenderState state, float partialTicks, Vec3 cameraPosition,
        ModelFeatureRenderer.CrumblingOverlay breakProgress
    ) {
        BlockEntityRenderState.extractBase(marker, state, breakProgress);
        state.showingSignals = marker.isShowingSignals();
        VolumeConnection volume = marker.getCurrentConnection();
        state.takenAxis = volume == null ? ImmutableSet.of() : volume.getConnectedAxis();
    }

    @Override
    public void submit(
        MarkerVolumeRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera
    ) {
        if (!state.showingSignals) {
            return;
        }

        // The static laser path (LaserRenderer_BC8/LaserCompiledList) manages its own camera-relative
        // positioning and render type, so no poseStack/VertexConsumer plumbing is needed here.
        Vec3 start = VecUtil.add(VEC_HALF, state.blockPos);
        for (Direction face : Direction.values()) {
            if (state.takenAxis.contains(face.getAxis())) {
                continue;
            }
            Vec3 end = VecUtil.offset(start, face, BCCoreConfig.markerMaxDistance);
            renderLaser(start, end, face.getAxis());
        }
    }

    private static void renderLaser(Vec3 min, Vec3 max, Axis axis) {
        Direction faceForMin = VecUtil.getFacing(axis, true);
        Direction faceForMax = VecUtil.getFacing(axis, false);
        Vec3 one = offset(min, faceForMin);
        Vec3 two = offset(max, faceForMax);
        LaserData_BC8 data = new LaserData_BC8(LASER_TYPE, one, two, SCALE);
        LaserRenderer_BC8.renderLaserStatic(data);
    }

    private static Vec3 offset(Vec3 vec, Direction face) {
        double by = 1 / 16.0;
        if (face == Direction.DOWN) {
            return vec.add(0, -by, 0);
        } else if (face == Direction.UP) {
            return vec.add(0, by, 0);
        } else if (face == Direction.EAST) {
            return vec.add(by, 0, 0);
        } else if (face == Direction.WEST) {
            return vec.add(-by, 0, 0);
        } else if (face == Direction.SOUTH) {
            return vec.add(0, 0, by);
        } else {// North
            return vec.add(0, 0, -by);
        }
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
    public boolean shouldRender(TileMarkerVolume tile, Vec3 cameraPosition) {
        return true;
    }

    public static class MarkerVolumeRenderState extends BlockEntityRenderState {
        boolean showingSignals;
        Set<Axis> takenAxis = ImmutableSet.of();
    }
}
