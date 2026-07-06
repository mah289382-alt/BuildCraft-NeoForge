/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.marker;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.saveddata.SavedData;

import buildcraft.api.core.BCLog;

import buildcraft.lib.misc.NBTUtilBC;

/**
 * <b>Porting note (Forge 1.12.2 -> NeoForge 1.21+):</b> {@code WorldSavedData} (named-{@code MapStorage} based) ->
 * {@link SavedData} (codec-based, via {@code SavedDataType}). The {@code String name} constructor parameter is gone
 * -- each concrete subclass ({@code PathSavedData}/{@code VolumeSavedData}) instead declares its own {@code Codec}/
 * {@code SavedDataType} wrapping {@link #writeToNBT(CompoundTag)}/{@link #readFromNBT(CompoundTag)}, following the
 * pattern established in {@code WorldSavedDataVolumeBoxes}. {@code ListTag#appendTag}/{@code #tagCount} ->
 * {@code ListTag#add}/{@code #size} ({@link ListTag} now extends {@code AbstractList<Tag>}), and
 * {@code nbt.get("k")} -> {@code nbt.getListOrEmpty("k")}.
 */
public abstract class MarkerSavedData<S extends MarkerSubCache<C>, C extends MarkerConnection<C>> extends SavedData {
    protected static final boolean DEBUG_FULL = MarkerSubCache.DEBUG_FULL;

    protected final List<BlockPos> markerPositions = new ArrayList<>();
    protected final List<List<BlockPos>> markerConnections = new ArrayList<>();
    private S subCache;

    public void readFromNBT(CompoundTag nbt) {
        markerPositions.clear();
        markerConnections.clear();

        ListTag positionList = nbt.getListOrEmpty("positions");
        for (int i = 0; i < positionList.size(); i++) {
            markerPositions.add(NBTUtilBC.readBlockPos(positionList.get(i)));
        }

        ListTag connectionList = nbt.getListOrEmpty("connections");
        for (int i = 0; i < connectionList.size(); i++) {
            ListTag innerList = (ListTag) connectionList.get(i);
            List<BlockPos> inner = new ArrayList<>();
            markerConnections.add(inner);
            for (int j = 0; j < innerList.size(); j++) {
                inner.add(NBTUtilBC.readBlockPos(innerList.get(j)));
            }
        }

        if (DEBUG_FULL) {
            BCLog.logger.info("[lib.marker.full] Reading from NBT");
            BCLog.logger.info("[lib.marker.full]  - Positions:");
            for (BlockPos pos : markerPositions) {
                BCLog.logger.info("[lib.marker.full]   - " + pos);
            }
            BCLog.logger.info("[lib.marker.full]  - Connections:");
            for (List<BlockPos> list : markerConnections) {
                BCLog.logger.info("[lib.marker.full]   - Single Connection:");
                for (BlockPos pos : list) {
                    BCLog.logger.info("[lib.marker.full]     - " + pos);
                }
            }
        }
    }

    public CompoundTag writeToNBT(CompoundTag nbt) {
        markerPositions.clear();
        markerConnections.clear();

        markerPositions.addAll(subCache.getAllMarkers());
        for (C connection : subCache.getConnections()) {
            markerConnections.add(new ArrayList<>(connection.getMarkerPositions()));
        }

        ListTag positionList = new ListTag();
        for (BlockPos p : markerPositions) {
            positionList.add(NBTUtilBC.writeBlockPos(p));
        }
        nbt.put("positions", positionList);

        ListTag connectionList = new ListTag();
        for (List<BlockPos> connection : markerConnections) {
            ListTag inner = new ListTag();
            for (BlockPos p : connection) {
                inner.add(NBTUtilBC.writeBlockPos(p));
            }
            connectionList.add(inner);
        }
        nbt.put("connections", connectionList);

        if (DEBUG_FULL) {
            BCLog.logger.info("[lib.marker.full] Writing to NBT");
            BCLog.logger.info("[lib.marker.full]  - Positions:");
            for (BlockPos pos : markerPositions) {
                BCLog.logger.info("[lib.marker.full]   - " + pos);
            }
            BCLog.logger.info("[lib.marker.full]  - Connections:");
            for (List<BlockPos> list : markerConnections) {
                BCLog.logger.info("[lib.marker.full]   - Single Connection:");
                for (BlockPos pos : list) {
                    BCLog.logger.info("[lib.marker.full]     - " + pos);
                }
            }
        }

        return nbt;
    }

    @Override
    public boolean isDirty() {
        return true;
    }

    public final void setCache(S subCache) {
        this.subCache = subCache;
    }
}
