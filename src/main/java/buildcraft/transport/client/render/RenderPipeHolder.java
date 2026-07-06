/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.transport.client.render;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.profiling.Profiler;
import net.minecraft.world.phys.Vec3;

import com.mojang.blaze3d.vertex.PoseStack;


import buildcraft.api.transport.pipe.IPipeBehaviourRenderer;
import buildcraft.api.transport.pipe.IPipeFlowRenderer;
import buildcraft.api.transport.pipe.PipeBehaviour;
import buildcraft.api.transport.pipe.PipeFlow;
import buildcraft.api.transport.pluggable.IPlugDynamicRenderer;
import buildcraft.api.transport.pluggable.PipePluggable;

import buildcraft.transport.client.PipeRegistryClient;
import buildcraft.transport.pipe.Pipe;
import buildcraft.transport.tile.TilePipeHolder;

/** <b>Porting note:</b> {@code FastTESR<T>} is gone - rewritten onto the modern {@code BlockEntityRenderer<T, S>}
 * render-state-extraction/{@code submit} split, mirroring the already-ported {@code RenderLaser}/{@code
 * RenderMiningWell}. {@code renderTileEntityFast(..., BufferBuilder buffer)}'s single shared immediate-mode
 * buffer is gone - {@code submit}'s own {@code poseStack}/{@code submitNodeCollector} are threaded straight
 * through to every dispatched-to renderer ({@link PipeWireRenderer}, {@code IPlugDynamicRenderer}, {@code
 * IPipeFlowRenderer}, {@code IPipeBehaviourRenderer} - all updated in lockstep, see {@link IPipeFlowRenderer}'s
 * class javadoc for why both are needed instead of just a {@code VertexConsumer}), each of which independently
 * decides whether it needs the real submit-node collector (item-stack content) or can just pull its own
 * {@code MultiBufferSource.BufferSource} for raw-quad geometry (everything else). {@code
 * bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE)} is dropped entirely - texture binding is implicit in each
 * {@code RenderType} chosen by the dispatched renderers now, not a manual GL call made once up front.
 * {@code x}/{@code y}/{@code z} (tile-relative-via-{@code BufferBuilder#setTranslation}) -&gt; camera-relative
 * {@code ox}/{@code oy}/{@code oz}, computed the same way as {@code RenderMiningWell}'s {@code submit}. */

public class RenderPipeHolder implements BlockEntityRenderer<TilePipeHolder, RenderPipeHolder.PipeHolderRenderState> {
    @Override
    public PipeHolderRenderState createRenderState() {
        return new PipeHolderRenderState();
    }

    @Override
    public void extractRenderState(
        TilePipeHolder tile, PipeHolderRenderState state, float partialTicks, Vec3 cameraPosition,
        ModelFeatureRenderer.CrumblingOverlay breakProgress
    ) {
        BlockEntityRenderState.extractBase(tile, state, breakProgress);
        state.tile = tile;
        state.partialTicks = partialTicks;
    }

    @Override
    public void submit(
        PipeHolderRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector,
        CameraRenderState camera
    ) {
        TilePipeHolder pipe = state.tile;
        double ox = state.blockPos.getX() - camera.pos.x;
        double oy = state.blockPos.getY() - camera.pos.y;
        double oz = state.blockPos.getZ() - camera.pos.z;
        float partialTicks = state.partialTicks;

        Profiler.get().push("bc");
        Profiler.get().push("pipe");

        Profiler.get().push("wire");
        PipeWireRenderer.renderWires(pipe, ox, oy, oz);

        Profiler.get().popPush("pluggable");
        renderPluggables(pipe, ox, oy, oz, partialTicks, poseStack, submitNodeCollector);

        Profiler.get().popPush("contents");
        renderContents(pipe, ox, oy, oz, partialTicks, poseStack, submitNodeCollector);

        Profiler.get().pop();
        Profiler.get().pop();
        Profiler.get().pop();
    }

    private static void renderPluggables(TilePipeHolder pipe, double x, double y, double z, float partialTicks,
        PoseStack poseStack, SubmitNodeCollector submitNodeCollector) {
        for (Direction face : Direction.values()) {
            PipePluggable plug = pipe.getPluggable(face);
            if (plug == null) {
                continue;
            }
            renderPlug(plug, x, y, z, partialTicks, poseStack, submitNodeCollector);
        }
    }

    private static <P extends PipePluggable> void renderPlug(P plug, double x, double y, double z, float partialTicks,
        PoseStack poseStack, SubmitNodeCollector submitNodeCollector) {
        IPlugDynamicRenderer<P> renderer = PipeRegistryClient.getPlugRenderer(plug);
        if (renderer != null) {
            Profiler.get().push(plug.getClass().getSimpleName());
            renderer.render(plug, x, y, z, partialTicks, poseStack, submitNodeCollector);
            Profiler.get().pop();
        }
    }

    private static void renderContents(TilePipeHolder pipe, double x, double y, double z, float partialTicks,
        PoseStack poseStack, SubmitNodeCollector submitNodeCollector) {
        Pipe p = pipe.getPipe();
        if (p == null) {
            return;
        }
        if (p.flow != null) {
            renderFlow(p.flow, x, y, z, partialTicks, poseStack, submitNodeCollector);
        }
        if (p.behaviour != null) {
            renderBehaviour(p.behaviour, x, y, z, partialTicks, poseStack, submitNodeCollector);
        }
    }

    private static <F extends PipeFlow> void renderFlow(F flow, double x, double y, double z, float partialTicks,
        PoseStack poseStack, SubmitNodeCollector submitNodeCollector) {
        IPipeFlowRenderer<F> renderer = PipeRegistryClient.getFlowRenderer(flow);
        if (renderer != null) {
            Profiler.get().push(flow.getClass().getSimpleName());
            renderer.render(flow, x, y, z, partialTicks, poseStack, submitNodeCollector);
            Profiler.get().pop();
        }
    }

    private static <B extends PipeBehaviour> void renderBehaviour(B behaviour, double x, double y, double z,
        float partialTicks, PoseStack poseStack, SubmitNodeCollector submitNodeCollector) {
        IPipeBehaviourRenderer<B> renderer = PipeRegistryClient.getBehaviourRenderer(behaviour);
        if (renderer != null) {
            Profiler.get().push(behaviour.getClass().getSimpleName());
            renderer.render(behaviour, x, y, z, partialTicks, poseStack, submitNodeCollector);
            Profiler.get().pop();
        }
    }

    public static class PipeHolderRenderState extends BlockEntityRenderState {
        TilePipeHolder tile;
        float partialTicks;
    }
}
