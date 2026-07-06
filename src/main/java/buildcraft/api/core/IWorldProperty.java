/** Copyright (c) 2011-2015, SpaceToad and the BuildCraft Team http://www.mod-buildcraft.com
 *
 * The BuildCraft API is distributed under the terms of the MIT License. Please check the contents of the license, which
 * should be located as "LICENSE.API" in the BuildCraft source code distribution. */
package buildcraft.api.core;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * <b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b>
 * <ul>
 *   <li>{@code Level} → {@code Level}</li>
 *   <li>{@code net.minecraft.util.math.BlockPos} → {@code net.minecraft.core.BlockPos}</li>
 * </ul>
 */
public interface IWorldProperty {
    boolean get(Level world, BlockPos pos);

    void clear();
}
