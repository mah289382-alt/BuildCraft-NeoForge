/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.robotics.client.render;

import java.util.concurrent.TimeUnit;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.google.common.cache.RemovalNotification;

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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;


import buildcraft.api.properties.BuildCraftProperties;

import buildcraft.lib.client.model.MutableVertex;
import buildcraft.lib.client.sprite.DynamicTextureBC;
import buildcraft.lib.misc.WorldUtil;
import buildcraft.lib.misc.data.WorldPos;

import buildcraft.robotics.BCRoboticsBlocks;
import buildcraft.robotics.tile.TileZonePlanner;
import buildcraft.robotics.zone.ZonePlannerMapChunk;
import buildcraft.robotics.zone.ZonePlannerMapChunkKey;
import buildcraft.robotics.zone.ZonePlannerMapDataClient;

/** <b>Porting note:</b> the entire 1.12 immediate-mode draw path ({@code GlStateManager}/{@code OpenGlHelper}/
 * {@code RenderHelper}/{@code Tesselator}/{@code BufferBuilder#begin+setTranslation}) is gone, replaced by the
 * modern {@code BlockEntityRenderer<T, S>} render-state-extraction/{@code submit} split already established by
 * the already-ported {@code RenderMiningWell} (mirrored here exactly): heavy per-frame work (looking up/building
 * the dynamic minimap texture, which does real chunk-data lookups) happens once in
 * {@link #extractRenderState(TileZonePlanner, ZonePlannerRenderState, float, Vec3, ModelFeatureRenderer.CrumblingOverlay)},
 * and {@link #submit} just draws the already-resolved quad with camera-relative coordinates via a
 * {@link VertexConsumer}, the same {@link MutableVertex}-based quad-building helper already used by
 * {@code RenderPartCube}. {@code DynamicTextureBC#bindGlTexture}/{@code deleteGlTexture} are gone too - per its
 * own porting note, this now binds the texture by feeding {@code DynamicTextureBC#getLocation()} into a
 * {@code RenderType} (here, {@code RenderTypes.entityTranslucent(Identifier)} - the same factory
 * {@code RenderMiningWell} already uses for its tube, which accepts any texture location, not just the block
 * atlas) instead of a raw GL bind/delete pair; {@code TileBC_Neptune#getWorld/getPos} → {@code getLevel/
 * getBlockPos}. 1.12's global int dimension ID (still expected by the untouched {@link ZonePlannerMapChunkKey})
 * no longer exists, so {@link WorldUtil#getDimensionId(net.minecraft.world.level.Level)} (added alongside this
 * fix) derives a stable substitute from the dimension's {@link net.minecraft.resources.Identifier}. */

public class RenderZonePlanner
    implements BlockEntityRenderer<TileZonePlanner, RenderZonePlanner.ZonePlannerRenderState> {
    private static final Cache<WorldPos, DynamicTextureBC> TEXTURES = CacheBuilder.newBuilder()
        .expireAfterWrite(5, TimeUnit.MINUTES).removalListener(RenderZonePlanner::onRemove).build();
    private static final int TEXTURE_WIDTH = 10;
    private static final int TEXTURE_HEIGHT = 8;

    private static final double OFFSET = 0.001;
    private static final double MIN_X = 3 / 16D - OFFSET;
    private static final double MAX_X = 13 / 16D + OFFSET;
    private static final double MIN_Y = 5 / 16D - OFFSET;
    private static final double MAX_Y = 13 / 16D + OFFSET;
    private static final double MIN_Z = -OFFSET;
    private static final double MAX_Z = 1 + OFFSET;

    private static void onRemove(RemovalNotification<WorldPos, DynamicTextureBC> notification) {
        DynamicTextureBC texture = notification.getValue();
        if (texture != null) {
            texture.close();
        }
    }

    @Override
    public ZonePlannerRenderState createRenderState() {
        return new ZonePlannerRenderState();
    }

    @Override
    public void extractRenderState(
        TileZonePlanner tile, ZonePlannerRenderState state, float partialTicks, Vec3 cameraPosition,
        ModelFeatureRenderer.CrumblingOverlay breakProgress
    ) {
        BlockEntityRenderState.extractBase(tile, state, breakProgress);

        BlockState blockState = tile.getLevel().getBlockState(tile.getBlockPos());
        if (blockState.getBlock() != BCRoboticsBlocks.zonePlanner.get()) {
            state.texture = null;
            return;
        }
        Direction side = blockState.getValue(BuildCraftProperties.BLOCK_FACING).getOpposite();
        state.side = side;
        state.texture = getTexture(tile, side);
    }

    @Override
    public void submit(
        ZonePlannerRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector,
        CameraRenderState camera
    ) {
        DynamicTextureBC texture = state.texture;
        if (texture == null) {
            return;
        }
        texture.updateTexture();

        double ox = state.blockPos.getX() - camera.pos.x;
        double oy = state.blockPos.getY() - camera.pos.y;
        double oz = state.blockPos.getZ() - camera.pos.z;

        Vec3 min;
        Vec3 max;

        float minU = 0;
        float maxU = texture.getMaxU();
        float minV = 0;
        float maxV = texture.getMaxV();

        switch (state.side) {
            case NORTH:
                min = new Vec3(MIN_X, MIN_Y, MAX_Z);
                max = new Vec3(MAX_X, MAX_Y, MAX_Z);
                break;
            case EAST:
                min = new Vec3(MIN_Z, MIN_Y, MIN_X);
                max = new Vec3(MIN_Z, MAX_Y, MAX_X);
                break;
            case SOUTH:
                min = new Vec3(MIN_X, MIN_Y, MIN_Z);
                max = new Vec3(MAX_X, MAX_Y, MIN_Z);
                break;
            case WEST:
            default:
                min = new Vec3(MAX_Z, MIN_Y, MIN_X);
                max = new Vec3(MAX_Z, MAX_Y, MAX_X);
                break;
        }

        RenderType renderType = RenderTypes.entityTranslucent(texture.getLocation());
        MultiBufferSource.BufferSource bufferSource = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer vc = bufferSource.getBuffer(renderType);

        MutableVertex vertex = new MutableVertex();
        vertex.colouri(-1);
        vertex.lighti(0xF, 0xF);

        vertex.positiond(ox + min.x, oy + min.y, oz + min.z).texf(minU, minV).render(vc);
        vertex.positiond(ox + max.x, oy + min.y, oz + max.z).texf(maxU, minV).render(vc);
        vertex.positiond(ox + max.x, oy + max.y, oz + max.z).texf(maxU, maxV).render(vc);
        vertex.positiond(ox + min.x, oy + max.y, oz + min.z).texf(minU, maxV).render(vc);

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
    public boolean shouldRender(TileZonePlanner tile, Vec3 cameraPosition) {
        return true;
    }

    private static DynamicTextureBC getTexture(TileZonePlanner tile, Direction side) {
        if (TEXTURES.getIfPresent(new WorldPos(tile)) == null) {
            DynamicTextureBC texture = createTexture(tile, side);
            if (texture != null) {
                TEXTURES.put(new WorldPos(tile), texture);
            }
        }
        return TEXTURES.getIfPresent(new WorldPos(tile));
    }

    private static DynamicTextureBC createTexture(TileZonePlanner tile, Direction side) {
        DynamicTextureBC texture = new DynamicTextureBC(TEXTURE_WIDTH, TEXTURE_HEIGHT);
        for (int textureX = 0; textureX < TEXTURE_WIDTH; textureX++) {
            for (int textureY = 0; textureY < TEXTURE_HEIGHT; textureY++) {
                int posX;
                int posZ;
                int scale = 4;
                int offset1 = (textureX - TEXTURE_WIDTH / 2) * scale;
                int offset2 = (textureY - TEXTURE_HEIGHT / 2) * scale;
                switch (side) {
                    case NORTH:
                        posX = tile.getBlockPos().getX() + offset1;
                        posZ = tile.getBlockPos().getZ() - offset2;
                        break;
                    case EAST:
                        posX = tile.getBlockPos().getX() + offset2;
                        posZ = tile.getBlockPos().getZ() + offset1;
                        break;
                    case SOUTH:
                        posX = tile.getBlockPos().getX() + offset1;
                        posZ = tile.getBlockPos().getZ() + offset2;
                        break;
                    case WEST:
                    default:
                        posX = tile.getBlockPos().getX() - offset2;
                        posZ = tile.getBlockPos().getZ() + offset1;
                        break;
                }
                ChunkPos chunkPos = new ChunkPos(posX >> 4, posZ >> 4);
                texture.setColor(textureX, textureY, -1);
                ZonePlannerMapChunkKey key = new ZonePlannerMapChunkKey(
                    chunkPos, WorldUtil.getDimensionId(tile.getLevel()), tile.getZonePlannerLevel()
                );
                ZonePlannerMapChunk zonePlannerMapChunk =
                    ZonePlannerMapDataClient.INSTANCE.getChunk(tile.getLevel(), key);
                if (zonePlannerMapChunk != null) {
                    texture.setColor(textureX, textureY, zonePlannerMapChunk.getColour(posX, posZ) | 0xFF_00_00_00);
                } else {
                    return null;
                }
            }
        }
        return texture;
    }

    public static class ZonePlannerRenderState extends BlockEntityRenderState {
        Direction side = Direction.NORTH;
        DynamicTextureBC texture;
    }
}
