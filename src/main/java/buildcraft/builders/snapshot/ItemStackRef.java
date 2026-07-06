/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.builders.snapshot;

import java.util.Optional;

import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.Identifier;
import net.minecraft.core.registries.BuiltInRegistries;

import buildcraft.lib.misc.NBTUtilBC;

public class ItemStackRef {
    private final NbtRef<StringTag> item;
    private final NbtRef<IntTag> amount;
    private final NbtRef<IntTag> meta;
    private final NbtRef<CompoundTag> tagCompound;

    public ItemStackRef(NbtRef<StringTag> item,
                        NbtRef<IntTag> amount,
                        NbtRef<IntTag> meta,
                        NbtRef<CompoundTag> tagCompound) {
        this.item = item;
        this.amount = amount;
        this.meta = meta;
        this.tagCompound = tagCompound;
    }

    /** <b>Porting note:</b> {@code Item.getByNameOrId(String)} (1.12.2, resolving a registry name or legacy
     * numeric ID) is gone - {@code BuiltInRegistries.ITEM} is the modern replacement, a {@code
     * DefaultedRegistry<Item>} whose {@code getValue(Identifier)} resolves a registry name directly (falling
     * back to {@code Items.AIR} for an unknown/invalid one, instead of returning {@code null}).
     * <p>
     * {@code meta} (the old item damage/metadata sub-type value) is read from the snapshot for backwards
     * compatibility with old snapshot files that still have a {@code "meta"} key, but no longer affects the
     * constructed stack - metadata-based item sub-types don't exist anymore (replaced by distinct {@code Item}s
     * /data components back in 1.13), so there's nothing left to pass it into; {@code ItemStack} no longer has a
     * 3-arg {@code (Item, count, meta)} constructor at all. */
    public ItemStack get(Tag nbt) {
        ItemStack itemStack = new ItemStack(
            BuiltInRegistries.ITEM.getValue(
                Identifier.parse(
                    item
                        .get(nbt)
                        .orElseThrow(NullPointerException::new)
                        .value()
                )
            ),
            Optional.ofNullable(amount)
                .flatMap(ref -> ref.get(nbt))
                .map(IntTag::intValue)
                .orElse(1)
        );
        Optional.ofNullable(tagCompound)
            .flatMap(ref -> ref.get(nbt))
            .ifPresent(t -> NBTUtilBC.setItemData(itemStack, t));
        return itemStack;
    }
}
