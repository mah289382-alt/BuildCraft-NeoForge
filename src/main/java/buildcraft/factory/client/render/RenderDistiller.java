/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.factory.client.render;

import java.util.EnumMap;
import java.util.Map;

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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;


import buildcraft.lib.block.BlockBCBase_Neptune;
import buildcraft.lib.client.model.MutableQuad;
import buildcraft.lib.client.render.fluid.FluidRenderer;
import buildcraft.lib.client.render.fluid.FluidRenderer.TankSize;
import buildcraft.lib.client.render.fluid.FluidSpriteType;
import buildcraft.lib.client.render.laser.LaserRenderer_BC8;
import buildcraft.lib.fluid.FluidSmoother;
import buildcraft.lib.fluid.FluidSmoother.FluidStackInterp;
import buildcraft.lib.misc.VecUtil;

import buildcraft.factory.BCFactoryBlocks;
import buildcraft.factory.BCFactoryModels;
import buildcraft.factory.tile.TileDistiller_BC8;


public class RenderDistiller implements BlockEntityRenderer<TileDistiller_BC8, RenderDistiller.DistillerRenderState> {
    private static final Map<Direction, TankRenderSizes> TANK_SIZES = new EnumMap<>(Direction.class);
    private static final RenderType RENDER_TYPE = RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);

    static {
        Direction face = Direction.WEST;
        TankSize tankIn = new TankSize(0, 0, 4, 8, 16, 12).shrink(1 / 64.0);
        TankSize tankGasOut = new TankSize(8, 8, 0, 16, 16, 16).shrink(1 / 64.0);
        TankSize tankLiquidOut = new TankSize(8, 0, 0, 16, 8, 16).shrink(1 / 64.0);
        TankRenderSizes sizes = new TankRenderSizes(tankIn, tankGasOut, tankLiquidOut);
        for (int i = 0; i < 4; i++) {
            TANK_SIZES.put(face, sizes);
            face = face.getClockWise();
            sizes = sizes.rotateY();
        }
    }

    @Override
    public DistillerRenderState createRenderState() {
        return new DistillerRenderState();
    }

    @Override
    public void extractRenderState(
        TileDistiller_BC8 tile, DistillerRenderState state, float partialTicks, Vec3 cameraPosition,
        ModelFeatureRenderer.CrumblingOverlay breakProgress
    ) {
        BlockEntityRenderState.extractBase(tile, state, breakProgress);

        BlockState blockState = tile.getLevel().getBlockState(tile.getBlockPos());
        if (blockState.getBlock() != BCFactoryBlocks.distiller.get()) {
            state.valid = false;
            return;
        }
        state.valid = true;

        state.combinedLight = LaserRenderer_BC8.computeLightmap(
            tile.getBlockPos().getX() + 0.5, tile.getBlockPos().getY() + 0.5, tile.getBlockPos().getZ() + 0.5, 0
        );
        Direction face = blockState.getValue(BlockBCBase_Neptune.PROP_FACING);
        state.sizes = TANK_SIZES.get(face);

        if (tile.clientModelData.hasNoNodes()) {
            tile.clientModelData.setNodes(BCFactoryModels.DISTILLER.createTickableNodes());
        }
        tile.setClientModelVariables(partialTicks);
        tile.clientModelData.refresh();
        state.quads = BCFactoryModels.DISTILLER.getCutoutQuads();

        state.tankIn = tile.smoothedTankIn.getFluidForRender(partialTicks);
        state.tankGasOut = tile.smoothedTankGasOut.getFluidForRender(partialTicks);
        state.tankLiquidOut = tile.smoothedTankLiquidOut.getFluidForRender(partialTicks);
        state.capacityIn = tile.smoothedTankIn.getCapacity();
        state.capacityGasOut = tile.smoothedTankGasOut.getCapacity();
        state.capacityLiquidOut = tile.smoothedTankLiquidOut.getCapacity();
    }

    @Override
    public void submit(
        DistillerRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera
    ) {
        if (!state.valid) {
            return;
        }

        double ox = state.blockPos.getX() - camera.pos.x;
        double oy = state.blockPos.getY() - camera.pos.y;
        double oz = state.blockPos.getZ() - camera.pos.z;

        MultiBufferSource.BufferSource bufferSource = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer vc = bufferSource.getBuffer(RENDER_TYPE);

        int lightBlock = (state.combinedLight >> 4) & 15;
        int lightSky = (state.combinedLight >> 20) & 15;
        MutableQuad copy = new MutableQuad(0, null);
        for (MutableQuad q : state.quads) {
            copy.copyFrom(q);
            copy.maxLighti(lightBlock, lightSky);
            copy.multShade();
            copy.translated(ox, oy, oz);
            copy.render(vc);
        }

        renderTank(state.sizes.tankIn, state.tankIn, state.capacityIn, state.combinedLight, ox, oy, oz, vc);
        renderTank(state.sizes.tankOutGas, state.tankGasOut, state.capacityGasOut, state.combinedLight, ox, oy, oz, vc);
        renderTank(
            state.sizes.tankOutLiquid, state.tankLiquidOut, state.capacityLiquidOut, state.combinedLight, ox, oy, oz, vc
        );

        bufferSource.endBatch(RENDER_TYPE);
    }

    private static void renderTank(
        TankSize size, FluidStackInterp fluid, int capacity, int combinedLight, double ox, double oy, double oz,
        VertexConsumer vc
    ) {
        if (fluid == null || fluid.amount <= 0) {
            return;
        }
        int blockLight = fluid.fluid.getFluid().getFluidType().getLightLevel(fluid.fluid) & 0xF;
        combinedLight |= blockLight << 4;
        FluidRenderer.vertex.lighti(combinedLight);
        Vec3 min = size.min().add(ox, oy, oz);
        Vec3 max = size.max().add(ox, oy, oz);
        FluidRenderer.renderFluid(FluidSpriteType.STILL, fluid.fluid, fluid.amount, capacity, min, max, vc, null);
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
    public boolean shouldRender(TileDistiller_BC8 tile, Vec3 cameraPosition) {
        return true;
    }

    static class TankRenderSizes {
        final TankSize tankIn, tankOutGas, tankOutLiquid;

        TankRenderSizes(TankSize tankIn, TankSize tankOutGas, TankSize tankOutLiquid) {
            this.tankIn = tankIn;
            this.tankOutGas = tankOutGas;
            this.tankOutLiquid = tankOutLiquid;
        }

        TankRenderSizes rotateY() {
            return new TankRenderSizes(tankIn.rotateY(), tankOutGas.rotateY(), tankOutLiquid.rotateY());
        }
    }

    static class Size {
        final Vec3 min, max;

        Size(int sx, int sy, int sz, int ex, int ey, int ez) {
            this(new Vec3(sx, sy, sz).scale(1 / 16.0), new Vec3(ex, ey, ez).scale(1 / 16.0));
        }

        Size(Vec3 min, Vec3 max) {
            this.min = min;
            this.max = max;
        }

        Size shrink(double by) {
            return new Size(min.add(by, by, by), max.subtract(by, by, by));
        }

        Size rotateY() {
            Vec3 _min = rotateY(min);
            Vec3 _max = rotateY(max);
            return new Size(VecUtil.min(_min, _max), VecUtil.max(_min, _max));
        }

        private static Vec3 rotateY(Vec3 vec) {
            return new Vec3(1 - vec.z, vec.y, vec.x);
        }
    }

    public static class DistillerRenderState extends BlockEntityRenderState {
        boolean valid;
        int combinedLight;
        TankRenderSizes sizes;
        MutableQuad[] quads = MutableQuad.EMPTY_ARRAY;
        FluidStackInterp tankIn, tankGasOut, tankLiquidOut;
        int capacityIn, capacityGasOut, capacityLiquidOut;
    }
}
