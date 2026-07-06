/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/
 */

package buildcraft.core.marker.volume;

import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import io.netty.buffer.Unpooled;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import buildcraft.lib.misc.NBTUtilBC;
import buildcraft.lib.misc.data.Box;
import buildcraft.lib.net.PacketBufferBC;

/** <b>Porting note:</b> {@code Player} -> {@code Player}, {@code CompoundTag} -> {@code CompoundTag},
 * {@code Level} -> {@code Level}, {@code BlockPos} -> {@code net.minecraft.core.BlockPos}, {@code Identifier} ->
 * {@code Identifier}. NBT {@code hasKey}/{@code getTag}/{@code setTag}/{@code getCompoundTag}/{@code getDouble}/
 * {@code getString} -> {@code contains}/{@code get}/{@code put}/{@code getCompoundOrEmpty}/{@code getDoubleOr}/
 * {@code getStringOr}. {@code NbtUtils.createUUIDTag}/{@code getUUIDFromTag}/{@code createPosTag}/{@code getPosFromTag}
 * -> {@code NBTUtilBC.writeUUID}/{@code readUUID}/{@code writeBlockPosAsCompound}/{@code readBlockPos}.
 * {@code Level#getPlayerEntityByUUID} -> {@code Level#getPlayerByUUID}. {@code PacketBufferBC#writeUniqueId}/
 * {@code readUniqueId} -> {@code writeUUID}/{@code readUUID}. {@code GameProfile#getId()} -> {@code id()} - the
 * bundled {@code com.mojang.authlib} library itself was updated alongside Minecraft (1.5.25 in 1.12.2 -> 7.0.63
 * here), and {@code GameProfile} became a record-style class with no {@code get}-prefixed accessors any more
 * (confirmed via {@code javap} against the real bundled jar, not guessed). {@code FriendlyByteBuf#readString(int)}
 * -> {@code readUtf(int)} (the modern name for the same "read a length-prefixed UTF-8 string with a max length"
 * call - {@code readString(int, Charset)} is a different, lower-level two-arg method on the same class). */
public class VolumeBox {
    public final Level world;
    public UUID id;
    public Box box;
    private UUID player = null;
    private UUID oldPlayer = null;
    private BlockPos held = null;
    private double dist = 0;
    private BlockPos oldMin = null, oldMax = null;
    public final Map<EnumAddonSlot, Addon> addons = new EnumMap<>(EnumAddonSlot.class);
    public final List<Lock> locks = new ArrayList<>();

    public VolumeBox(Level world, BlockPos at) {
        if (world == null) throw new NullPointerException("world");
        this.world = world;
        id = UUID.randomUUID();
        box = new Box(at, at);
    }

    public VolumeBox(Level world, CompoundTag nbt) {
        if (world == null) throw new NullPointerException("world");
        this.world = world;
        id = NBTUtilBC.readUUID(nbt.get("id"));
        box = new Box();
        box.initialize(nbt.getCompoundOrEmpty("box"));
        player = nbt.contains("player") ? NBTUtilBC.readUUID(nbt.get("player")) : null;
        oldPlayer = nbt.contains("oldPlayer") ? NBTUtilBC.readUUID(nbt.get("oldPlayer")) : null;
        if (nbt.contains("held")) {
            held = NBTUtilBC.readBlockPos(nbt.getCompoundOrEmpty("held"));
        }
        dist = nbt.getDoubleOr("dist", 0);
        if (nbt.contains("oldMin")) {
            oldMin = NBTUtilBC.readBlockPos(nbt.getCompoundOrEmpty("oldMin"));
        }
        if (nbt.contains("oldMax")) {
            oldMax = NBTUtilBC.readBlockPos(nbt.getCompoundOrEmpty("oldMax"));
        }
        NBTUtilBC.readCompoundList(nbt.get("addons")).forEach(addonsEntryTag -> {
            Class<? extends Addon> addonClass =
                AddonsRegistry.INSTANCE.getClassByName(Identifier.parse(addonsEntryTag.getStringOr("addonClass", "")));
            try {
                Addon addon = addonClass.getDeclaredConstructor().newInstance();
                addon.volumeBox = this;
                addon.readFromNBT(addonsEntryTag.getCompoundOrEmpty("addonData"));
                EnumAddonSlot slot = NBTUtilBC.readEnum(addonsEntryTag.get("slot"), EnumAddonSlot.class);
                addons.put(slot, addon);
                addon.postReadFromNbt();
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
        NBTUtilBC.readCompoundList(nbt.get("locks")).map(lockTag -> {
            Lock lock = new Lock();
            lock.readFromNBT(lockTag);
            return lock;
        }).forEach(locks::add);
    }

    public VolumeBox(Level world, PacketBufferBC buf) throws IOException {
        if (world == null) throw new NullPointerException("world");
        this.world = world;
        fromBytes(buf);
    }

    @SuppressWarnings("WeakerAccess")
    public boolean isEditing() {
        return player != null;
    }

    private void resetEditing() {
        oldMin = oldMax = null;
        held = null;
        dist = 0;
    }

    public void cancelEditing() {
        player = null;
        box.reset();
        box.extendToEncompass(oldMin);
        box.extendToEncompass(oldMax);
        resetEditing();
    }

    public void confirmEditing() {
        player = null;
        resetEditing();
        addons.values().forEach(Addon::onVolumeBoxSizeChange);
    }

    @SuppressWarnings("WeakerAccess")
    public void pauseEditing() {
        oldPlayer = player;
        player = null;
    }

    public void resumeEditing() {
        player = oldPlayer;
        oldPlayer = null;
    }

    public void setPlayer(Player player) {
        this.player = player.getGameProfile().id();
    }

    public boolean isEditingBy(Player player) {
        return player != null && Objects.equals(this.player, player.getGameProfile().id());
    }

    public boolean isPausedEditingBy(Player player) {
        return oldPlayer != null && Objects.equals(oldPlayer, player.getGameProfile().id());
    }

    @SuppressWarnings("WeakerAccess")
    public Player getPlayer(Level world) {
        return world.getPlayerByUUID(player);
    }

    public void setHeldDistOldMinOldMax(BlockPos held, double dist, BlockPos oldMin, BlockPos oldMax) {
        this.held = held;
        this.dist = dist;
        this.oldMin = oldMin;
        this.oldMax = oldMax;
    }

    @SuppressWarnings("WeakerAccess")
    public BlockPos getHeld() {
        return held;
    }

    @SuppressWarnings("WeakerAccess")
    public double getDist() {
        return dist;
    }

    public Stream<Lock.Target> getLockTargetsStream() {
        return locks.stream().flatMap(lock -> lock.targets.stream());
    }

    public CompoundTag writeToNBT() {
        CompoundTag nbt = new CompoundTag();
        nbt.put("id", NBTUtilBC.writeUUID(id));
        nbt.put("box", this.box.writeToNBT());
        if (player != null) {
            nbt.put("player", NBTUtilBC.writeUUID(player));
        }
        if (oldPlayer != null) {
            nbt.put("oldPlayer", NBTUtilBC.writeUUID(oldPlayer));
        }
        if (held != null) {
            nbt.put("held", NBTUtilBC.writeBlockPosAsCompound(held));
        }
        nbt.putDouble("dist", dist);
        if (oldMin != null) {
            nbt.put("oldMin", NBTUtilBC.writeBlockPosAsCompound(oldMin));
        }
        if (oldMax != null) {
            nbt.put("oldMax", NBTUtilBC.writeBlockPosAsCompound(oldMax));
        }
        nbt.put(
            "addons",
            NBTUtilBC.writeCompoundList(
                addons.entrySet().stream().map(entry -> {
                    CompoundTag addonsEntryTag = new CompoundTag();
                    addonsEntryTag.put("slot", NBTUtilBC.writeEnum(entry.getKey()));
                    addonsEntryTag.putString(
                        "addonClass",
                        AddonsRegistry.INSTANCE.getNameByClass(entry.getValue().getClass()).toString()
                    );
                    addonsEntryTag.put("addonData", entry.getValue().writeToNBT(new CompoundTag()));
                    return addonsEntryTag;
                })
            ));
        nbt.put("locks", NBTUtilBC.writeCompoundList(locks.stream().map(Lock::writeToNBT)));
        return nbt;
    }

    public void toBytes(PacketBufferBC buf) {
        buf.writeUUID(id);
        box.writeData(buf);
        buf.writeBoolean(player != null);
        if (player != null) {
            buf.writeUUID(player);
        }
        buf.writeInt(addons.size());
        addons.forEach((slot, addon) -> {
            buf.writeEnumValue(slot);
            buf.writeString(AddonsRegistry.INSTANCE.getNameByClass(addon.getClass()).toString());
            addon.toBytes(buf);
        });
        buf.writeInt(locks.size());
        locks.forEach(lock -> lock.toBytes(buf));
    }

    public void fromBytes(PacketBufferBC buf) throws IOException {
        id = buf.readUUID();
        box = new Box();
        box.readData(buf);
        player = buf.readBoolean() ? buf.readUUID() : null;
        Map<EnumAddonSlot, Addon> newAddons = new EnumMap<>(EnumAddonSlot.class);
        int count = buf.readInt();
        for (int i = 0; i < count; i++) {
            EnumAddonSlot slot = buf.readEnumValue(EnumAddonSlot.class);
            Identifier rl = Identifier.parse(buf.readUtf(1024));
            Class<? extends Addon> addonClass = AddonsRegistry.INSTANCE.getClassByName(rl);
            try {
                if (addonClass == null) {
                    throw new IOException("Unknown addon class " + rl);
                }
                Addon addon = addonClass.getDeclaredConstructor().newInstance();
                addon.volumeBox = this;
                addon.onAdded();
                addon.fromBytes(buf);
                newAddons.put(slot, addon);
            } catch (ReflectiveOperationException e) {
                throw new IOException("Failed to deserialize addon!", e);
            }
        }
        addons.keySet().removeIf(slot -> !newAddons.containsKey(slot));
        newAddons.entrySet().stream().filter(slotAddon -> !addons.containsKey(slotAddon.getKey()))
            .forEach(slotAddon -> addons.put(slotAddon.getKey(), slotAddon.getValue()));
        for (Map.Entry<EnumAddonSlot, Addon> slotAddon : newAddons.entrySet()) {
            PacketBufferBC buffer = new PacketBufferBC(Unpooled.buffer());
            slotAddon.getValue().toBytes(buffer);
            addons.get(slotAddon.getKey()).fromBytes(buffer);
        }
        locks.clear();
        IntStream.range(0, buf.readInt()).mapToObj(i -> {
            Lock lock = new Lock();
            lock.fromBytes(buf);
            return lock;
        }).forEach(locks::add);
    }

    @Override
    public boolean equals(Object o) {
        return this == o || !(o == null || getClass() != o.getClass()) && id.equals(((VolumeBox) o).id);

    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
