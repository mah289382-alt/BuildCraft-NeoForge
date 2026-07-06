/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.client.render.tile;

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


import buildcraft.lib.client.model.MutableQuad;
import buildcraft.lib.engine.TileEngineBase_BC8;


public abstract class RenderEngine_BC8<T extends TileEngineBase_BC8>
    implements BlockEntityRenderer<T, RenderEngine_BC8.EngineRenderState> {
    private static final RenderType RENDER_TYPE = RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);

    @Override
    public EngineRenderState createRenderState() {
        return new EngineRenderState();
    }

    @Override
    public void extractRenderState(
        T engine, EngineRenderState state, float partialTicks, Vec3 cameraPosition,
        ModelFeatureRenderer.CrumblingOverlay breakProgress
    ) {
        BlockEntityRenderState.extractBase(engine, state, breakProgress);
        state.quads = getEngineModel(engine, partialTicks);
    }

    @Override
    public void submit(
        EngineRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera
    ) {
        int lightBlock = (state.lightCoords >> 4) & 15;
        int lightSky = (state.lightCoords >> 20) & 15;

        double ox = state.blockPos.getX() - camera.pos.x;
        double oy = state.blockPos.getY() - camera.pos.y;
        double oz = state.blockPos.getZ() - camera.pos.z;

        MultiBufferSource.BufferSource bufferSource = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer vc = bufferSource.getBuffer(RENDER_TYPE);

        MutableQuad copy = new MutableQuad(0, null);
        for (MutableQuad q : state.quads) {
            copy.copyFrom(q);
            copy.maxLighti(lightBlock, lightSky);
            copy.multShade();
            copy.translated(ox, oy, oz);
            copy.render(vc);
        }

        bufferSource.endBatch(RENDER_TYPE);
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    protected abstract MutableQuad[] getEngineModel(T engine, float partialTicks);

    public static class EngineRenderState extends BlockEntityRenderState {
        MutableQuad[] quads = MutableQuad.EMPTY_ARRAY;
    }
}
