/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.misc;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.mojang.authlib.GameProfile;

import net.minecraft.world.entity.player.Player;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import buildcraft.api.core.BCLog;
import buildcraft.api.core.IFakePlayerProvider;

import buildcraft.lib.fake.FakePlayerBC;

public enum FakePlayerProvider implements IFakePlayerProvider {
    INSTANCE;

    /** The default {@link GameProfile} to use if a tile entity cannot determine its real owner. Most of the time this
     * shouldn't be necessary, as we should be able to get a {@link GameProfile} from all {@link Player}'s that
     * place or create tiles/robots */
    @Deprecated
    public static final GameProfile NULL_PROFILE;

    static {
        UUID id = UUID.nameUUIDFromBytes("buildcraft.core".getBytes(StandardCharsets.UTF_8));
        NULL_PROFILE = new GameProfile(id, "[BuildCraft]");
    }

    private final Map<GameProfile, FakePlayerBC> players = new HashMap<>();

    @Override
    @Deprecated
    public FakePlayerBC getBuildCraftPlayer(ServerLevel world) {
        return getFakePlayer(world, NULL_PROFILE, BlockPos.ZERO);
    }

    @Override
    public FakePlayerBC getFakePlayer(ServerLevel world, GameProfile profile) {
        return getFakePlayer(world, profile, BlockPos.ZERO);
    }

    @Override
    // Porting note: ServerLevel (-> Level) implements AutoCloseable in NeoForge now, but every ServerLevel
    // reaching this method is a borrowed reference (the live game world, owned by the server) - never something
    // we open or are responsible for closing, so the IDE's try-with-resources suggestion doesn't apply here.
    @SuppressWarnings("resource")
    public FakePlayerBC getFakePlayer(ServerLevel world, GameProfile profile, BlockPos pos) {
        if (profile == null) {
            BCLog.logger.warn("[lib.fake] Null GameProfile! This is a bug!", new IllegalArgumentException());
            profile = NULL_PROFILE;
        }
        // Porting note: Entity no longer exposes a settable world/posX/posY/posZ - FakePlayer binds its
        // ServerLevel at construction (see its own constructor) with no public way to re-home it to a
        // different level afterward, so a cached instance for a different level gets replaced with a fresh one
        // rather than mutated in place. Position is set via the modern setPos(double, double, double).
        FakePlayerBC player = players.get(profile);
        if (player == null || player.level() != world) {
            player = new FakePlayerBC(world, profile);
            players.put(profile, player);
        }
        player.setPos(pos.getX(), pos.getY(), pos.getZ());
        return player;
    }

    @SuppressWarnings("resource") // see getFakePlayer's note - a borrowed ServerLevel reference, not ours to close
    public void unloadWorld(ServerLevel world) {
        players.values().removeIf(entry -> entry.level() == world);
    }
}
