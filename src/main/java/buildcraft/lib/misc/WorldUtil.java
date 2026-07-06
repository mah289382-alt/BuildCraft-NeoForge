/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.misc;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ServerLevelData;

public class WorldUtil {
    // Porting note: Level#getWorldInfo() is gone - the modern equivalent is getLevelData(), but that returns
    // the base LevelData interface, which doesn't expose getGameType() (only ServerLevelData, a server-only
    // subtype, does - game type is server-authoritative data). Narrowed accordingly, since this is being asked
    // of a generic Level that could be a client level.
    public static boolean isWorldCreative(Level world) {
        return world.getLevelData() instanceof ServerLevelData serverLevelData && serverLevelData.getGameType().isCreative();
    }

    /** @return A stable int derived from the level's dimension, for code that still needs an int dimension ID
     *         (1.12's global int dimension IDs are gone - dimensions are now arbitrary {@code ResourceKey<Level>}s).
     *         Matches the convention already established by {@code GuiZonePlanner}'s own (now-shared) helper:
     *         the vanilla overworld/nether/end values, collapsing every other dimension to 0. */
    public static int getDimensionId(Level world) {
        ResourceKey<Level> dim = world.dimension();
        if (dim == Level.NETHER) return -1;
        if (dim == Level.END) return 1;
        return 0;
    }
}
