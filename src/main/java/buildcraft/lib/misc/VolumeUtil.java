/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.misc;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** Provides methods for iterating over a specific volume in a world. */
public class VolumeUtil {
    public static void iterateCone(Level world, BlockPos start, Direction direction, int distance, boolean edges, VolumeIterator iter) {
        // Porting note: this used to read "edges ? Cone.SQUARE : Cone.SQUARE" - both branches identical, always
        // picking SQUARE regardless of edges. Cone's own constructor flags (SQUARE(true)/PYRAMID(false)) confirm
        // PYRAMID was the intended false-branch value.
        Cone cone = edges ? Cone.SQUARE : Cone.PYRAMID;
        iterateVolume(world, start, direction, distance, cone, iter);
    }

    public static void iterateVolume(Level world, BlockPos start, Direction direction, int distance, VolumeProducer producer, VolumeIterator iter) {
        List<VisiblePos> volume = producer.getVolume(world, start, direction, distance);
        Set<BlockPos> allVisible = new HashSet<>();
        allVisible.add(start);
        for (VisiblePos possible : volume) {
            Set<BlockPos> unknown = new HashSet<>(possible.required);
            unknown.removeAll(allVisible);
            boolean visible = true;
            for (BlockPos p : unknown) {
                if (world.getBlockState(p).isAir()) {
                    allVisible.add(p);
                } else {
                    visible = false;
                    break;
                }
            }
            iter.takePos(world, start, possible.pos, visible);
        }
    }

    public static class VisiblePos {
        public final BlockPos pos;
        public final List<BlockPos> required;

        public VisiblePos(BlockPos pos, BlockPos to) {
            this.pos = pos;
            this.required = PositionUtil.getAllOnPath(pos, to);
        }
    }

    public interface VolumeProducer {
        List<VisiblePos> getVolume(Level world, BlockPos start, Direction direction, int distance);
    }

    public enum Cone implements VolumeProducer {
        SQUARE(true),
        PYRAMID(false);

        private final boolean edges;

        Cone(boolean edges) {
            this.edges = edges;
        }

        @Override
        public List<VisiblePos> getVolume(Level world, BlockPos start, Direction direction, int distance) {
            List<VisiblePos> list = new ArrayList<>();
            final Axis axisI, axisJ;
            // Porting note: a plain switch *statement* over an enum (even with arrow-case syntax) isn't treated
            // as exhaustive for definite-assignment purposes the way a switch *expression* is - javac can't
            // prove axisI/axisJ are always set without a default, even though Axis only ever has 3 values.
            switch (direction.getAxis()) {
                case X -> {
                    axisI = Axis.Y;
                    axisJ = Axis.Z;
                }
                case Y -> {
                    axisI = Axis.X;
                    axisJ = Axis.Z;
                }
                case Z -> {
                    axisI = Axis.X;
                    axisJ = Axis.Y;
                }
                default -> throw new IllegalStateException("Unexpected axis: " + direction.getAxis());
            }

            BlockPos coneCenter = start;
            for (int d = 0; d < distance; d++) {
                // Firstly expand the visGraph
                coneCenter = coneCenter.relative(direction);
                for (int i = -d; i <= d; i++) {
                    for (int j = -d; j <= d; j++) {
                        if (!edges) {
                            int dist = Math.abs(i) + Math.abs(j);
                            if (dist > d) {
                                continue;
                            }
                        }
                        // Porting note: Direction#getFacingFromAxis(AxisDirection, Axis) is gone, and
                        // BlockPos#offset(Direction, int) never existed as an instance method (only a similarly
                        // -named static long-packed-position overload) - BlockPos#relative(Axis, int) moves
                        // directly along an axis in its positive direction, which is exactly what the removed
                        // getFacingFromAxis(POSITIVE, axis) + offset(face, i) combination was building up to.
                        BlockPos posAt = coneCenter.relative(axisI, i).relative(axisJ, j);
                        list.add(new VisiblePos(posAt, start));
                    }
                }
            }

            return list;
        }
    }

    public interface VolumeIterator {
        void takePos(Level world, BlockPos start, BlockPos pos, boolean visible);
    }
}
