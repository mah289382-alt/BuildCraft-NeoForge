/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.core.marker;

import java.util.List;

import com.mojang.serialization.Codec;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedDataType;

import buildcraft.lib.BCLib;
import buildcraft.lib.marker.MarkerSavedData;

/** <b>Porting note:</b> {@code WorldSavedData} -> {@code SavedData}/{@code SavedDataType} (codec-based), following
 * the pattern in {@code WorldSavedDataVolumeBoxes}. The {@code String name} constructors are gone (the no-arg
 * super constructor is used directly), and {@code world.getPerWorldStorage().getOrLoadData/setData} is replaced by
 * {@code ((ServerLevel) world).getDataStorage().computeIfAbsent(TYPE)}. */
public class PathSavedData extends MarkerSavedData<PathSubCache, PathConnection> {
    public static final String NAME = "buildcraft_marker_path";

    /** <b>Porting note:</b> {@code writeToNBT(CompoundTag)} mutates-and-returns the tag it's given (matching
     * {@code MarkerSavedData}'s own shape) rather than building one of its own - {@code PathSavedData::writeToNBT}
     * doesn't fit {@code Function<PathSavedData, CompoundTag>} as a bare method reference (it'd need an extra
     * {@code CompoundTag} argument to write into), so a lambda supplies a fresh one explicitly instead. */
    public static final Codec<PathSavedData> CODEC = CompoundTag.CODEC.xmap(nbt -> {
        PathSavedData data = new PathSavedData();
        data.readFromNBT(nbt);
        return data;
    }, data -> data.writeToNBT(new CompoundTag()));

    public static final SavedDataType<PathSavedData> TYPE = new SavedDataType<>(
        Identifier.fromNamespaceAndPath(BCLib.MODID, NAME),
        PathSavedData::new,
        CODEC,
        DataFixTypes.LEVEL
    );

    public void loadInto(PathSubCache subCache) {
        setCache(subCache);
        for (BlockPos p : markerPositions) {
            subCache.loadMarker(p, null);
        }
        for (List<BlockPos> list : markerConnections) {
            subCache.addConnection(new PathConnection(subCache, list));
        }
    }

    public static PathSavedData get(Level world) {
        return ((ServerLevel) world).getDataStorage().computeIfAbsent(TYPE);
    }
}
