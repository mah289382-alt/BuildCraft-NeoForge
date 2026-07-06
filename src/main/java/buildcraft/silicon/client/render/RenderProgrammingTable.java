/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.silicon.client.render;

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
import net.minecraft.world.phys.Vec3;


import buildcraft.api.core.render.ISprite;

import buildcraft.lib.client.model.MutableVertex;
import buildcraft.lib.client.render.laser.LaserRenderer_BC8;
import buildcraft.lib.client.sprite.SpriteHolderRegistry;

import buildcraft.silicon.tile.TileProgrammingTable_Neptune;

/** <b>Porting note:</b> {@code FastTESR<T>} is gone - rewritten onto the modern {@code BlockEntityRenderer<T, S>}
 * render-state-extraction/{@code submit} split, mirroring the already-ported {@code RenderMiningWell}/
 * {@code RenderLaser}. {@code Minecraft#getTextureMapBlocks().registerSprite(...)} (1.12's "stitch this sprite
 * into the block atlas on demand if it isn't already there" call) has no modern equivalent - sprites must
 * already be registered via the {@code SpriteSource} system - so this uses the same established
 * {@link SpriteHolderRegistry#getHolder(String)} lookup already used by {@code RenderMiningWell}/{@code
 * RenderHeatExchange} instead. {@link ISprite}'s U/V coordinates are 0-1 normalised (unlike vanilla's
 * {@code TextureAtlasSprite}, which is 0-16), so the original pixel-space {@code getInterpolatedU(4)}/
 * {@code getInterpolatedU(12)} calls become {@code getInterpU(4.0 / 16)}/{@code getInterpU(12.0 / 16)}.
 * {@code World#getCombinedLight(pos, 0)} (1.12's packed sky/block lightmap accessor) -&gt; the already-ported
 * {@code LaserRenderer_BC8#computeLightmap}, which returns the same packed format {@code MutableVertex#lighti
 * (int)} expects directly. */

public class RenderProgrammingTable
    implements BlockEntityRenderer<TileProgrammingTable_Neptune, RenderProgrammingTable.ProgrammingTableRenderState> {
    private static final double MIN = 4.0 / 16;
    private static final double MAX = 12.0 / 16;
    private static final double Y = 9.0 / 16;

    @Override
    public ProgrammingTableRenderState createRenderState() {
        return new ProgrammingTableRenderState();
    }

    @Override
    public void extractRenderState(
        TileProgrammingTable_Neptune tile, ProgrammingTableRenderState state, float partialTicks,
        Vec3 cameraPosition, ModelFeatureRenderer.CrumblingOverlay breakProgress
    ) {
        BlockEntityRenderState.extractBase(tile, state, breakProgress);
        state.combinedLight = LaserRenderer_BC8.computeLightmap(
            state.blockPos.getX() + 0.5, state.blockPos.getY() + Y, state.blockPos.getZ() + 0.5, 0
        );
    }

    @Override
    public void submit(
        ProgrammingTableRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector,
        CameraRenderState camera
    ) {
        ISprite sprite = SpriteHolderRegistry.getHolder("minecraft:blocks/glass_white");

        double ox = state.blockPos.getX() - camera.pos.x;
        double oy = state.blockPos.getY() - camera.pos.y;
        double oz = state.blockPos.getZ() - camera.pos.z;

        RenderType renderType = RenderTypes.entityTranslucent(sprite.getTextureLocation());
        MultiBufferSource.BufferSource bufferSource = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer vc = bufferSource.getBuffer(renderType);

        MutableVertex vertex = new MutableVertex();
        vertex.colouri(-1);
        vertex.lighti(state.combinedLight);

        vertex.positiond(ox + MIN, oy + Y, oz + MIN)
            .texf((float) sprite.getInterpU(MIN), (float) sprite.getInterpV(MIN)).render(vc);
        vertex.positiond(ox + MAX, oy + Y, oz + MIN)
            .texf((float) sprite.getInterpU(MAX), (float) sprite.getInterpV(MIN)).render(vc);
        vertex.positiond(ox + MAX, oy + Y, oz + MAX)
            .texf((float) sprite.getInterpU(MAX), (float) sprite.getInterpV(MAX)).render(vc);
        vertex.positiond(ox + MIN, oy + Y, oz + MAX)
            .texf((float) sprite.getInterpU(MIN), (float) sprite.getInterpV(MAX)).render(vc);

        bufferSource.endBatch(renderType);
    }

    public static class ProgrammingTableRenderState extends BlockEntityRenderState {
        int combinedLight;
    }
}
