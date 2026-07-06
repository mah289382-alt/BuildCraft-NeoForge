/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.misc;

import java.util.BitSet;
import java.util.EnumSet;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import com.google.common.collect.Sets;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;

import buildcraft.api.core.BCLog;

/** <b>Porting note (Forge 1.12.2 -> NeoForge 1.21+):</b> {@code Tag} -> {@code Tag}, {@code ByteTag} ->
 * {@code ByteTag}, {@code ByteArrayTag} -> {@code ByteArrayTag}, {@code CompoundTag} -> {@code CompoundTag},
 * {@code DoubleTag} -> {@code DoubleTag}, {@code IntArrayTag} -> {@code IntArrayTag}, {@code ListTag} ->
 * {@code ListTag}, {@code StringTag} -> {@code StringTag}, {@code BlockPos} -> {@code net.minecraft.core.BlockPos},
 * {@code Vec3} -> {@code Vec3}, {@code CompoundTag#hasKey}/{@code getTag}/{@code setTag}/{@code getKeySet} ->
 * {@code contains}/{@code get}/{@code put}/{@code keySet}, {@code IntTag*#getInteger} -> {@code getIntOr},
 * {@code ListTag#appendTag}/{@code tagCount}/{@code getDoubleAt}/{@code getStringTagAt}/{@code getCompoundTagAt} ->
 * {@code add}/{@code size}/{@code getDoubleOr}/{@code getStringOr}/{@code getCompoundOrEmpty}.
 *
 * <p><b>Note:</b> {@link #getItemData(ItemStack)} is implemented on top of the modern {@link CustomData} component
 * system. Unlike the 1.12.2 version, the returned {@link CompoundTag} is a <i>copy</i> -- callers that mutate it must
 * write it back to the stack (this matches how {@link CustomData#update(net.minecraft.core.component.DataComponentType,
 * ItemStack, java.util.function.Consumer)} works). Call sites that relied on in-place mutation will need to be updated
 * when they are ported. */
public final class NBTUtilBC {
    @SuppressWarnings("WeakerAccess")
    public static final CompoundTag NBT_NULL = new CompoundTag();

    public static <N extends Tag> Optional<N> toOptional(N value) {
        return value == NBTUtilBC.NBT_NULL ? Optional.empty() : Optional.of(value);
    }

    public static Tag merge(Tag destination, Tag source) {
        if (source == null) {
            return null;
        }
        if (destination == null) {
            return source;
        }
        if (destination.getId() == Tag.TAG_COMPOUND && source.getId() == Tag.TAG_COMPOUND) {
            CompoundTag result = new CompoundTag();
            for (String key : Sets.union(
                ((CompoundTag) destination).keySet(),
                ((CompoundTag) source).keySet()
            )) {
                if (!((CompoundTag) source).contains(key)) {
                    result.put(key, ((CompoundTag) destination).get(key));
                } else if (((CompoundTag) source).get(key) != NBT_NULL) {
                    if (!((CompoundTag) destination).contains(key)) {
                        result.put(key, ((CompoundTag) source).get(key));
                    } else {
                        result.put(
                            key,
                            merge(
                                ((CompoundTag) destination).get(key),
                                ((CompoundTag) source).get(key)
                            )
                        );
                    }
                }
            }
            return result;
        }
        return source;
    }

    public static CompoundTag getItemData(@Nonnull ItemStack stack) {
        if (stack.isEmpty()) {
            return new CompoundTag();
        }
        CustomData data = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        if (data == null) {
            return new CompoundTag();
        }
        return data.copyTag();
    }

    /** <b>Porting note:</b> replaces 1.12.2's {@code ItemStack#setTagCompound}. Writes the given {@link CompoundTag}
     * into the stack's {@link CustomData} component. */
    public static void setItemData(@Nonnull ItemStack stack, @Nonnull CompoundTag nbt) {
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, CustomData.of(nbt));
    }

    /** <b>Porting note:</b> replaces 1.12.2's {@code ItemStack#hasTagCompound}. */
    public static boolean hasItemData(@Nonnull ItemStack stack) {
        return !stack.isEmpty() && stack.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
    }

    /** <b>Porting note:</b> replaces 1.12.2's {@code ItemStack#setTagCompound(null)}. */
    public static void removeItemData(@Nonnull ItemStack stack) {
        stack.remove(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
    }

    /** <b>Porting note:</b> replaces 1.12.2's {@code NbtUtils.createUUIDTag}/{@code getUUIDFromTag}, which stored a UUID
     * as a compound of two longs. {@code CompoundTag.setUniqueId}/{@code getUniqueId} no longer exist either, so we
     * store the UUID as an {@link IntArrayTag} via {@link net.minecraft.core.UUIDUtil}. */
    public static IntArrayTag writeUUID(java.util.UUID uuid) {
        return new IntArrayTag(net.minecraft.core.UUIDUtil.uuidToIntArray(uuid));
    }

    public static java.util.UUID readUUID(Tag base) {
        return net.minecraft.core.UUIDUtil.uuidFromIntArray(((IntArrayTag) base).getAsIntArray());
    }

    public static IntArrayTag writeBlockPos(BlockPos pos) {
        if (pos == null) {
            throw new NullPointerException("Cannot return a null NBTTag -- pos was null!");
        }
        return new IntArrayTag(new int[] { pos.getX(), pos.getY(), pos.getZ() });
    }

    @SuppressWarnings("unused")
    public static CompoundTag writeBlockPosAsCompound(BlockPos pos) {
        if (pos == null) {
            throw new NullPointerException("Cannot return a null NBTTag -- pos was null!");
        }
        CompoundTag nbt = new CompoundTag();
        nbt.putInt("x", pos.getX());
        nbt.putInt("y", pos.getY());
        nbt.putInt("z", pos.getZ());
        return nbt;
    }

    @Nullable
    public static BlockPos readBlockPos(Tag base) {
        if (base == null) {
            return null;
        }
        switch (base.getId()) {
            case Tag.TAG_INT_ARRAY: {
                int[] array = ((IntArrayTag) base).getAsIntArray();
                if (array.length == 3){
                    return new BlockPos(array[0], array[1], array[2]);
                }
                return null;
            }
            case Tag.TAG_COMPOUND: {
                CompoundTag nbt = (CompoundTag) base;
                BlockPos pos = null;
                if (nbt.contains("i")) {
                    int i = nbt.getIntOr("i", 0);
                    int j = nbt.getIntOr("j", 0);
                    int k = nbt.getIntOr("k", 0);
                    pos = new BlockPos(i, j, k);
                } else if (nbt.contains("x")) {
                    int x = nbt.getIntOr("x", 0);
                    int y = nbt.getIntOr("y", 0);
                    int z = nbt.getIntOr("z", 0);
                    pos = new BlockPos(x, y, z);
                } else if (nbt.contains("pos")) {
                    return readBlockPos(nbt.get("pos"));
                } else {
                    BCLog.logger.warn("Attempted to read a block positions from a compound tag without the correct sub-tags! (" + base + ")", new Throwable());
                }
                return pos;
            }
        }
        BCLog.logger.warn("Attempted to read a block position from an invalid tag! (" + base + ")", new Throwable());
        return null;
    }

    public static ListTag writeVec3d(Vec3 vec3) {
        ListTag list = new ListTag();
        list.add(DoubleTag.valueOf(vec3.x));
        list.add(DoubleTag.valueOf(vec3.y));
        list.add(DoubleTag.valueOf(vec3.z));
        return list;
    }

    @Nullable
    public static Vec3 readVec3d(Tag nbt) {
        if (nbt instanceof ListTag) {
            return readVec3d((ListTag) nbt);
        }
        return null;
    }

    public static Vec3 readVec3d(ListTag list) {
        return new Vec3(list.getDoubleOr(0, 0), list.getDoubleOr(1, 0), list.getDoubleOr(2, 0));
    }

    /** <b>Porting note:</b> {@code ItemStack#serializeNBT()}/{@code new ItemStack(CompoundTag)} (1.12.2, a full
     * stack round-trip - item + count + NBT all in one tag) are both gone, with no direct replacement method on
     * {@code ItemStack} itself - only {@link ItemStack#CODEC} exists now. Mirrors the exact codec/{@code NbtOps}
     * pattern already established by vanilla's own {@code FriendlyByteBuf#writeWithCodec}/{@code
     * readWithCodecTrusted} (used by this codebase's {@code PacketBufferBC#writeItemStack}/{@code readItemStack}
     * for the network case), just encoding directly to/from a {@link CompoundTag} instead of a packet buffer. */
    public static CompoundTag writeItemStack(ItemStack stack) {
        return (CompoundTag) ItemStack.CODEC.encodeStart(NbtOps.INSTANCE, stack)
            .getOrThrow(msg -> new IllegalStateException("Failed to encode " + stack + ": " + msg));
    }

    public static ItemStack readItemStack(CompoundTag nbt) {
        return ItemStack.CODEC.parse(NbtOps.INSTANCE, nbt)
            .getOrThrow(msg -> new IllegalStateException("Failed to decode " + nbt + ": " + msg));
    }

    private static final String NULL_ENUM_STRING = "_NULL";

    public static <E extends Enum<E>> Tag writeEnum(E value) {
        if (value == null) {
            return StringTag.valueOf(NULL_ENUM_STRING);
        }
        return StringTag.valueOf(value.name());
    }

    public static <E extends Enum<E>> E readEnum(Tag nbt, Class<E> clazz) {
        if (nbt instanceof StringTag) {
            String value = ((StringTag) nbt).value();
            if (NULL_ENUM_STRING.equals(value)) {
                return null;
            }
            try {
                return Enum.valueOf(clazz, value);
            } catch (Throwable t) {
                // In case we didn't find the constant
                BCLog.logger.warn("Tried and failed to read the value(" + value + ") from " + clazz.getSimpleName(), t);
                return null;
            }
        } else if (nbt instanceof ByteTag) {
            byte value = ((ByteTag) nbt).byteValue();
            if (value < 0 || value >= clazz.getEnumConstants().length) {
                return null;
            } else {
                return clazz.getEnumConstants()[value];
            }
        } else if (nbt == null) {
            return null;
        } else {
            BCLog.logger.warn(new IllegalArgumentException("Tried to read an enum value when it was not a string! This is probably not good!"));
            return null;
        }
    }

    public static Tag writeDoubleArray(double[] data) {
        ListTag list = new ListTag();
        for (double d : data) {
            list.add(DoubleTag.valueOf(d));
        }
        return list;
    }

    public static double[] readDoubleArray(Tag tag, int intendedLength) {
        double[] arr = new double[intendedLength];
        if (tag instanceof ListTag) {
            ListTag list = (ListTag) tag;
            for (int i = 0; i < list.size() && i < intendedLength; i++) {
                arr[i] = list.getDoubleOr(i, 0);
            }
        }
        return arr;
    }

    /** Writes an {@link EnumSet} to an {@link Tag}. The returned type will either be {@link ByteTag} or
     * {@link ByteArrayTag}.
     *
     * @param clazz The class that the {@link EnumSet} is of. This is required as we have no way of getting the class
     *            from the set. */
    public static <E extends Enum<E>> Tag writeEnumSet(EnumSet<E> set, Class<E> clazz) {
        E[] constants = clazz.getEnumConstants();
        if (constants == null) throw new IllegalArgumentException("Not an enum type " + clazz);
        BitSet bitset = new BitSet();
        for (E e : constants) {
            if (set.contains(e)) {
                bitset.set(e.ordinal());
            }
        }
        byte[] bytes = bitset.toByteArray();
        if (bytes.length == 1) {
            return ByteTag.valueOf(bytes[0]);
        } else {
            return new ByteArrayTag(bytes);
        }
    }

    public static <E extends Enum<E>> EnumSet<E> readEnumSet(Tag tag, Class<E> clazz) {
        E[] constants = clazz.getEnumConstants();
        if (constants == null) throw new IllegalArgumentException("Not an enum type " + clazz);
        byte[] bytes;
        if (tag instanceof ByteTag) {
            bytes = new byte[] { ((ByteTag) tag).byteValue() };
        } else if (tag instanceof ByteArrayTag) {
            bytes = ((ByteArrayTag) tag).getAsByteArray();
        } else {
            bytes = new byte[] {};
            BCLog.logger.warn("[lib.nbt] Tried to read an enum set from " + tag);
        }
        BitSet bitset = BitSet.valueOf(bytes);
        EnumSet<E> set = EnumSet.noneOf(clazz);
        for (E e : constants) {
            if (bitset.get(e.ordinal())) {
                set.add(e);
            }
        }
        return set;
    }

    public static ListTag writeCompoundList(Stream<CompoundTag> stream) {
        ListTag list = new ListTag();
        stream.forEach(list::add);
        return list;
    }

    public static Stream<CompoundTag> readCompoundList(Tag list) {
        if (list == null) {
            return Stream.empty();
        }
        if (!(list instanceof ListTag)) {
            throw new IllegalArgumentException();
        }
        return IntStream.range(0, ((ListTag) list).size()).mapToObj(((ListTag) list)::getCompoundOrEmpty);
    }

    public static ListTag writeStringList(Stream<String> stream) {
        ListTag list = new ListTag();
        stream.map(StringTag::valueOf).forEach(list::add);
        return list;
    }

    public static Stream<String> readStringList(Tag list) {
        if (list == null) {
            return Stream.empty();
        }
        if (!(list instanceof ListTag)) {
            throw new IllegalArgumentException();
        }
        return IntStream.range(0, ((ListTag) list).size()).mapToObj(i -> ((ListTag) list).getStringOr(i, ""));
    }
}
