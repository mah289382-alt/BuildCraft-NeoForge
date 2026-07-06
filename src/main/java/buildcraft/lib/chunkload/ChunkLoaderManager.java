/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.chunkload;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;

import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import net.neoforged.neoforge.common.world.chunk.TicketHelper;

import buildcraft.api.core.BCLog;

import buildcraft.lib.BCLibConfig;

/**
 * Manages BuildCraft chunk loading (force-loading chunks for quarries, pumps, etc.).
 *
 * <p><b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b>
 * <ul>
 *   <li>{@code ForgeChunkManager.Ticket} system is completely replaced.</li>
 *   <li>New API: {@link TicketController} — registered once via {@link RegisterTicketControllersEvent}
 *       on the mod event bus; then {@code controller.forceChunk(ServerLevel, BlockPos owner, chunkX, chunkZ, add, forceSpawning)}
 *       is called to force/unforce individual chunks.</li>
 *   <li>No more per-tile {@code Ticket} objects — the controller tracks all tickets by owner {@code BlockPos}.</li>
 *   <li>{@code rebindTickets} callback ({@code ForgeChunkManager.setForcedChunkLoadingCallback}) is replaced
 *       by providing a {@link net.neoforged.neoforge.common.world.chunk.LoadingValidationCallback} to
 *       {@link TicketController} — this fires when a level first loads to validate still-active tickets.</li>
 *   <li>{@code BlockEntity} → {@code BlockEntity}, {@code tile.getWorld()} → {@code tile.getLevel()},
 *       {@code tile.getPos()} → {@code tile.getBlockPos()}.</li>
 *   <li>{@code world.getBlockEntity(pos)} → {@code level.getBlockEntity(pos)}.</li>
 *   <li>NBT ticket metadata (used to persist pos across server restarts) is now handled automatically by
 *       the {@link TicketController} serialization — no manual {@code ticket.getModData()} needed.</li>
 * </ul>
 */
public class ChunkLoaderManager {

    /** The identifier for BC's chunk-loading ticket controller. */
    private static final Identifier CONTROLLER_ID = Identifier.fromNamespaceAndPath("buildcraftlib", "chunkload");

    /**
     * The ticket controller. Registered in {@link #onRegisterTicketControllers(RegisterTicketControllersEvent)}.
     * Non-null after that event fires.
     */
    private static TicketController CONTROLLER;

    /**
     * Registers BC's ticket controller. Wire to {@link RegisterTicketControllersEvent} on the mod event bus.
     *
     * <p>Example (in BCLib mod constructor):
     * <pre>{@code
     *   modBus.addListener(ChunkLoaderManager::onRegisterTicketControllers);
     * }</pre>
     */
    public static void onRegisterTicketControllers(RegisterTicketControllersEvent event) {
        CONTROLLER = new TicketController(CONTROLLER_ID, ChunkLoaderManager::validateTickets);
        event.register(CONTROLLER);
    }

    /**
     * Called by NeoForge when a level loads, to validate whether saved tickets are still valid.
     * Mirrors the old {@code ForgeChunkManager.setForcedChunkLoadingCallback} callback.
     */
    private static void validateTickets(ServerLevel level, TicketHelper ticketHelper) {
        if (BCLibConfig.chunkLoadingLevel == BCLibConfig.ChunkLoaderLevel.NONE) {
            // Discard everything
            ticketHelper.getBlockTickets().forEach((pos, chunks) -> ticketHelper.removeAllTickets(pos));
            return;
        }
        ticketHelper.getBlockTickets().forEach((ownerPos, chunkSet) -> {
            BlockEntity tile = level.getBlockEntity(ownerPos);
            // Tickets are retained automatically unless we explicitly remove them here, so only the
            // "no longer valid" branch needs a body.
            if (!(tile instanceof IChunkLoadingTile loadingTile && canLoadFor(loadingTile))) {
                ticketHelper.removeAllTickets(ownerPos);
            }
        });
    }

    /**
     * Should be called in {@link BlockEntity#onLoad()} (replaces old {@code BlockEntity#validate()}) when a
     * tile entity that might do chunk-loading is loaded. Checks config and forces/releases as appropriate.
     */
    public static <T extends BlockEntity & IChunkLoadingTile> void loadChunksForTile(T tile) {
        if (!canLoadFor(tile)) {
            releaseChunksFor(tile);
            return;
        }
        updateChunksFor(tile);
    }

    /** Releases all forced chunks for the given tile. */
    public static <T extends BlockEntity & IChunkLoadingTile> void releaseChunksFor(T tile) {
        if (CONTROLLER == null || !(tile.getLevel() instanceof ServerLevel serverLevel)) return;
        Set<ChunkPos> chunks = getChunksToLoad(tile);
        for (ChunkPos pos : chunks) {
            CONTROLLER.forceChunk(serverLevel, tile.getBlockPos(), pos.x(), pos.z(), false, false);
        }
    }

    private static <T extends BlockEntity & IChunkLoadingTile> void updateChunksFor(T tile) {
        if (CONTROLLER == null || !(tile.getLevel() instanceof ServerLevel serverLevel)) return;
        Set<ChunkPos> chunks = getChunksToLoad(tile);
        for (ChunkPos pos : chunks) {
            // forceChunk returns whether the forced-chunk set *changed* - false just means the ticket was
            // already present (normal when a tile re-registers on chunk load), not a failure.
            CONTROLLER.forceChunk(serverLevel, tile.getBlockPos(), pos.x(), pos.z(), true, false);
        }
    }

    /** Returns all chunks that should be loaded for the given tile (tile's own chunk + additional). */
    public static <T extends BlockEntity & IChunkLoadingTile> Set<ChunkPos> getChunksToLoad(T tile) {
        Set<ChunkPos> chunksToLoad = tile.getChunksToLoad();
        Set<ChunkPos> chunkPoses = new HashSet<>(chunksToLoad != null ? chunksToLoad : Collections.emptyList());
        chunkPoses.add(ChunkPos.containing(tile.getBlockPos()));
        return chunkPoses;
    }

    private static boolean canLoadFor(IChunkLoadingTile tile) {
        return BCLibConfig.chunkLoadingLevel.canLoad(tile.getLoadType());
    }
}
