/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.world;

import java.util.ArrayList;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * <b>Porting note (Forge 1.12.2 -> NeoForge 1.21+):</b> Replacement for the old
 * {@code Level#addEventListener}/{@code removeEventListener}/{@code IWorldEventListener.notifyBlockUpdate}
 * mechanism (removed from modern MC). Listeners register themselves per-{@link Level} here, and are notified via
 * {@link BlockEvent.NeighborNotifyEvent}, which fires for the position of any block update that triggers a
 * neighbor-notify (the same default flag used by {@code setBlockState} that drove the original notifications).
 *
 * <p>Registered once with {@code NeoForge.EVENT_BUS} from {@code BCLib}.
 */
public class WorldEventListeners {
    private static final Map<Level, Set<WorldEventListenerAdapter>> LISTENERS = new WeakHashMap<>();

    public static void register(Level world, WorldEventListenerAdapter listener) {
        LISTENERS.computeIfAbsent(world, w -> new CopyOnWriteArraySet<>()).add(listener);
    }

    public static void unregister(Level world, WorldEventListenerAdapter listener) {
        Set<WorldEventListenerAdapter> set = LISTENERS.get(world);
        if (set != null) {
            set.remove(listener);
        }
    }

    @SubscribeEvent
    public static void onNeighborNotify(BlockEvent.NeighborNotifyEvent event) {
        LevelAccessor level = event.getLevel();
        if (!(level instanceof Level world)) {
            return;
        }
        Set<WorldEventListenerAdapter> set = LISTENERS.get(world);
        if (set == null || set.isEmpty()) {
            return;
        }
        BlockPos pos = event.getPos();
        for (WorldEventListenerAdapter listener : new ArrayList<>(set)) {
            listener.notifyBlockUpdate(world, pos);
        }
    }
}
