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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.phys.Vec3;


import buildcraft.api.properties.BuildCraftProperties;

import buildcraft.lib.client.render.laser.LaserData_BC8.LaserRow;
import buildcraft.lib.client.render.laser.LaserData_BC8.LaserType;
import buildcraft.lib.client.render.laser.LaserRenderer_BC8;
import buildcraft.lib.client.render.tile.RenderPartCube;
import buildcraft.lib.client.sprite.SpriteHolderRegistry;
import buildcraft.lib.client.sprite.SpriteHolderRegistry.SpriteHolder;

import buildcraft.factory.BCFactoryBlocks;
import buildcraft.factory.tile.TileMiningWell;


public class RenderMiningWell implements BlockEntityRenderer<TileMiningWell, RenderMiningWell.MiningWellRenderState> {
    private static final int[] COLOUR_POWER = new int[16];
    private static final int COLOUR_STATUS_ON = 0xFF_77_DD_77; // a light green
    private static final int COLOUR_STATUS_OFF = 0xFF_1f_10_1b; // black-ish

    private static final int BLOCK_LIGHT_STATUS_ON = 0xF;
    private static final int BLOCK_LIGHT_STATUS_OFF = 0x0;

    private static final double POWER = 2.5 / 16.0;
    private static final double STATUS = 4.5 / 16.0;
    private static final double Y = 5.5 / 16.0;

    private static final RenderPartCube LED_POWER, LED_STATUS;
    private static final LaserType TUBE_LASER;

    /** Plain, untextured, unlit translucent quads - used instead of the old reserved-white-pixel sprite trick (see
     * {@link RenderPartCube}'s porting note) since the LED cubes only ever need a solid tinted colour. */
    private static final RenderType LED_RENDER_TYPE = RenderTypes.debugQuads();

    static {
        for (int i = 0; i < COLOUR_POWER.length; i++) {
            int c = ((i * 0x40) / COLOUR_POWER.length) & 0xFF;
            int r = (((i * 0xB0) / COLOUR_POWER.length) & 0xFF) + 0x4F;
            int colour = (0xFF << 24) | (c << 16) | (c << 8) | r;
            COLOUR_POWER[i] = colour;
        }
        LED_POWER = new RenderPartCube();
        LED_STATUS = new RenderPartCube();

        SpriteHolder spriteTubeMiddle = SpriteHolderRegistry.getHolder("buildcraftfactory:blocks/mining_well/tube");
        LaserRow cap = new LaserRow(spriteTubeMiddle, 0, 8, 8, 16);
        LaserRow middle = new LaserRow(spriteTubeMiddle, 0, 0, 16, 8);

        LaserRow[] middles = { middle };

        TUBE_LASER = new LaserType(cap, middle, middles, null, cap);
    }

    private final RenderTube tubeRenderer = new RenderTube(TUBE_LASER);

    @Override
    public MiningWellRenderState createRenderState() {
        return new MiningWellRenderState();
    }

    @Override
    public void extractRenderState(
        TileMiningWell tile, MiningWellRenderState state, float partialTicks, Vec3 cameraPosition,
        ModelFeatureRenderer.CrumblingOverlay breakProgress
    ) {
        BlockEntityRenderState.extractBase(tile, state, breakProgress);

        Direction facing = Direction.NORTH;
        BlockState blockState = tile.getLevel().getBlockState(tile.getBlockPos());
        if (blockState.getBlock() == BCFactoryBlocks.miningWell.get()) {
            facing = blockState.getValue(BuildCraftProperties.BLOCK_FACING);
        }
        state.facing = facing;
        state.percentFilled = tile.getPercentFilledForRender();
        state.complete = tile.isComplete();
        state.tile = tile;
        state.partialTicks = partialTicks;
    }

    @Override
    public void submit(
        MiningWellRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera
    ) {
        Direction facing = state.facing;

        final int dX, dZ;
        final double ledX, ledZ;

        if (facing.getAxis() == Axis.X) {
            dX = 0;
            dZ = facing.getAxisDirection().getStep();
            ledZ = 0.5;
            if (facing == Direction.EAST) {
                ledX = 15.8 / 16.0;
            } else {
                ledX = 0.2 / 16.0;
            }
        } else {
            dX = -facing.getAxisDirection().getStep();
            dZ = 0;
            ledX = 0.5;
            if (facing == Direction.SOUTH) {
                ledZ = 15.8 / 16.0;
            } else {
                ledZ = 0.2 / 16.0;
            }
        }

        double ox = state.blockPos.getX() - camera.pos.x;
        double oy = state.blockPos.getY() - camera.pos.y;
        double oz = state.blockPos.getZ() - camera.pos.z;

        BlockPos lightPos = state.blockPos.relative(facing);
        int combinedLight = LaserRenderer_BC8.computeLightmap(
            lightPos.getX() + 0.5, lightPos.getY() + 0.5, lightPos.getZ() + 0.5, 0
        );
        LED_POWER.center.lighti(combinedLight);
        LED_STATUS.center.lighti(combinedLight);

        MultiBufferSource.BufferSource bufferSource = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer ledVc = bufferSource.getBuffer(LED_RENDER_TYPE);

        LED_POWER.center.positiond(ox + ledX + dX * POWER, oy + Y, oz + ledZ + dZ * POWER);
        int colourIndex = (int) (state.percentFilled * (COLOUR_POWER.length - 1));
        LED_POWER.center.colouri(COLOUR_POWER[colourIndex]);
        LED_POWER.center.maxLighti(state.percentFilled > 0.01 ? BLOCK_LIGHT_STATUS_ON : BLOCK_LIGHT_STATUS_OFF, 0);
        LED_POWER.render(ledVc);

        LED_STATUS.center.positiond(ox + ledX + dX * STATUS, oy + Y, oz + ledZ + dZ * STATUS);
        LED_STATUS.center.colouri(state.complete ? COLOUR_STATUS_OFF : COLOUR_STATUS_ON);
        LED_STATUS.center.maxLighti(state.complete ? BLOCK_LIGHT_STATUS_OFF : BLOCK_LIGHT_STATUS_ON, 0);
        LED_STATUS.render(ledVc);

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
    public boolean shouldRender(TileMiningWell tile, Vec3 cameraPosition) {
        return true;
    }

    public static class MiningWellRenderState extends BlockEntityRenderState {
        Direction facing = Direction.NORTH;
        float percentFilled;
        boolean complete;
        TileMiningWell tile;
        float partialTicks;
    }
}
