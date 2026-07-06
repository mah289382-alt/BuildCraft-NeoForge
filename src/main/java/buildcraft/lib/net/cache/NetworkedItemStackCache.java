/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.net.cache;

import java.util.Objects;

import net.minecraft.world.item.ItemStack;

import buildcraft.lib.misc.NBTUtilBC;
import buildcraft.lib.misc.StackUtil;
import buildcraft.lib.net.PacketBufferBC;

import it.unimi.dsi.fastutil.Hash;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenCustomHashMap;

// We use ItemStackKey here because ItemStack doesn't implement hashCode and equals
public class NetworkedItemStackCache extends NetworkedObjectCache<ItemStack> {

    public NetworkedItemStackCache() {
        super(() -> StackUtil.EMPTY);
    }

    @Override
    protected Object2IntMap<ItemStack> createObject2IntMap() {
        return new Object2IntOpenCustomHashMap<>(new Hash.Strategy<>() {
            @Override
            public int hashCode(ItemStack o) {
                if (o == null || o.isEmpty()) {
                    return 0;
                }
                return Objects.hash(o.getItem(), NBTUtilBC.getItemData(o));
            }

            @Override
            public boolean equals(ItemStack a, ItemStack b) {
                if (a == null || b == null) {
                    return a == b;
                }
                return StackUtil.canMerge(a, b);
            }
        });
    }

    @Override
    protected ItemStack copyOf(ItemStack object) {
        return object == null ? null : object.copy();
    }

    // Porting note: Item#getIdFromItem/getItemById (numeric item-id registry), ItemStack#getMetadata/
    // setTagCompound (metadata + raw NBT tag), and Item#getShareTag/getNBTShareTag (the old per-item custom
    // sync-tag hook) are all gone, along with PacketBufferBC's own now-removed writeCompoundTag/readCompoundTag.
    // Modern ItemStack has a proper codec-based wire format that already captures item identity, count, and
    // every data component (the replacement for both metadata and NBT) in one go - PacketBufferBC#writeItemStack/
    // readItemStack (see that class's own porting note) already wrap ItemStack#OPTIONAL_CODEC for exactly this,
    // so this hand-rolled encoding is replaced with a direct delegation to them instead of being ported field by
    // field.
    @Override
    protected void writeObject(ItemStack obj, PacketBufferBC buffer) {
        buffer.writeItemStack(obj == null ? ItemStack.EMPTY : obj);
    }

    @Override
    protected ItemStack readObject(PacketBufferBC buffer) {
        return buffer.readItemStack();
    }

    @Override
    protected String getCacheName() {
        return "ItemStack";
    }
}
