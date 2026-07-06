/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.chunkload;

import java.util.HashSet;
import java.util.Set;

import javax.annotation.Nullable;

import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;

import buildcraft.lib.BCLibConfig;
import buildcraft.lib.BCLibConfig.ChunkLoaderLevel;

/**
 * This should be implemented by {@link BlockEntity}s that wish to be chunkloaded by BuildCraft lib.
 *
 * <p><b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b>
 * <ul>
 *   <li>{@code BlockEntity} → {@code BlockEntity}</li>
 *   <li>{@code Direction.HORIZONTALS} → {@code Direction.Plane.HORIZONTAL} (an {@code Iterable<Direction>})</li>
 *   <li>{@code pos.relative(face)} → {@code pos.relative(face)}</li>
 *   <li>{@code BlockEntity#getPos()} → {@code BlockEntity#getBlockPos()}</li>
 * </ul>
 */
public interface IChunkLoadingTile {
    /** @return The chunkloading type, or null if this tile doesn't want to be chunkloaded. */
    @Nullable
    default LoadType getLoadType() {
        return LoadType.SOFT;
    }

    /**
     * Gets a list of all the ADDITIONAL chunks to load.
     *
     * <p>The default implementation returns neighbouring chunks if this block is on a chunk boundary.
     *
     * @return A set of all the additional chunks to load, optionally including the {@link ChunkPos} that this tile is
     *         contained within. If the return value is null then only the chunk containing this block will be
     *         chunkloaded.
     */
    @Nullable
    default Set<ChunkPos> getChunksToLoad() {
        BlockPos pos = ((BlockEntity) this).getBlockPos();
        Set<ChunkPos> chunkPoses = new HashSet<>(4);
        for (Direction face : Direction.Plane.HORIZONTAL) {
            chunkPoses.add(ChunkPos.containing(pos.relative(face)));
        }
        return chunkPoses;
    }

    enum LoadType {
        /**
         * Softly attempt to chunkload this. If {@link BCLibConfig#chunkLoadingType} is
         * {@link ChunkLoaderLevel#STRICT_TILES} or {@link ChunkLoaderLevel#NONE} then it won't be loaded.
         */
        SOFT,
        /**
         * If {@link BCLibConfig#chunkLoadingType} is {@link ChunkLoaderLevel#NONE} then it won't be loaded.
         * Generally this should only be enabled for machines designed to operate far from a player's territory
         * (e.g. quarry, pump).
         */
        HARD
    }
}
