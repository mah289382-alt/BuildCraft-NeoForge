/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.transport.client.render;

import java.util.Arrays;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.util.profiling.Profiler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.fluids.FluidStack;

import buildcraft.api.core.EnumPipePart;
import buildcraft.api.transport.pipe.IPipeFlowRenderer;
import buildcraft.api.transport.pipe.IPipeHolder;

import buildcraft.lib.client.render.fluid.FluidRenderer;
import buildcraft.lib.client.render.fluid.FluidSpriteType;
import buildcraft.lib.client.render.laser.LaserRenderer_BC8;
import buildcraft.lib.misc.VecUtil;

import buildcraft.transport.pipe.Pipe;
import buildcraft.transport.pipe.flow.PipeFlowFluids;

/** <b>Porting note:</b> mirrors {@link IPipeFlowRenderer}'s class javadoc - this renderer draws raw quads, not
 * item stacks, so it ignores the passed {@code poseStack}/{@code submitNodeCollector} and instead pulls its own
 * {@link MultiBufferSource.BufferSource} from {@code Minecraft.getInstance().renderBuffers().bufferSource()}
 * (the same pattern {@code RenderLaser}/{@code RenderMiningWell} use for their own raw-quad geometry).
 * {@code RenderUtil.AutoTessellator}/{@code Tesselator.getBuffer().begin(...)}/{@code .draw()} are gone - a
 * {@code VertexConsumer} is pulled from that buffer source for a translucent-blocks {@link RenderType} (matching
 * {@code RenderLaser}'s {@code RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS)}), which already
 * declares the alpha-blend/cull state the old manual {@code GlStateManager.enableBlend/blendFunc/enableCull}
 * calls used to set up - dropped entirely as redundant rather than ported. {@code
 * RenderHelper.disable/enableStandardItemLighting()} (toggling 1.12's "full-bright item lighting" off around the
 * draw) has no modern equivalent or need - lighting is purely a per-vertex packed value now (still set via
 * {@code FluidRenderer.vertex.lighti(combinedLight)}, unchanged - {@code FluidRenderer} was already ported to
 * {@code VertexConsumer} in an earlier pass, confirmed by reading its own source). {@code
 * BufferBuilder#setTranslation(x, y, z)} (a global, world-to-tile-relative vertex-shift trick) is gone -
 * {@link FluidRenderer#renderFluid} takes absolute {@code Vec3 min/max} corners directly, so the camera-relative
 * {@code x}/{@code y}/{@code z} this method receives (see {@link IPipeFlowRenderer}'s class javadoc) is added
 * straight into each min/max corner instead of being pushed as separate buffer-translation state.
 * {@code Fluid#getLuminosity(FluidStack)} doesn't exist - confirmed luminosity moved to NeoForge's {@code
 * FluidType#getLightLevel(FluidStack)} (via {@code fluid.getFluidType()}), and {@code Fluid#isGaseous(FluidStack)}
 * similarly moved to {@code FluidType#isLighterThanAir()} (matching {@code FluidRenderer}'s own already-ported
 * porting note for the exact same rename). {@code Level#getCombinedLight(BlockPos, int)} doesn't exist either -
 * the real modern "packed combined light at a world position, with an optional minimum block-light floor"
 * helper is {@code LaserRenderer_BC8#computeLightmap(double, double, double, int)} (already used this way by
 * {@code RenderMiningWell}), called here with the pipe's own block-centre coordinates. {@code Direction#getIndex()}
 * doesn't exist - confirmed renamed to {@code get3DDataValue()} (the same rename already applied to {@code
 * BlockPipeHolder} earlier this session) - note {@code EnumPipePart#getIndex()} is BC's own unrelated method and
 * is untouched. */

public enum PipeFlowRendererFluids implements IPipeFlowRenderer<PipeFlowFluids> {
    INSTANCE;

    @Override
    public void render(PipeFlowFluids flow, double x, double y, double z, float partialTicks, PoseStack poseStack,
        SubmitNodeCollector submitNodeCollector) {
        FluidStack forRender = flow.getFluidStackForRender();
        if (forRender == null) {
            return;
        }

        ProfilerFiller prof = Profiler.get();
        prof.push("calc");

        boolean[] sides = new boolean[6];
        Arrays.fill(sides, true);

        double[] amounts = flow.getAmountsForRender(partialTicks);
        Vec3[] offsets = flow.getOffsetsForRender(partialTicks);

        int blocklight = forRender.getFluid().getFluidType().getLightLevel(forRender);
        IPipeHolder holder = flow.pipe.getHolder();
        BlockPos pos = holder.getPipePos();
        int combinedLight = LaserRenderer_BC8.computeLightmap(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
            blocklight);

        FluidRenderer.vertex.lighti(combinedLight);

        MultiBufferSource.BufferSource bufferSource = Minecraft.getInstance().renderBuffers().bufferSource();
        RenderType renderType = RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);
        VertexConsumer fluidBuffer = bufferSource.getBuffer(renderType);

        boolean gas = forRender.getFluid().getFluidType().isLighterThanAir();
        boolean horizontal = false;
        boolean vertical = flow.pipe.isConnected(gas ? Direction.DOWN : Direction.UP);

        prof.popPush("build");
        for (Direction face : Direction.values()) {
            double size = ((Pipe) flow.pipe).getConnectedDist(face);
            double amount = amounts[face.get3DDataValue()];
            if (face.getAxis() != Axis.Y) {
                horizontal |= flow.pipe.isConnected(face) && amount > 0;
            }

            Vec3 center = VecUtil.offset(new Vec3(0.5, 0.5, 0.5), face, 0.245 + size / 2);
            Vec3 radius = new Vec3(0.24, 0.24, 0.24);
            radius = VecUtil.replaceValue(radius, face.getAxis(), 0.005 + size / 2);

            if (face.getAxis() == Axis.Y) {
                double perc = amount / flow.capacity;
                perc = Math.sqrt(perc);
                radius = new Vec3(perc * 0.24, radius.y, perc * 0.24);
            }

            Vec3 offset = offsets[face.get3DDataValue()];
            if (offset == null) offset = Vec3.ZERO;
            center = center.add(offset);

            Vec3 tileOffset = new Vec3(x - offset.x, y - offset.y, z - offset.z);
            Vec3 min = center.subtract(radius).add(tileOffset);
            Vec3 max = center.add(radius).add(tileOffset);

            if (face.getAxis() == Axis.Y) {
                FluidRenderer.renderFluid(FluidSpriteType.FROZEN, forRender, 1, 1, min, max, fluidBuffer, sides);
            } else {
                FluidRenderer.renderFluid(FluidSpriteType.FROZEN, forRender, amount, flow.capacity, min, max,
                    fluidBuffer, sides);
            }
        }

        double amount = amounts[EnumPipePart.CENTER.getIndex()];

        double horizPos = 0.26;

        Vec3 offset = offsets[EnumPipePart.CENTER.getIndex()];
        if (offset == null) offset = Vec3.ZERO;
        Vec3 tileOffset = new Vec3(x - offset.x, y - offset.y, z - offset.z);

        if (horizontal | !vertical) {
            Vec3 min = new Vec3(0.26, 0.26, 0.26);
            Vec3 max = new Vec3(0.74, 0.74, 0.74);

            min = min.add(offset).add(tileOffset);
            max = max.add(offset).add(tileOffset);

            FluidRenderer.renderFluid(FluidSpriteType.FROZEN, forRender, amount, flow.capacity, min, max,
                fluidBuffer, sides);
            horizPos += (max.y - min.y) * amount / flow.capacity;
        }

        if (vertical && horizPos < 0.74) {
            double perc = amount / flow.capacity;
            perc = Math.sqrt(perc);
            double minXZ = 0.5 - 0.24 * perc;
            double maxXZ = 0.5 + 0.24 * perc;

            double yMin = gas ? 0.26 : horizPos;
            double yMax = gas ? 1 - horizPos : 0.74;

            Vec3 min = new Vec3(minXZ, yMin, minXZ);
            Vec3 max = new Vec3(maxXZ, yMax, maxXZ);
            min = min.add(offset).add(tileOffset);
            max = max.add(offset).add(tileOffset);

            FluidRenderer.renderFluid(FluidSpriteType.FROZEN, forRender, 1, 1, min, max, fluidBuffer, sides);
        }

        prof.popPush("draw");
        bufferSource.endBatch(renderType);

        FluidRenderer.vertex.lighti(0xF, 0xF);
        prof.pop();
    }
}
