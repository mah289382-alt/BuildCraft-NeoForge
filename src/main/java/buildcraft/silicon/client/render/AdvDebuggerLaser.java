/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.silicon.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;


import buildcraft.api.properties.BuildCraftProperties;

import buildcraft.lib.client.render.DetachedRenderer;
import buildcraft.lib.debug.DebugRenderHelper;
import buildcraft.lib.misc.VolumeUtil;

import buildcraft.silicon.BCSiliconBlocks;
import buildcraft.silicon.tile.TileLaser;

public class AdvDebuggerLaser implements DetachedRenderer.IDetachedRenderer {
    private static final int COLOUR_VISIBLE = 0xFF_99_FF_99;
    private static final int COLOUR_NOT_VISIBLE = 0xFF_11_11_99;

    private final BlockPos pos;
    private final Direction face;

    // Porting note: TileEntity#getPos() was renamed to getBlockPos(). BlockEntity#getLevel() is @Nullable (a tile
    // not currently in a loaded level has none) - treat that the same way as "no facing" below.
    public AdvDebuggerLaser(TileLaser tile) {
        pos = tile.getBlockPos();
        BlockState state = tile.getLevel() == null ? null : tile.getLevel().getBlockState(pos);
        // Porting note: BCSiliconBlocks#laser is a DeferredBlock<BlockLaser> (a registry holder), not a Block
        // itself - compare against its real block instance via #get().
        face = state != null && state.getBlock() == BCSiliconBlocks.laser.get()
            ? state.getValue(BuildCraftProperties.BLOCK_FACING_6)
            : null;
    }

    // Porting note: the old GL11/Tesselator/BufferBuilder immediate-mode rendering API is gone entirely. The
    // modern replacement (matching the established RenderArchitectTables/LaserCompiledList convention) is to
    // pull a VertexConsumer from Minecraft.getInstance().renderBuffers().bufferSource() for a chosen RenderType,
    // submit to it, then end the batch. DebugRenderHelper#renderSmallCuboid's own javadoc names
    // RenderTypes#debugQuads() as the intended render type for this kind of debug quad drawing.

    @Override
    public void render(Player player, float partialTicks) {
        if (pos == null || face == null) {
            return;
        }
        RenderType renderType = RenderTypes.debugQuads();
        MultiBufferSource.BufferSource bufferSource = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer vc = bufferSource.getBuffer(renderType);
        VolumeUtil.iterateCone(player.level(), pos, face, 6, true, (unusedWorld, unusedStart, p, visible) -> {
            int colour = visible ? COLOUR_VISIBLE : COLOUR_NOT_VISIBLE;
            DebugRenderHelper.renderSmallCuboid(vc, p, colour);
        });
        bufferSource.endBatch(renderType);
    }
}
