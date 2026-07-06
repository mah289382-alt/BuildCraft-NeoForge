/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.builders.snapshot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.StreamSupport;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.BlockItem;

/** <b>Porting note:</b> {@code Item.REGISTRY} -> {@code BuiltInRegistries.ITEM}. The old {@code ItemBlockSpecial}
 * check and the manual {@code Items.BED}/{@code SKULL}/{@code SIGN}/door list are gone - beds, skulls, signs and
 * doors were all unified into ordinary {@link BlockItem} subclasses ({@code BedItem}, {@code SkullItem}, {@code
 * SignItem}, {@code DoorItem}, all {@code extends BlockItem}) as part of the 1.13 "flattening", so they're already
 * picked up by the {@code instanceof BlockItem} filter below - the extra list would just be redundant now. */
public class ItemBlocks {
    private static final List<Item> LIST = new ArrayList<>();

    static {
        StreamSupport.stream(BuiltInRegistries.ITEM.spliterator(), false)
            .filter(item -> item instanceof BlockItem)
            .forEach(LIST::add);
    }

    public static void add(Item... items) {
        Collections.addAll(LIST, items);
    }

    public static List<Item> getList() {
        return Collections.unmodifiableList(LIST);
    }
}
