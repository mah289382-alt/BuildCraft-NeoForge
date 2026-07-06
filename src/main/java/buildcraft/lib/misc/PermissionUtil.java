/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.misc;

import javax.annotation.Nullable;

import com.mojang.authlib.GameProfile;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

import buildcraft.api.core.IPlayerOwned;

/** Future class for checking to see if a given player can actually do something.
 *
 * <b>Porting note:</b> both TODOs that previously left {@code hasPermission}'s body as a no-op are now
 * implemented for real:
 * <ul>
 *   <li>"fire a forge block-break event if it's a break event" - confirmed via the real decompiled {@code
 *   ServerPlayerGameMode#destroyBlock} that ordinary player-driven block breaks (the vanilla pipeline) already
 *   fire {@code net.neoforged.neoforge.event.level.block.BreakBlockEvent} automatically via {@code
 *   CommonHooks#fireBlockBreak} - firing it again here would double-fire for that path. None of this class's
 *   three current call sites (confirmed by searching the whole codebase) actually represent a vanilla block
 *   break - they're item-use ({@code BlockMarkerPath}) and tile-to-tile/GUI permission checks ({@code
 *   TileBC_Neptune#canEditOther}/{@code #canPlayerEdit}). So firing the event here only matters for {@code
 *   PERM_DESTROY} checks coming from a *non-vanilla* break path (e.g. a BuildCraft machine programmatically
 *   destroying a block, bypassing {@code ServerPlayerGameMode} entirely) - implemented in the {@link Player}
 *   overload only, since that's the only one with both a live {@link Player} and a {@link Level} to fire a
 *   real event with.</li>
 *   <li>"check area - the player must be an OP if it's within spawn radius" - confirmed the real modern
 *   equivalent of 1.12's {@code WorldServer#isBlockProtected} is {@code MinecraftServer
 *   #isUnderSpawnProtection(ServerLevel, BlockPos, Player)} (the exact check {@code ServerPlayerGameMode} itself
 *   uses before allowing a break near spawn) - implemented the same way, again only where a live {@link Player}
 *   is available.</li>
 * </ul>
 * The {@code GameProfile}/{@code PermissionBlock}-only overloads don't have a live {@link Player} to check
 * spawn-protection/OP status against (a {@link GameProfile} or a stored {@link PermissionBlock} owner reference
 * represents who *owns* something, not someone currently performing an action) - for {@code GameProfile}, an
 * online {@link ServerPlayer} is resolved by UUID if possible and the same check applied; if the profile isn't
 * currently online, the check is skipped (matching the pre-existing behaviour of unconditionally allowing it,
 * since there's no live player to meaningfully apply spawn-protection to). For the {@code PermissionBlock}-only
 * overload (comparing two *stored* ownership references, e.g. "can this other tile edit this one"), there is no
 * concept of "the currently acting player" at all, so the area check intentionally remains a no-op there - this
 * isn't an unported gap, the concept just doesn't translate to that overload. */
public class PermissionUtil {
    // Just object types so that we can change these later without needing to change callers
    public static final Object PERM_VIEW = "buildcraft.view";
    public static final Object PERM_EDIT = "buildcraft.edit";
    public static final Object PERM_DESTROY = "buildcraft.destroy";

    private static final int MAX_INTERACT_DISTANCE = 8;
    private static final int MAX_INTERACT_DISTANCE_SQ = MAX_INTERACT_DISTANCE * MAX_INTERACT_DISTANCE;

    public static boolean hasPermission(Object type, PermissionBlock attempting, PermissionBlock target) {
        // No live acting player exists for a stored-ownership-vs-stored-ownership check - the spawn-protection/
        // OP-exemption concept doesn't apply here (see this class's own class javadoc).
        return true;
    }

    public static boolean hasPermission(Object type, GameProfile attempting, PermissionBlock target) {
        if (type == PERM_DESTROY || type == PERM_EDIT) {
            ServerPlayer onlinePlayer = resolveOnlinePlayer(target.level, attempting);
            if (onlinePlayer != null && isDeniedBySpawnProtection(target.level, target.pos, onlinePlayer)) {
                return false;
            }
        }
        return true;
    }

    public static boolean hasPermission(Object type, Player attempting, PermissionBlock target) {
        if (attempting.distanceToSqr(target.pos.getX(), target.pos.getY(), target.pos.getZ()) > MAX_INTERACT_DISTANCE_SQ) {
            return false;
        }

        if (type == PERM_DESTROY || type == PERM_EDIT) {
            if (isDeniedBySpawnProtection(target.level, target.pos, attempting)) {
                return false;
            }
            if (type == PERM_DESTROY && target.level != null && attempting instanceof ServerPlayer serverPlayer) {
                BlockState state = target.level.getBlockState(target.pos);
                BreakBlockEvent event =
                    CommonHooks.fireBlockBreak(target.level, serverPlayer.gameMode(), attempting, target.pos, state);
                if (event.isCanceled()) {
                    return false;
                }
            }
        }
        return true;
    }

    /** @return {@code true} if {@code player} is not exempt (not an OP) and {@code pos} falls within the
     *         server's spawn-protection radius - mirrors the exact check {@code ServerPlayerGameMode} itself
     *         performs before allowing a break near spawn. Always {@code false} if {@code level} is null (no
     *         world context available) or not a {@link ServerLevel} (e.g. called client-side). */
    private static boolean isDeniedBySpawnProtection(@Nullable Level level, BlockPos pos, Player player) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return false;
        }
        MinecraftServer server = serverLevel.getServer();
        return server != null && server.isUnderSpawnProtection(serverLevel, pos, player);
    }

    @Nullable
    private static ServerPlayer resolveOnlinePlayer(@Nullable Level level, GameProfile profile) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return null;
        }
        MinecraftServer server = serverLevel.getServer();
        return server == null ? null : server.getPlayerList().getPlayer(profile.id());
    }

    public static PermissionBlock createFrom(Level world, BlockPos pos) {
        BlockEntity tile = world.getBlockEntity(pos);
        IPlayerOwned owned = null;

        if (tile instanceof IPlayerOwned) {
            owned = (IPlayerOwned) tile;
        }

        return new PermissionBlock(owned, world, pos);
    }

    public static class PermissionBlock {
        public final IPlayerOwned owned;
        @Nullable
        public final Level level;
        public final BlockPos pos;

        public PermissionBlock(IPlayerOwned owned, @Nullable Level level, BlockPos pos) {
            this.owned = owned;
            this.level = level;
            this.pos = pos;
        }
    }
}
