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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;


import buildcraft.lib.client.render.laser.LaserData_BC8.LaserRow;
import buildcraft.lib.client.render.laser.LaserData_BC8.LaserType;
import buildcraft.lib.client.render.tile.RenderPartCube;
import buildcraft.lib.client.sprite.SpriteHolderRegistry;
import buildcraft.lib.client.sprite.SpriteHolderRegistry.SpriteHolder;

import buildcraft.factory.tile.TilePump;


public class RenderPump implements BlockEntityRenderer<TilePump, RenderPump.PumpRenderState> {
    private static final int[] COLOUR_POWER = new int[16];
    private static final int COLOUR_STATUS_ON = 0xFF_77_DD_77; // a light green
    private static final int COLOUR_STATUS_OFF = 0xFF_1f_10_1b; // black-ish

    private static final int BLOCK_LIGHT_STATUS_ON = 0xF;
    private static final int BLOCK_LIGHT_STATUS_OFF = 0x0;

    private static final double POWER = 1.5 / 16.0;
    private static final double STATUS = 3.5 / 16.0;
    private static final double Y = 13.5 / 16.0;

    private static final RenderPartCube[] LED_POWER;
    private static final RenderPartCube[] LED_STATUS;

    private static final LaserType TUBE_LASER;

    /** See {@link RenderPartCube}'s porting note - no texture is needed for solid-coloured LEDs in 1.21. */
    private static final RenderType LED_RENDER_TYPE = RenderTypes.debugQuads();

    static {
        for (int i = 0; i < COLOUR_POWER.length; i++) {
            int c = (i * 0x40) / COLOUR_POWER.length;
            int r = (i * 0xE0) / COLOUR_POWER.length + 0x1F;
            int colour = (0xFF << 24) + (c << 16) + (c << 8) + r;
            COLOUR_POWER[i] = colour;
        }

        LED_POWER = new RenderPartCube[4];
        LED_STATUS = new RenderPartCube[4];
        for (int i = 0; i < 4; i++) {
            Direction facing = Direction.from2DDataValue(i);

            final int dX, dZ;
            final double ledX, ledZ;

            if (facing.getAxis() == Axis.X) {
                dX = 0;
                dZ = facing.getAxisDirection().getStep();
                ledZ = 0.5;
                if (facing == Direction.EAST) {
                    ledX = 15.6 / 16.0;
                } else {
                    ledX = 0.4 / 16.0;
                }
            } else {
                dX = -facing.getAxisDirection().getStep();
                dZ = 0;
                ledX = 0.5;
                if (facing == Direction.SOUTH) {
                    ledZ = 15.6 / 16.0;
                } else {
                    ledZ = 0.4 / 16.0;
                }
            }

            LED_POWER[i] = new RenderPartCube();
            LED_POWER[i].center.positiond(ledX + dX * POWER, Y, ledZ + dZ * POWER);

            LED_STATUS[i] = new RenderPartCube();
            LED_STATUS[i].center.positiond(ledX + dX * STATUS, Y, ledZ + dZ * STATUS);
        }

        SpriteHolder spriteTubeMiddle = SpriteHolderRegistry.getHolder("buildcraftfactory:blocks/pump/tube");
        LaserRow cap = new LaserRow(spriteTubeMiddle, 0, 8, 8, 16);
        LaserRow middle = new LaserRow(spriteTubeMiddle, 0, 0, 16, 8);

        LaserRow[] middles = { middle };

        TUBE_LASER = new LaserType(cap, middle, middles, null, cap);
    }

    private final RenderTube tubeRenderer = new RenderTube(TUBE_LASER);

    @Override
    public PumpRenderState createRenderState() {
        return new PumpRenderState();
    }

    @Override
    public void extractRenderState(
        TilePump tile, PumpRenderState state, float partialTicks, Vec3 cameraPosition,
        ModelFeatureRenderer.CrumblingOverlay breakProgress
    ) {
        BlockEntityRenderState.extractBase(tile, state, breakProgress);
        state.percentFilled = tile.getPercentFilledForRender();
        state.complete = tile.isComplete();
        for (int i = 0; i < 4; i++) {
            Direction dir = Direction.from2DDataValue(i);
            BlockPos pos = tile.getBlockPos().relative(dir);
            state.blockLight[i] = tile.getLevel().getBrightness(LightLayer.BLOCK, pos);
            state.skyLight[i] = tile.getLevel().getBrightness(LightLayer.SKY, pos);
        }
        state.tile = tile;
        state.partialTicks = partialTicks;
    }

    @Override
    public void submit(
        PumpRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera
    ) {
        double ox = state.blockPos.getX() - camera.pos.x;
        double oy = state.blockPos.getY() - camera.pos.y;
        double oz = state.blockPos.getZ() - camera.pos.z;

        int powerColour = COLOUR_POWER[(int) (state.percentFilled * (COLOUR_POWER.length - 1))];
        int statusColour = state.complete ? COLOUR_STATUS_OFF : COLOUR_STATUS_ON;
        int statusLight = state.complete ? BLOCK_LIGHT_STATUS_OFF : BLOCK_LIGHT_STATUS_ON;

        MultiBufferSource.BufferSource bufferSource = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer ledVc = bufferSource.getBuffer(LED_RENDER_TYPE);

        for (int i = 0; i < 4; i++) {
            int block = state.blockLight[i];
            int sky = state.skyLight[i];

            LED_POWER[i].center.colouri(powerColour);
            LED_STATUS[i].center.colouri(statusColour);

            LED_POWER[i].center.lighti(block, sky);
            LED_STATUS[i].center.lighti(Math.max(statusLight, block), sky);

            LED_POWER[i].render(ledVc, ox, oy, oz);
            LED_STATUS[i].render(ledVc, ox, oy, oz);
        }

        bufferSource.endBatch(LED_RENDER_TYPE);

        RenderType tubeRenderType = RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);
        VertexConsumer tubeVc = bufferSource.getBuffer(tubeRenderType);
        tubeRenderer.render(state.tile, state.partialTicks, tubeVc);
        bufferSource.endBatch(tubeRenderType);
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
    public boolean shouldRender(TilePump tile, Vec3 cameraPosition) {
        return true;
    }

    public static class PumpRenderState extends BlockEntityRenderState {
        float percentFilled;
        boolean complete;
        final int[] blockLight = new int[4];
        final int[] skyLight = new int[4];
        TilePump tile;
        float partialTicks;
    }
}
