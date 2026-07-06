/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.path.task;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** <b>Porting note:</b> 1.12's {@code Material} block-classification system is gone. "Is this a liquid" is now
 * checked via {@code BlockState#getFluidState()} being non-empty, and {@code Block#isPassable} (can an entity
 * walk through this block) is replaced by the real modern equivalent, {@code BlockState#isPathfindable}, which
 * this calls with {@link PathComputationType#LAND} since this is ordinary ground-level traversal. */
public enum EnumTraversalExpense {
    AIR((byte) 1),
    FLUID((byte) 3),
    /** If you *must* find a path then you can use this, but this isn't included in any of the graphs. */
    SOLID((byte) -1);

    public final byte expense;

    EnumTraversalExpense(byte expense) {
        this.expense = expense;
    }

    public static EnumTraversalExpense getFor(Level world, BlockPos pos) {
        return getFor(world, pos, world.getBlockState(pos));
    }

    public static EnumTraversalExpense getFor(Level world, BlockPos pos, BlockState state) {
        if (state.isAir()) {
            return AIR;
        }
        if (!state.getFluidState().isEmpty()) {
            return FLUID;
        }
        if (state.isPathfindable(PathComputationType.LAND)) {
            return AIR;
        }
        return SOLID;
    }
}
