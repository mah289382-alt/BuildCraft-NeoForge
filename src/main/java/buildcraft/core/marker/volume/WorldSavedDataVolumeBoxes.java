/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.core.marker.volume;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import com.mojang.serialization.Codec;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.AABB;

import buildcraft.lib.BCLib;
import buildcraft.lib.misc.NBTUtilBC;
import buildcraft.lib.net.MessageManager;

/** <b>Porting note:</b> {@code Level} -> {@code Level}, {@code Player} -> {@code Player}, {@code CompoundTag}
 * -> {@code CompoundTag}, {@code AABB} -> {@code AABB}, {@code BlockPos} ->
 * {@code net.minecraft.core.BlockPos}. {@code WorldSavedData}/{@code MapStorage} -> {@code SavedData}/
 * {@code SavedDataType} (codec-based). {@code Level#isRemote} -> {@code Level#isClientSide},
 * {@code Level#provider#getDimension()} -> {@code Level#dimension()}. {@code markDirty} -> {@code setDirty}.
 * {@code player.getPositionVector()}/{@code getLookVec()} -> {@code position()}/{@code getLookAngle()}.
 *
 * <p>The codec simply wraps {@link #writeToNBT(CompoundTag)}/{@link #readFromNBT(CompoundTag)}, keeping the original
 * NBT layout. {@link #readFromNBT(CompoundTag)} needs the owning {@link Level} to construct {@link VolumeBox}
 * instances, which is threaded through via the {@link #currentWorld} static field exactly as in the 1.12.2
 * version. */
public class WorldSavedDataVolumeBoxes extends SavedData {
    private static final String DATA_NAME = "buildcraft_volume_boxes";

    /**
     * Used to assign {@link WorldSavedDataVolumeBoxes#world} to pass it to {@link VolumeBox}, as we can't pass it
     * other way (the codec can only call the no-arg constructor and then deserializes from NBT, giving us no chance
     * to set the {@link WorldSavedDataVolumeBoxes#world} field).
     */
    private static Level currentWorld;

    /** <b>Porting note:</b> {@code writeToNBT(CompoundTag)} mutates-and-returns the tag it's given rather than
     * building one of its own, so {@code WorldSavedDataVolumeBoxes::writeToNBT} doesn't fit {@code
     * Function<WorldSavedDataVolumeBoxes, CompoundTag>} as a bare method reference (it'd need an extra {@code
     * CompoundTag} argument to write into) - a lambda supplies a fresh one explicitly instead. */
    public static final Codec<WorldSavedDataVolumeBoxes> CODEC = CompoundTag.CODEC.xmap(nbt -> {
        WorldSavedDataVolumeBoxes data = new WorldSavedDataVolumeBoxes();
        data.readFromNBT(nbt);
        return data;
    }, data -> data.writeToNBT(new CompoundTag()));

    public static final SavedDataType<WorldSavedDataVolumeBoxes> TYPE = new SavedDataType<>(
        Identifier.fromNamespaceAndPath(BCLib.MODID, DATA_NAME),
        WorldSavedDataVolumeBoxes::new,
        CODEC,
        DataFixTypes.LEVEL
    );

    public final Level world = currentWorld;
    public final List<VolumeBox> volumeBoxes = new ArrayList<>();

    public WorldSavedDataVolumeBoxes() {
    }

    public VolumeBox getVolumeBoxAt(BlockPos pos) {
        return volumeBoxes.stream().filter(volumeBox -> volumeBox.box.contains(pos)).findFirst().orElse(null);
    }

    public void addVolumeBox(BlockPos pos) {
        volumeBoxes.add(new VolumeBox(world, pos));
    }

    public VolumeBox getVolumeBoxFromId(UUID id) {
        return volumeBoxes.stream().filter(volumeBox -> volumeBox.id.equals(id)).findFirst().orElse(null);
    }

    public VolumeBox getCurrentEditing(Player player) {
        return volumeBoxes.stream().filter(volumeBox -> volumeBox.isEditingBy(player)).findFirst().orElse(null);
    }

    public void tick() {
        AtomicBoolean dirty = new AtomicBoolean(false);
        volumeBoxes.stream().filter(VolumeBox::isEditing).forEach(volumeBox -> {
            Player player = volumeBox.getPlayer(world);
            if (player == null) {
                volumeBox.pauseEditing();
                dirty.set(true);
            } else {
                AABB oldAabb = volumeBox.box.getBoundingBox();
                volumeBox.box.reset();
                volumeBox.box.extendToEncompass(volumeBox.getHeld());
                BlockPos lookingAt = BlockPos.containing(
                    player.position()
                        .add(0, player.getEyeHeight(), 0)
                        .add(player.getLookAngle().scale(volumeBox.getDist()))
                );
                volumeBox.box.extendToEncompass(lookingAt);
                if (!volumeBox.box.getBoundingBox().equals(oldAabb)) {
                    dirty.set(true);
                }
            }
        });
        for (VolumeBox volumeBox : volumeBoxes) {
            List<Lock> locksToRemove = new ArrayList<>(volumeBox.locks).stream()
                .filter(lock -> !lock.cause.stillWorks(world))
                .toList();
            if (!locksToRemove.isEmpty()) {
                volumeBox.locks.removeAll(locksToRemove);
                dirty.set(true);
            }
        }
        if (dirty.get()) {
            markDirty();
        }
    }

    public void markDirty() {
        setDirty();
        MessageManager.sendToDimension(new MessageVolumeBoxes(volumeBoxes), world.dimension());
    }

    public CompoundTag writeToNBT(CompoundTag nbt) {
        nbt.put("volumeBoxes", NBTUtilBC.writeCompoundList(volumeBoxes.stream().map(VolumeBox::writeToNBT)));
        return nbt;
    }

    public void readFromNBT(CompoundTag nbt) {
        volumeBoxes.clear();
        NBTUtilBC.readCompoundList(nbt.get("volumeBoxes"))
            .map(volumeBoxTag -> new VolumeBox(world, volumeBoxTag))
            .forEach(volumeBoxes::add);
    }

    public static WorldSavedDataVolumeBoxes get(Level world) {
        if (world.isClientSide()) {
            throw new IllegalArgumentException("Tried to create a world saved data instance on the client!");
        }
        currentWorld = world;
        WorldSavedDataVolumeBoxes instance = ((ServerLevel) world).getDataStorage().computeIfAbsent(TYPE);
        currentWorld = null;
        return instance;
    }
}
