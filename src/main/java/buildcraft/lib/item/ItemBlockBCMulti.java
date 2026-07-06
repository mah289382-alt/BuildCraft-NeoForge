/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.item;

import java.util.function.Function;

import net.minecraft.world.item.ItemStack;

import buildcraft.lib.block.BlockBCBase_Neptune;
import buildcraft.lib.misc.NBTUtilBC;

/** A {@link net.minecraft.world.item.BlockItem} whose displayed/translated name varies per stack.
 *
 * <p><b>Porting note:</b> 1.12's per-stack "variant" was the item's metadata/damage value ({@code
 * ItemStack.getMetadata()}); metadata no longer exists, so the variant index is now stored in the stack's NBT
 * (via {@link NBTUtilBC}) under {@link #VARIANT_KEY} instead. {@code setHasSubtypes}/{@code setMaxDamage} (1.12
 * Item flags for "this item has multiple damage-based sub-items") and {@code getMetadata(int)} (an identity
 * damage&lt;-&gt;metadata mapping hook) have no modern equivalent and are dropped entirely. */
public class ItemBlockBCMulti extends ItemBlockBC_Neptune {
    public static final String VARIANT_KEY = "variant";

    protected final Function<ItemStack, String> nameFunction;

    public ItemBlockBCMulti(BlockBCBase_Neptune block, Function<ItemStack, String> nameFunction) {
        super(block);
        this.nameFunction = nameFunction;
    }

    public ItemBlockBCMulti(BlockBCBase_Neptune block, final String[] namesByMeta) {
        this(block, stack -> {
            int variant = NBTUtilBC.getItemData(stack).getIntOr(VARIANT_KEY, 0);
            if (variant < 0 || variant >= namesByMeta.length) variant = 0;
            return namesByMeta[variant];
        });
    }

    @Override
    public String getUnlocalizedName(ItemStack stack) {
        return super.getUnlocalizedName(stack) + "." + this.nameFunction.apply(stack);
    }

    /** <b>Porting note:</b> the modern per-stack display-name hook - 1.12 resolved
     * {@code getUnlocalizedName(stack) + ".name"} automatically; now it must be wired up explicitly, otherwise
     * every variant shows the single item-level translation (e.g. all five engines named just "Engine"). */
    @Override
    public net.minecraft.network.chat.Component getName(ItemStack stack) {
        return net.minecraft.network.chat.Component.translatable(getUnlocalizedName(stack) + ".name");
    }
}
