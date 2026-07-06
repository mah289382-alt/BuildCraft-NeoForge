/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.factory.item;

import java.util.Locale;

import buildcraft.lib.item.ItemBlockBCMulti;
import buildcraft.lib.misc.ColourUtil;

import buildcraft.factory.block.BlockPlastic;

/** <b>Porting note:</b> 1.12's metadata-based model-variant system ({@code addModelVariants}/{@code addVariant},
 * a {@code gnu.trove}-backed {@code TIntObjectHashMap<ModelResourceLocation>}) was removed entirely - model
 * variants are JSON-only now, nothing left to register programmatically. {@code setMaxDamage}/{@code
 * setHasSubtypes} (1.12 "this item has metadata sub-variants" flags) have no modern equivalent or need - see
 * {@code ItemBlockBCMulti}'s own porting note for the same fix already applied to its constructor. */
public class ItemPlastic extends ItemBlockBCMulti {
    public ItemPlastic(BlockPlastic block) {
        super(block, createNameArray());
    }

    private static String[] createNameArray() {
        String[] arr = ColourUtil.getNameArray();
        String[] switched = new String[16];
        for (int i = 0; i < arr.length; i++) {
            switched[15 - i] = arr[i].toLowerCase(Locale.ROOT);
        }
        return switched;
    }
}
