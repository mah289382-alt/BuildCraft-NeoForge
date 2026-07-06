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
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlas;


import buildcraft.api.transport.pluggable.IPlugDynamicRenderer;

import buildcraft.lib.client.model.AdvModelCache;
import buildcraft.lib.client.model.MutableQuad;

import buildcraft.silicon.BCSiliconModels;
import buildcraft.silicon.plug.PluggableGate;

/** <b>Porting note:</b> mirrors {@code PipeFlowRendererFluids}'s class javadoc - raw-quad geometry, so the
 * passed {@code poseStack}/{@code submitNodeCollector} are ignored in favour of a {@code
 * MultiBufferSource.BufferSource} pulled from {@code Minecraft.getInstance().renderBuffers()}. {@code
 * BufferBuilder#setTranslation(x, y, z)} -&gt; {@code MutableQuad#translated(x, y, z)}, applied to the
 * already-per-iteration-copied {@code copy} instance (this loop already copied from the cache before mutating,
 * so adding a translate here doesn't risk corrupting cached geometry the way the naive {@code
 * PipeBehaviourRendererStripes} loop would have without its own explicit copy). */

public enum PlugGateRenderer implements IPlugDynamicRenderer<PluggableGate> {
    INSTANCE;

    private static final AdvModelCache cache = new AdvModelCache(BCSiliconModels.GATE_DYNAMIC, PluggableGate.MODEL_VAR_INFO);

    public static void onModelBake() {
        cache.reset();
    }

    @Override
    public void render(PluggableGate gate, double x, double y, double z, float partialTicks, PoseStack poseStack,
        SubmitNodeCollector submitNodeCollector) {
        gate.setClientModelVariables();
        if (gate.clientModelData.hasNoNodes()) {
            gate.clientModelData.setNodes(BCSiliconModels.GATE_DYNAMIC.createTickableNodes());
        }
        gate.clientModelData.refresh();

        MultiBufferSource.BufferSource bufferSource = Minecraft.getInstance().renderBuffers().bufferSource();
        RenderType renderType = RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);
        VertexConsumer vb = bufferSource.getBuffer(renderType);

        MutableQuad copy = new MutableQuad();
        for (MutableQuad q : cache.getCutoutQuads()) {
            copy.copyFrom(q);
            copy.multShade();
            copy.translated(x, y, z);
            copy.render(vb);
        }
        bufferSource.endBatch(renderType);
    }
}
