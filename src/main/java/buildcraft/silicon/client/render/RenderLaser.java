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
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;


import buildcraft.api.properties.BuildCraftProperties;

import buildcraft.lib.client.render.laser.LaserData_BC8;
import buildcraft.lib.client.render.laser.LaserRenderer_BC8;

import buildcraft.core.client.BuildCraftLaserManager;
import buildcraft.core.item.ItemGoggles;
import buildcraft.silicon.BCSiliconConfig;
import buildcraft.silicon.tile.TileLaser;

/** <b>Porting note:</b> {@code FastTESR<T>} (Forge's old "skip the standard matrix/lighting setup" TESR variant)
 * is gone - rewritten onto the modern {@code BlockEntityRenderer<T, S>} render-state-extraction/{@code submit}
 * split, mirroring the already-ported {@code RenderMiningWell}. {@code BufferBuilder#setTranslation} (world ->
 * tile-relative offset trick) is dropped entirely - {@code LaserData_BC8}/{@code LaserRenderer_BC8} already take
 * plain world-absolute coordinates and handle rendering correctly without manual camera-relative translation
 * (confirmed against the already-ported {@code RenderQuarry}, which feeds it absolute coordinates the same way),
 * so {@code from}/{@code laserPos} are passed through unchanged. {@code LaserRenderer_BC8#renderLaserDynamic}
 * was already ported to take a {@code VertexConsumer} directly, so the actual laser-drawing call is unchanged.
 * {@code TileBC_Neptune#getWorld/getPos} -&gt; {@code getLevel/getBlockPos}. {@code Player#getItemStackFromSlot}
 * -&gt; {@code getItemBySlot}. */

public class RenderLaser implements BlockEntityRenderer<TileLaser, RenderLaser.LaserRenderState> {
    private static final int MAX_POWER = BuildCraftLaserManager.POWERS.length - 1;

    @Override
    public LaserRenderState createRenderState() {
        return new LaserRenderState();
    }

    @Override
    public void extractRenderState(
        TileLaser tile, LaserRenderState state, float partialTicks, Vec3 cameraPosition,
        ModelFeatureRenderer.CrumblingOverlay breakProgress
    ) {
        BlockEntityRenderState.extractBase(tile, state, breakProgress);

        state.show = BCSiliconConfig.renderLaserBeams || isPlayerWearingGoggles();
        state.laserData = null;

        Vec3 laserPos = tile.laserPos;
        if (state.show && laserPos != null) {
            long avg = tile.getAverageClient();
            if (avg > 200_000) {
                avg += 200_000;
                BlockState blockState = tile.getLevel().getBlockState(tile.getBlockPos());
                Direction side = blockState.getValue(BuildCraftProperties.BLOCK_FACING_6);
                Vec3 offset = new Vec3(0.5, 0.5, 0.5).add(new Vec3(side.getUnitVec3i()).scale(4 / 16D));
                int index = (int) (avg * MAX_POWER / tile.getMaxPowerPerTick());
                if (index > MAX_POWER) {
                    index = MAX_POWER;
                }
                Vec3 from = new Vec3(tile.getBlockPos().getX(), tile.getBlockPos().getY(), tile.getBlockPos().getZ())
                    .add(offset);
                state.laserData = new LaserData_BC8(BuildCraftLaserManager.POWERS[index], from, laserPos, 1 / 16D);
            }
        }
    }

    @Override
    public void submit(
        LaserRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera
    ) {
        if (!state.show || state.laserData == null) {
            return;
        }
        RenderType renderType = RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);
        MultiBufferSource.BufferSource bufferSource = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer buffer = bufferSource.getBuffer(renderType);
        LaserRenderer_BC8.renderLaserDynamic(state.laserData, buffer);
        bufferSource.endBatch(renderType);
    }

    private static boolean isPlayerWearingGoggles() {
        Item headArmor = Minecraft.getInstance().player.getItemBySlot(EquipmentSlot.HEAD).getItem();
        return headArmor instanceof ItemGoggles;
    }

    public static class LaserRenderState extends BlockEntityRenderState {
        boolean show;
        LaserData_BC8 laserData;
    }
}
