/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.nbt;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import it.unimi.dsi.fastutil.bytes.ByteArrayList;
import it.unimi.dsi.fastutil.doubles.DoubleArrayList;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.shorts.ShortArrayList;

import net.minecraft.nbt.Tag;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.ShortTag;
import net.minecraft.nbt.StringTag;


import buildcraft.api.core.InvalidInputDataException;

/** Defines a map of commonly used tags. */
public class NbtSquishMap {
    // TODO: Try adding "ImmutableTagCompound" and "ImmutableTagList" to see if the equals() and hashCode() of compounds
    // is a problem atm
    // perhaps use "TCustomHashSet" with a similar deduplication functionality of FoamFix?

    // I'm not completely convinced that this one is necessary.
    // However, it completes the set so, meh
    final ByteArrayList bytes = new ByteArrayList();

    final ShortArrayList shorts = new ShortArrayList();
    final IntArrayList ints = new IntArrayList();
    final LongArrayList longs = new LongArrayList();
    final FloatArrayList floats = new FloatArrayList();
    final DoubleArrayList doubles = new DoubleArrayList();

    final List<ByteArrayList> byteArrays = new ArrayList<>();
    final List<IntArrayList> intArrays = new ArrayList<>();

    final List<String> strings = new ArrayList<>();
    final List<Tag> complex = new ArrayList<>();

    public NbtSquishMap() {}

    public void addTag(Tag nbt) {
        switch (nbt) {
            case StringTag stringTag -> {
                String val = stringTag.value();
                if (!strings.contains(val)) {
                    strings.add(val);
                }
            }
            case ByteTag byteTag -> {
                byte val = byteTag.byteValue();
                if (!bytes.contains(val)) {
                    bytes.add(val);
                }
            }
            case ShortTag shortTag -> {
                short val = shortTag.shortValue();
                if (!shorts.contains(val)) {
                    shorts.add(val);
                }
            }
            case IntTag intTag -> {
                int val = intTag.intValue();
                if (!ints.contains(val)) {
                    ints.add(val);
                }
            }
            case LongTag longTag -> {
                long val = longTag.longValue();
                if (!longs.contains(val)) {
                    longs.add(val);
                }
            }
            case FloatTag floatTag -> {
                float val = floatTag.floatValue();
                if (!floats.contains(val)) {
                    floats.add(val);
                }
            }
            case DoubleTag doubleTag -> {
                double val = doubleTag.doubleValue();
                if (!doubles.contains(val)) {
                    doubles.add(val);
                }
            }
            case ByteArrayTag byteArrayTag -> {
                ByteArrayList array = new ByteArrayList(byteArrayTag.getAsByteArray());
                if (!byteArrays.contains(array)) {
                    byteArrays.add(array);
                }
            }
            case IntArrayTag intArrayTag -> {
                IntArrayList array = new IntArrayList(intArrayTag.getAsIntArray());
                if (!intArrays.contains(array)) {
                    intArrays.add(array);
                }
            }
            case ListTag list -> {
                if (!complex.contains(list)) {
                    for (Tag child : list) {
                        addTag(child);
                    }
                    complex.add(list);
                }
            }
            case CompoundTag compound -> {
                if (!complex.contains(compound)) {
                    for (String key : compound.keySet()) {
                        if (!strings.contains(key)) {
                            strings.add(key);
                        }
                        addTag(compound.get(key));
                    }
                    complex.add(compound);
                }
            }
            default -> throw new IllegalArgumentException("Cannot handle tag " + nbt);
        }
    }

    public int indexOfTag(Tag nbt) {
        int offset = 0;
        if (nbt instanceof ByteTag) {
            return bytes.indexOf(((ByteTag) nbt).byteValue());
        } else {
            offset += bytes.size();
        }
        if (nbt instanceof ShortTag) {
            return offset + shorts.indexOf(((ShortTag) nbt).shortValue());
        } else {
            offset += shorts.size();
        }
        if (nbt instanceof IntTag) {
            return offset + ints.indexOf(((IntTag) nbt).intValue());
        } else {
            offset += ints.size();
        }
        if (nbt instanceof LongTag) {
            return offset + longs.indexOf(((LongTag) nbt).longValue());
        } else {
            offset += longs.size();
        }
        if (nbt instanceof FloatTag) {
            return offset + floats.indexOf(((FloatTag) nbt).floatValue());
        } else {
            offset += floats.size();
        }
        if (nbt instanceof DoubleTag) {
            return offset + doubles.indexOf(((DoubleTag) nbt).doubleValue());
        } else {
            offset += doubles.size();
        }
        if (nbt instanceof ByteArrayTag) {
            byte[] val = ((ByteArrayTag) nbt).getAsByteArray();
            ByteArrayList array = new ByteArrayList(val);
            return offset + byteArrays.indexOf(array);
        } else {
            offset += byteArrays.size();
        }
        if (nbt instanceof IntArrayTag) {
            int[] val = ((IntArrayTag) nbt).getAsIntArray();
            IntArrayList array = new IntArrayList(val);
            return offset + intArrays.indexOf(array);
        } else {
            offset += intArrays.size();
        }
        if (nbt instanceof StringTag) {
            return offset + strings.indexOf(((StringTag) nbt).value());
        } else {
            offset += strings.size();
        }
        if (nbt instanceof ListTag) {
            return offset + complex.indexOf(nbt);
        } else if (nbt instanceof CompoundTag) {
            return offset + complex.indexOf(nbt);
        }
        throw new IllegalArgumentException("Cannot handle tag " + nbt);
    }

    private Tag getTagAt(int index) {
        if (index < 0) {
            throw new IndexOutOfBoundsException(index + " was less than 0!");
        }
        if (index < bytes.size()) {
            return ByteTag.valueOf(bytes.getByte(index));
        }
        index -= bytes.size();

        if (index < shorts.size()) {
            return ShortTag.valueOf(shorts.getShort(index));
        }
        index -= shorts.size();

        if (index < ints.size()) {
            return IntTag.valueOf(ints.getInt(index));
        }
        index -= ints.size();

        if (index < longs.size()) {
            return LongTag.valueOf(longs.getLong(index));
        }
        index -= longs.size();

        if (index < floats.size()) {
            return FloatTag.valueOf(floats.getFloat(index));
        }
        index -= floats.size();

        if (index < doubles.size()) {
            return DoubleTag.valueOf(doubles.getDouble(index));
        }
        index -= doubles.size();

        if (index < byteArrays.size()) {
            return new ByteArrayTag(byteArrays.get(index).toByteArray());
        }
        index -= byteArrays.size();

        if (index < intArrays.size()) {
            return new IntArrayTag(intArrays.get(index).toIntArray());
        }
        index -= intArrays.size();

        if (index < strings.size()) {
            return StringTag.valueOf(strings.get(index));
        }
        index -= strings.size();

        if (index < complex.size()) {
            return complex.get(index);
        }

        return null;
    }

    public Tag getTagForWriting(int index) {
        Tag value = getTagAt(index);
        if (value == null) {
            throw new IllegalArgumentException("Cannot handle index " + index);
        }
        return value;
    }

    public Tag getTagForReading(int index) throws IOException {
        try {
            Tag value = getTagAt(index);
            if (value == null) {
                throw new IOException("Cannot handle index " + index);
            }
            return value;
        } catch (IndexOutOfBoundsException e) {
            throw new InvalidInputDataException(e);
        }
    }

    public CompoundTag getFullyReadComp(int index) throws IOException {
        Tag tag = getTagForReading(index);
        if (tag instanceof CompoundTag) {
            return (CompoundTag) tag;
        } else {
            throw new IOException("The tag at " + index + " was not a compound tag! (was " + tag + ")");
        }
    }

    public String getStringForReading(int index) throws IOException {
        if (index < 0 || index >= strings.size()) {
            throw new IOException("Cannot handle index " + index);
        }
        return strings.get(index);
    }

    public int sizeOf(int tagType) {
        return size(1 << (tagType - 1));
    }

    public int size(int typeFlags) {
        int total = 0;
        if (isFlag(typeFlags, Tag.TAG_BYTE)) total += bytes.size();
        if (isFlag(typeFlags, Tag.TAG_SHORT)) total += shorts.size();
        if (isFlag(typeFlags, Tag.TAG_INT)) total += ints.size();
        if (isFlag(typeFlags, Tag.TAG_LONG)) total += longs.size();
        if (isFlag(typeFlags, Tag.TAG_FLOAT)) total += floats.size();
        if (isFlag(typeFlags, Tag.TAG_DOUBLE)) total += doubles.size();
        if (isFlag(typeFlags, Tag.TAG_BYTE_ARRAY)) total += byteArrays.size();
        if (isFlag(typeFlags, Tag.TAG_INT_ARRAY)) total += intArrays.size();
        if (isFlag(typeFlags, Tag.TAG_STRING)) total += strings.size();
        if (isFlag(typeFlags, Tag.TAG_COMPOUND)) total += complex.size();
        else if (isFlag(typeFlags, Tag.TAG_LIST)) total += complex.size();

        return total;
    }

    private static boolean isFlag(int flags, int val) {
        int flag = 1 << val;
        return (flags & flag) == flag;
    }

    public int size() {
        return size(-1);
    }

    public WrittenType getWrittenType() {
        return WrittenType.getForSize(size());
    }

    public int stringSize() {
        return strings.size();
    }
}
