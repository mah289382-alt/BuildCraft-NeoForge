/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.world;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * <b>Porting note (Forge 1.12.2 -> NeoForge 1.21+):</b> {@code net.minecraft.world.IWorldEventListener} and
 * {@code Level#addEventListener}/{@code removeEventListener} no longer exist. This is now a small functional
 * interface for {@link WorldEventListeners}, which dispatches {@code BlockEvent.NeighborNotifyEvent} to registered
 * listeners as a replacement for the old {@code notifyBlockUpdate} callback. Only {@code world}/{@code pos} are
 * preserved, since none of BuildCraft's listeners used the old/new state or flags arguments.
 */
@FunctionalInterface
public interface WorldEventListenerAdapter {
    void notifyBlockUpdate(Level world, BlockPos pos);
}
