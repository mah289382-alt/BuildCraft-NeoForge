/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.transport.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;


import buildcraft.api.transport.pipe.IPipeBehaviourRenderer;

import buildcraft.lib.client.model.MutableQuad;
import buildcraft.lib.client.render.laser.LaserRenderer_BC8;

import buildcraft.transport.BCTransportModels;
import buildcraft.transport.pipe.behaviour.PipeBehaviourStripes;

/** <b>Porting note:</b> mirrors {@code PipeFlowRendererFluids}'s class javadoc - raw-quad geometry, so the
 * passed {@code poseStack}/{@code submitNodeCollector} are ignored in favour of a {@code
 * MultiBufferSource.BufferSource} pulled from {@code Minecraft.getInstance().renderBuffers()}. {@code
 * BufferBuilder#setTranslation(x, y, z)} -&gt; {@code MutableQuad#translated(x, y, z)} per quad. */

public enum PipeBehaviourRendererStripes implements IPipeBehaviourRenderer<PipeBehaviourStripes> {
    INSTANCE;

    @Override
    public void render(PipeBehaviourStripes stripes, double x, double y, double z, float partialTicks,
        PoseStack poseStack, SubmitNodeCollector submitNodeCollector) {
        Direction dir = stripes.direction;
        if (dir == null) return;
        MutableQuad[] quads = BCTransportModels.getStripesDynQuads(dir);

        MultiBufferSource.BufferSource bufferSource = Minecraft.getInstance().renderBuffers().bufferSource();
        RenderType renderType = RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);
        VertexConsumer buffer = bufferSource.getBuffer(renderType);

        BlockPos pos = stripes.pipe.getHolder().getPipePos();
        int light = LaserRenderer_BC8.computeLightmap(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 0);
        for (MutableQuad q : quads) {
            MutableQuad copy = new MutableQuad(q);
            copy.multShade();
            copy.lighti(light);
            copy.translated(x, y, z);
            copy.render(buffer);
        }
        bufferSource.endBatch(renderType);
    }
}
