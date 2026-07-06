/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.core.item;

import buildcraft.lib.item.ItemBlockBCMulti;

import buildcraft.core.block.BlockSpring;

/** <b>Porting note:</b> 1.12's metadata-based model-variant system ({@code addModelVariants}/{@code addVariant},
 * a {@code gnu.trove}-backed {@code TIntObjectHashMap<ModelResourceLocation>}) was removed entirely - model
 * variants are JSON-only now, nothing left to register programmatically. */
public class ItemBlockSpring extends ItemBlockBCMulti {
    private static final String[] NAMES = { "water", "oil" };

    public ItemBlockSpring(BlockSpring block) {
        super(block, NAMES);
    }
}
