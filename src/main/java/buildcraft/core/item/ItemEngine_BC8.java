/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.core.item;

import java.util.List;

import net.minecraft.world.item.ItemStack;

import buildcraft.api.core.IEngineType;

import buildcraft.lib.engine.BlockEngineBase_BC8;
import buildcraft.lib.item.ICreativeSubItems;
import buildcraft.lib.item.ItemBlockBCMulti;
import buildcraft.lib.misc.NBTUtilBC;

/** <b>Porting note:</b> 1.12's metadata-based model-variant system ({@code addModelVariants}/{@code addVariant},
 * a {@code gnu.trove}-backed {@code TIntObjectHashMap<ModelResourceLocation>}) was removed entirely - model
 * variants are JSON-only now, nothing left to register programmatically. The per-stack engine-type "meta" (used
 * by {@code BlockEngineBase_BC8#getEngineType(int)}, which is ordinal-based - see {@code
 * EnumEngineType#fromMeta}) is now stored in NBT (see {@link ItemBlockBCMulti#VARIANT_KEY}) instead of item
 * damage/metadata. {@code Property#getAllowedValues()} (used to iterate all engine types for model-variant
 * registration) no longer exists either - moot now that {@code addModelVariants} itself is gone. */
public class ItemEngine_BC8<E extends Enum<E> & IEngineType> extends ItemBlockBCMulti implements ICreativeSubItems {
    private final BlockEngineBase_BC8<E> engineBlock;

    public ItemEngine_BC8(BlockEngineBase_BC8<E> block) {
        super(block, (stack) -> block.getUnlocalizedName(block.getEngineType(getVariant(stack))));
        engineBlock = block;
    }

    /** One creative-tab entry per registered engine type (wood/creative in core, stone/iron/rf in energy) -
     * the modern replacement for 1.12's meta-based {@code getSubItems} expansion. */
    @Override
    public void addCreativeSubItems(List<ItemStack> items) {
        for (E type : engineBlock.getEngineProperty().getPossibleValues()) {
            if (engineBlock.isRegistered(type)) {
                items.add(engineBlock.getStack(type));
            }
        }
    }

    private static int getVariant(ItemStack stack) {
        return NBTUtilBC.getItemData(stack).getIntOr(VARIANT_KEY, 0);
    }

    @Override
    public String getUnlocalizedName(ItemStack stack) {
        E engine = engineBlock.getEngineType(stack == null ? 0 : getVariant(stack));
        return "tile." + engineBlock.getUnlocalizedName(engine);
    }
}
