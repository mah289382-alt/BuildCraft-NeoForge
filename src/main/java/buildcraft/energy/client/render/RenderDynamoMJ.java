/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.energy.client.render;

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

import buildcraft.energy.BCEnergyModels;
import buildcraft.energy.tile.TileDynamoMJ;

/** <b>Porting note:</b> {@code net.minecraftforge.client.model.animation.FastTESR} was removed entirely (no
 * "fast"/separate render path exists any more); this mirrors {@code buildcraft.lib.client.render.tile.
 * RenderEngine_BC8} (the already-ported sibling renderer for engines, which renders the exact same kind of
 * {@code MutableQuad[]} model) - extract once per frame into a render state, then submit via a {@code
 * VertexConsumer} obtained from the shared {@code MultiBufferSource.BufferSource}, instead of the old direct
 * {@code BufferBuilder} + manual {@code setTranslation(x, y, z)} camera offset. */

public class RenderDynamoMJ implements BlockEntityRenderer<TileDynamoMJ, RenderDynamoMJ.DynamoRenderState> {
    public static final RenderDynamoMJ INSTANCE = new RenderDynamoMJ();

    private static final RenderType RENDER_TYPE = RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);

    @Override
    public DynamoRenderState createRenderState() {
        return new DynamoRenderState();
    }

    @Override
    public void extractRenderState(
        TileDynamoMJ engine, DynamoRenderState state, float partialTicks, Vec3 cameraPosition,
        ModelFeatureRenderer.CrumblingOverlay breakProgress
    ) {
        BlockEntityRenderState.extractBase(engine, state, breakProgress);
        state.quads = BCEnergyModels.getMjDynamoQuads(engine, partialTicks);
    }

    @Override
    public void submit(
        DynamoRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera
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

    // Porting note: shouldRenderOffScreen() alone doesn't bypass BlockEntityRenderer's default
    // shouldRender(T, Vec3) distance check (64 blocks from the block entity's own position) - large
    // structures rendered far from their own block (e.g. a quarry frame/laser) would silently stop
    // rendering once the camera passed that radius, even with shouldRenderOffScreen() true.
    @Override
    public boolean shouldRender(TileDynamoMJ tile, Vec3 cameraPosition) {
        return true;
    }

    public static class DynamoRenderState extends BlockEntityRenderState {
        MutableQuad[] quads = MutableQuad.EMPTY_ARRAY;
    }
}
