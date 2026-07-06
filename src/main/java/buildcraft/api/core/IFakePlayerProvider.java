/**
 * Copyright (c) 2011-2015, SpaceToad and the BuildCraft Team http://www.mod-buildcraft.com
 * <p>
 * The BuildCraft API is distributed under the terms of the MIT License. Please check the contents of the license, which
 * should be located as "LICENSE.API" in the BuildCraft source code distribution.
 */
package buildcraft.api.core;

import com.mojang.authlib.GameProfile;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * <b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b>
 * <ul>
 *   <li>{@code ServerLevel} → {@code ServerLevel}</li>
 *   <li>{@code net.minecraft.util.math.BlockPos} → {@code net.minecraft.core.BlockPos}</li>
 *   <li>{@code net.minecraftforge.common.util.FakePlayer} → {@code net.neoforged.neoforge.common.util.FakePlayer}</li>
 * </ul>
 */
public interface IFakePlayerProvider {
    /**
     * Returns the generic buildcraft fake player. Note that you shouldn't use this anymore, as you should store the
     * UUID of the real player who created the block or entity that calls this.
     */
    @Deprecated
    FakePlayer getBuildCraftPlayer(ServerLevel world);

    /**
     * @param world
     * @param profile The owner's profile.
     * @return A fake player that can be used IN THE CURRENT METHOD CONTEXT ONLY! This will cause problems if this
     * player is left around as it holds a reference to the world object.
     */
    FakePlayer getFakePlayer(ServerLevel world, GameProfile profile);

    /**
     * @param world
     * @param profile The owner's profile.
     * @param pos
     * @return A fake player that can be used IN THE CURRENT METHOD CONTEXT ONLY! This will cause problems if this
     * player is left around as it holds a reference to the world object.
     */
    FakePlayer getFakePlayer(ServerLevel world, GameProfile profile, BlockPos pos);
}
