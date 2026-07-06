/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.core.item;

import buildcraft.api.enums.EnumDecoratedBlock;

import buildcraft.lib.block.BlockBCBase_Neptune;
import buildcraft.lib.item.ItemBlockBCMulti;

/** <b>Porting note:</b> 1.12's metadata-based model-variant system ({@code addModelVariants}/{@code addVariant},
 * a {@code gnu.trove}-backed {@code TIntObjectHashMap<ModelResourceLocation>}) was removed entirely - model
 * variants are JSON-only now, nothing left to register programmatically. {@code EnumDecoratedBlock.getName()} ->
 * {@code getSerializedName()} (the modern {@code StringRepresentable} method name). */
public class ItemBlockDecorated extends ItemBlockBCMulti {

    public ItemBlockDecorated(BlockBCBase_Neptune block) {
        super(block, createNameArray());
    }

    private static String[] createNameArray() {
        String[] names = new String[EnumDecoratedBlock.VALUES.length];
        for (int i = 0; i < names.length; i++) {
            names[i] = EnumDecoratedBlock.VALUES[i].getSerializedName();
        }
        return names;
    }
}
