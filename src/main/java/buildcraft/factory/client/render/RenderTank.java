/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.factory.client.render;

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
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.fluids.FluidStack;

import buildcraft.lib.client.render.fluid.FluidRenderer;
import buildcraft.lib.client.render.fluid.FluidSpriteType;
import buildcraft.lib.client.render.laser.LaserRenderer_BC8;
import buildcraft.lib.fluid.FluidSmoother.FluidStackInterp;

import buildcraft.factory.tile.TileTank;


public class RenderTank implements BlockEntityRenderer<TileTank, RenderTank.TankRenderState> {
    private static final Vec3 MIN = new Vec3(0.13, 0.01, 0.13);
    private static final Vec3 MAX = new Vec3(0.86, 0.99, 0.86);
    private static final Vec3 MIN_CONNECTED = new Vec3(0.13, 0, 0.13);
    private static final Vec3 MAX_CONNECTED = new Vec3(0.86, 1 - 1e-5, 0.86);

    @Override
    public TankRenderState createRenderState() {
        return new TankRenderState();
    }

    @Override
    public void extractRenderState(
        TileTank tile, TankRenderState state, float partialTicks, Vec3 cameraPosition,
        ModelFeatureRenderer.CrumblingOverlay breakProgress
    ) {
        BlockEntityRenderState.extractBase(tile, state, breakProgress);

        FluidStackInterp forRender = tile.getFluidForRender(partialTicks);
        state.forRender = forRender;
        if (forRender == null) {
            return;
        }

        boolean connectedUp = isFullyConnected(tile, Direction.UP, partialTicks);
        boolean connectedDown = isFullyConnected(tile, Direction.DOWN, partialTicks);
        state.sideRender[Direction.DOWN.ordinal()] = !connectedDown;
        state.sideRender[Direction.UP.ordinal()] = !connectedUp;
        for (Direction dir : Direction.values()) {
            if (dir != Direction.UP && dir != Direction.DOWN) {
                state.sideRender[dir.ordinal()] = true;
            }
        }

        state.min = connectedDown ? MIN_CONNECTED : MIN;
        state.max = connectedUp ? MAX_CONNECTED : MAX;

        FluidStack fluid = forRender.fluid;
        int blocklight = fluid.getFluid().getFluidType().getLightLevel(fluid);
        state.combinedLight = LaserRenderer_BC8.computeLightmap(
            state.blockPos.getX() + 0.5, state.blockPos.getY() + 0.5, state.blockPos.getZ() + 0.5, blocklight
        );
        state.capacity = tile.tank.getCapacity();
    }

    @Override
    public void submit(
        TankRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera
    ) {
        FluidStackInterp forRender = state.forRender;
        if (forRender == null) {
            return;
        }

        double ox = state.blockPos.getX() - camera.pos.x;
        double oy = state.blockPos.getY() - camera.pos.y;
        double oz = state.blockPos.getZ() - camera.pos.z;

        Vec3 min = state.min.add(ox, oy, oz);
        Vec3 max = state.max.add(ox, oy, oz);

        FluidRenderer.vertex.lighti(state.combinedLight);

        RenderType renderType = RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);
        MultiBufferSource.BufferSource bufferSource = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer vc = bufferSource.getBuffer(renderType);

        FluidRenderer.renderFluid(
            FluidSpriteType.STILL, forRender.fluid, forRender.amount, state.capacity, min, max, vc, state.sideRender
        );

        bufferSource.endBatch(renderType);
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
    public boolean shouldRender(TileTank tile, Vec3 cameraPosition) {
        return true;
    }

    private static boolean isFullyConnected(TileTank thisTank, Direction face, float partialTicks) {
        BlockPos pos = thisTank.getBlockPos().relative(face);
        BlockEntity oTile = thisTank.getLevel().getBlockEntity(pos);
        if (oTile instanceof TileTank oTank) {
            if (!TileTank.canTanksConnect(thisTank, oTank, face)) {
                return false;
            }
            FluidStackInterp forRender = oTank.getFluidForRender(partialTicks);
            if (forRender == null) {
                return false;
            }
            FluidStack fluid = forRender.fluid;
            FluidStackInterp thisRender = thisTank.getFluidForRender(partialTicks);
            if (fluid == null || forRender.amount <= 0) {
                return false;
            } else if (thisRender == null || !FluidStack.isSameFluid(fluid, thisRender.fluid)) {
                return false;
            }
            if (fluid.getFluid().getFluidType().isLighterThanAir()) {
                face = face.getOpposite();
            }
            return forRender.amount >= oTank.tank.getCapacity() || face == Direction.UP;
        } else {
            return false;
        }
    }

    public static class TankRenderState extends BlockEntityRenderState {
        FluidStackInterp forRender;
        final boolean[] sideRender = { true, true, true, true, true, true };
        Vec3 min = MIN;
        Vec3 max = MAX;
        int combinedLight;
        int capacity;
    }
}
