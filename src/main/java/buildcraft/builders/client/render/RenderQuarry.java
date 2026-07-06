/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.builders.client.render;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;


import buildcraft.lib.client.render.laser.LaserBoxRenderer;
import buildcraft.lib.client.render.laser.LaserData_BC8;
import buildcraft.lib.client.render.laser.LaserRenderer_BC8;
import buildcraft.lib.client.sprite.SpriteHolderRegistry;
import buildcraft.lib.misc.VecUtil;
import buildcraft.lib.misc.data.Box;

import buildcraft.builders.tile.TileQuarry;
import buildcraft.core.client.BuildCraftLaserManager;


public class RenderQuarry implements BlockEntityRenderer<TileQuarry, RenderQuarry.QuarryRenderState> {
    public static final LaserData_BC8.LaserType FRAME;
    public static final LaserData_BC8.LaserType FRAME_BOTTOM;
    public static final LaserData_BC8.LaserType DRILL;
    public static final LaserData_BC8.LaserType LASER;

    static {
        {
            SpriteHolderRegistry.SpriteHolder sprite = SpriteHolderRegistry.getHolder("buildcraftbuilders:blocks/frame/default");
            LaserData_BC8.LaserRow capStart = new LaserData_BC8.LaserRow(sprite, 0, 0, 0, 0);
            LaserData_BC8.LaserRow start = null;
            LaserData_BC8.LaserRow[] middle = { new LaserData_BC8.LaserRow(sprite, 0, 4, 16, 12) };
            LaserData_BC8.LaserRow end = new LaserData_BC8.LaserRow(sprite, 0, 4, 16, 12);
            LaserData_BC8.LaserRow capEnd = new LaserData_BC8.LaserRow(sprite, 0, 0, 0, 0);
            FRAME = new LaserData_BC8.LaserType(capStart, start, middle, end, capEnd);
        }
        {
            SpriteHolderRegistry.SpriteHolder sprite = SpriteHolderRegistry.getHolder("buildcraftbuilders:blocks/frame/default");
            LaserData_BC8.LaserRow capStart = new LaserData_BC8.LaserRow(sprite, 0, 0, 0, 0);
            LaserData_BC8.LaserRow start = null;
            LaserData_BC8.LaserRow[] middle = { new LaserData_BC8.LaserRow(sprite, 0, 4, 16, 12) };
            LaserData_BC8.LaserRow end = new LaserData_BC8.LaserRow(sprite, 0, 4, 16, 12);
            LaserData_BC8.LaserRow capEnd = new LaserData_BC8.LaserRow(sprite, 4, 4, 12, 12);
            FRAME_BOTTOM = new LaserData_BC8.LaserType(capStart, start, middle, end, capEnd);
        }
        {
            SpriteHolderRegistry.SpriteHolder sprite = SpriteHolderRegistry.getHolder("buildcraftbuilders:blocks/quarry/drill");
            LaserData_BC8.LaserRow capStart = new LaserData_BC8.LaserRow(sprite, 6, 0, 10, 4);
            LaserData_BC8.LaserRow start = null;
            LaserData_BC8.LaserRow[] middle = { new LaserData_BC8.LaserRow(sprite, 0, 0, 16, 4) };
            LaserData_BC8.LaserRow end = null;
            LaserData_BC8.LaserRow capEnd = new LaserData_BC8.LaserRow(sprite, 6, 0, 10, 4);
            DRILL = new LaserData_BC8.LaserType(capStart, start, middle, end, capEnd);
        }
        {
            LASER = BuildCraftLaserManager.POWER_LOW;
        }
    }

    @Override
    public QuarryRenderState createRenderState() {
        return new QuarryRenderState();
    }

    @Override
    public void extractRenderState(
        TileQuarry tile, QuarryRenderState state, float partialTicks, Vec3 cameraPosition,
        ModelFeatureRenderer.CrumblingOverlay breakProgress
    ) {
        BlockEntityRenderState.extractBase(tile, state, breakProgress);
        state.frameBox = tile.frameBox;
        state.breakTask = tile.currentTask instanceof TileQuarry.TaskBreakBlock taskBreakBlock ? taskBreakBlock : null;
        state.drillPos = tile.drillPos;
        state.clientDrillPos = tile.clientDrillPos;
        state.prevClientDrillPos = tile.prevClientDrillPos;
        state.level = tile.getLevel();
        state.partialTicks = partialTicks;
    }

    @Override
    public void submit(
        QuarryRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera
    ) {
        if (!state.frameBox.isInitialized()) {
            return;
        }

        BlockPosMinMax minMax = new BlockPosMinMax(state.frameBox.min(), state.frameBox.max());
        double yOffset = 1 + 4 / 16D;

        TileQuarry.TaskBreakBlock taskBreakBlock = state.breakTask;
        if (taskBreakBlock != null) {
            BlockPos pos = taskBreakBlock.breakPos;

            if (state.drillPos == null) {
                if (taskBreakBlock.clientPower != 0) {
                    // Don't render a laser before we have any power
                    Vec3 from = VecUtil.convertCenter(state.blockPos);
                    Vec3 to = VecUtil.convertCenter(pos);
                    LaserData_BC8 laser = new LaserData_BC8(LASER, from, to, 1 / 16.0);
                    LaserRenderer_BC8.renderLaserStatic(laser);
                }
            } else {
                long power = (long) (
                    taskBreakBlock.prevClientPower
                        + (taskBreakBlock.clientPower - taskBreakBlock.prevClientPower) * (double) state.partialTicks
                );
                AABB aabb = state.level.getBlockState(pos).getShape(state.level, pos).bounds();
                double value = (double) power / taskBreakBlock.getTarget();
                if (value < 0.9) {
                    value = 1 - value / 0.9;
                } else {
                    value = (value - 0.9) / 0.1;
                }
                double scaleMin = 1 - (1 - aabb.maxY) - (aabb.maxY - aabb.minY) / 2;
                double scaleMax = 1 + 4 / 16D;
                yOffset = scaleMin + value * (scaleMax - scaleMin);
            }
        }

        if (state.clientDrillPos != null && state.prevClientDrillPos != null) {
            Vec3 interpolatedPos = state.prevClientDrillPos.add(
                state.clientDrillPos.subtract(state.prevClientDrillPos).scale(state.partialTicks)
            );

            LaserRenderer_BC8.renderLaserStatic(new LaserData_BC8(
                FRAME,
                new Vec3(interpolatedPos.x + 0.5, minMax.maxY + 0.5, interpolatedPos.z),
                new Vec3(interpolatedPos.x + 0.5, minMax.maxY + 0.5, minMax.maxZ + 12 / 16D),
                1 / 16D, true, true, 0
            ));
            LaserRenderer_BC8.renderLaserStatic(new LaserData_BC8(
                FRAME,
                new Vec3(interpolatedPos.x + 0.5, minMax.maxY + 0.5, interpolatedPos.z),
                new Vec3(interpolatedPos.x + 0.5, minMax.maxY + 0.5, minMax.minZ + 4 / 16D),
                1 / 16D, true, true, 0
            ));
            LaserRenderer_BC8.renderLaserStatic(new LaserData_BC8(
                FRAME,
                new Vec3(interpolatedPos.x, minMax.maxY + 0.5, interpolatedPos.z + 0.5),
                new Vec3(minMax.maxX + 12 / 16D, minMax.maxY + 0.5, interpolatedPos.z + 0.5),
                1 / 16D, true, true, 0
            ));
            LaserRenderer_BC8.renderLaserStatic(new LaserData_BC8(
                FRAME,
                new Vec3(interpolatedPos.x, minMax.maxY + 0.5, interpolatedPos.z + 0.5),
                new Vec3(minMax.minX + 4 / 16D, minMax.maxY + 0.5, interpolatedPos.z + 0.5),
                1 / 16D, true, true, 0
            ));
            LaserRenderer_BC8.renderLaserStatic(new LaserData_BC8(
                FRAME_BOTTOM,
                new Vec3(interpolatedPos.x + 0.5, interpolatedPos.y + 1 + 4 / 16D, interpolatedPos.z + 0.5),
                new Vec3(interpolatedPos.x + 0.5, minMax.maxY + 0.5, interpolatedPos.z + 0.5),
                1 / 16D, true, true, 0
            ));
            LaserRenderer_BC8.renderLaserStatic(new LaserData_BC8(
                DRILL,
                new Vec3(interpolatedPos.x + 0.5, interpolatedPos.y + 1 + yOffset, interpolatedPos.z + 0.5),
                new Vec3(interpolatedPos.x + 0.5, interpolatedPos.y + yOffset, interpolatedPos.z + 0.5),
                1 / 16D, true, true, 0
            ));
        } else {
            LaserBoxRenderer.renderLaserBoxStatic(state.frameBox, BuildCraftLaserManager.STRIPES_WRITE, true);
        }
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
    public boolean shouldRender(TileQuarry tile, Vec3 cameraPosition) {
        return true;
    }

    /** Tiny helper since {@link Box#min()}/{@link Box#max()} return {@link net.minecraft.core.BlockPos}, and the
     * original code read {@code .getY()}/{@code .getZ()}/{@code .getX()} off them directly. */
    private static final class BlockPosMinMax {
        final double minX, minY, minZ, maxX, maxY, maxZ;

        BlockPosMinMax(BlockPos min, BlockPos max) {
            this.minX = min.getX();
            this.minY = min.getY();
            this.minZ = min.getZ();
            this.maxX = max.getX();
            this.maxY = max.getY();
            this.maxZ = max.getZ();
        }
    }

    public static class QuarryRenderState extends BlockEntityRenderState {
        Box frameBox;
        TileQuarry.TaskBreakBlock breakTask;
        Vec3 drillPos;
        Vec3 clientDrillPos;
        Vec3 prevClientDrillPos;
        Level level;
        float partialTicks;
    }
}
