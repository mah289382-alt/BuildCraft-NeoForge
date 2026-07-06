/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.transport;

import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.client.event.TextureAtlasStitchedEvent;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import buildcraft.transport.client.render.PipeWireRenderer;
import buildcraft.transport.net.PipeItemMessageQueue;
import buildcraft.transport.wire.WorldSavedDataWireSystems;

/** <b>Porting note:</b> {@code TickEvent.WorldTickEvent}/{@code ServerTickEvent} (1.12, on {@code
 * NeoForge.EVENT_BUS}) -&gt; the real modern split confirmed via the decompiled {@code event.tick} package:
 * {@code LevelTickEvent.Post} (fired once per level per tick, both client and server levels - matches the
 * original's own {@code !event.world.isClientSide()} guard) and {@code ServerTickEvent.Post} (fired once per
 * server tick, matching the original's intent exactly). {@code event.world} -&gt; {@code event.getLevel()}/
 * {@code getPlayer().level()}. {@code World#getMinecraftServer()} -&gt; an {@code instanceof ServerLevel} check
 * (only a {@code ServerLevel} has a server to query). {@code ChunkWatchEvent} (1.12, one concrete event type)
 * is now abstract with {@code Watch}/{@code Sent}/{@code UnWatch} subtypes - {@code Watch} (a player starting to
 * watch a chunk) matches the original's "track players watching this chunk's wire systems" intent.
 * {@code TextureStitchEvent.Post} doesn't exist - confirmed renamed to {@code TextureAtlasStitchedEvent} (fired
 * after stitching, same as {@code .Post} was) - and confirmed via its own javadoc that it fires on the
 * *mod*-specific event bus, not {@code NeoForge.EVENT_BUS}, so it's wired up via an explicit
 * {@code modBus.addListener(...)} call from {@code BCTransport}'s constructor instead of {@code @SubscribeEvent}
 * here (this enum is otherwise registered to {@code NeoForge.EVENT_BUS} for the rest of its events).
 * {@code BlockEvent.PlaceEvent}/{@code BreakEvent} don't exist any more either (no generic "any block placed/
 * broken" event remains - only narrower replacements like {@code EntityPlaceEvent}/{@code
 * BlockToolModificationEvent} for specific cases) - both handlers here were already empty no-op stubs (their
 * cancel calls were commented out) with zero real behaviour, so they're dropped entirely rather than ported. */
public enum BCTransportEventDist {
    INSTANCE;

    @SubscribeEvent
    public void onWorldTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level) {
            WorldSavedDataWireSystems.get(level).tick();
        }
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        PipeItemMessageQueue.serverTick();
    }

    @SubscribeEvent
    public void onChunkWatch(ChunkWatchEvent.Watch event) {
        WorldSavedDataWireSystems.get(event.getPlayer().level()).changedPlayers.add(event.getPlayer());
    }


    public void onTextureStitch(TextureAtlasStitchedEvent event) {
        PipeWireRenderer.clearWireCache();
    }
}
