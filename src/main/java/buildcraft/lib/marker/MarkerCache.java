/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.marker;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import buildcraft.api.core.BCDebugging;
import buildcraft.api.core.BCLog;

/**
 * <b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b>
 * <ul>
 *   <li>{@code ServerPlayer} → {@code ServerPlayer}</li>
 *   <li>{@code Level} → {@code Level}</li>
 *   <li>{@code world.isClientSide()} → {@code level.isClientSide()}</li>
 *   <li>{@code world.provider.getDimension()} (int) → {@code level.dimension()} ({@code ResourceKey<Level>})
 *       — map key type changed from {@code Integer} to {@code ResourceKey<Level>}</li>
 *   <li>{@code Loader.instance().hasReachedState(LoaderState.POSTINITIALIZATION)} → boolean flag
 *       {@code postInitDone}</li>
 *   <li>{@code Loader.instance().activeModContainer().getModId()} → not available outside FML event context;
 *       logging simplified to not include mod ID</li>
 * </ul>
 */
public abstract class MarkerCache<S extends MarkerSubCache<?>> {
    public static final boolean DEBUG = BCDebugging.shouldDebugLog("lib.markers");
    public static final List<MarkerCache<?>> CACHES = new ArrayList<>();

    // Replaces Loader.instance().hasReachedState(LoaderState.POSTINITIALIZATION)
    private static boolean postInitDone = false;

    public final String name;

    // Keyed by dimension ResourceKey<Level> instead of old integer dimension ID
    private final Map<ResourceKey<Level>, S> cacheClient = new ConcurrentHashMap<>();
    private final Map<ResourceKey<Level>, S> cacheServer = new ConcurrentHashMap<>();

    public MarkerCache(String name) {
        this.name = name;
    }

    public static void registerCache(MarkerCache<?> cache) {
        if (postInitDone) {
            throw new IllegalStateException("Registered too late!");
        }
        CACHES.add(cache);
        if (DEBUG) {
            BCLog.logger.info("[lib.markers] Registered a cache " + cache.name + " with an ID of " + (CACHES.size() - 1));
        }
    }

    public static void postInit() {
        postInitDone = true;
        if (DEBUG) {
            BCLog.logger.info("[lib.markers] Sorted list of cache types:");
            for (int i = 0; i < CACHES.size(); i++) {
                final MarkerCache<?> cache = CACHES.get(i);
                BCLog.logger.info("  " + i + " = " + cache.name);
            }
            BCLog.logger.info("[lib.markers] Total of " + CACHES.size() + " cache types");
        }
    }

    public static void onPlayerJoinWorld(ServerPlayer player) {
        for (MarkerCache<?> cache : CACHES) {
            Level world = player.level();
            cache.getSubCache(world).onPlayerJoinWorld(player);
        }
    }

    public static void onWorldUnload(Level world) {
        for (MarkerCache<?> cache : CACHES) {
            cache.onWorldUnloadImpl(world);
        }
    }

    private void onWorldUnloadImpl(Level world) {
        Map<ResourceKey<Level>, S> cache = world.isClientSide() ? cacheClient : cacheServer;
        ResourceKey<Level> key = world.dimension();
        cache.remove(key);
    }

    protected abstract S createSubCache(Level world);

    public S getSubCache(Level world) {
        Map<ResourceKey<Level>, S> cache = world.isClientSide() ? cacheClient : cacheServer;
        ResourceKey<Level> key = world.dimension();
        return cache.computeIfAbsent(key, k -> createSubCache(world));
    }
}
