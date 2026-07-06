/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.transport.pipe;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import buildcraft.api.transport.pipe.ICustomPipeConnection;

public enum DefaultPipeConnection implements ICustomPipeConnection {
    INSTANCE;

    // Porting note: BlockState#getCollisionBoundingBox(Level, BlockPos) (returning a nullable AABB directly) is
    // gone - the real modern equivalent is getCollisionShape(BlockGetter, BlockPos), returning a VoxelShape
    // (never null, but can be empty via Shapes.empty()) - #bounds() resolves it back to an AABB.
    @Override
    public float getExtension(Level world, BlockPos pos, Direction face, BlockState state) {
        VoxelShape shape = state.getCollisionShape(world, pos);
        if (shape.isEmpty()) {
            return 0;
        }
        AABB bb = shape.bounds();

        return switch (face) {
            case DOWN -> (float) bb.minY;
            case UP -> 1 - (float) bb.maxY;
            case NORTH -> (float) bb.minZ;
            case SOUTH -> 1 - (float) bb.maxZ;
            case WEST -> (float) bb.minX;
            case EAST -> 1 - (float) bb.maxX;
        };
    }
}
