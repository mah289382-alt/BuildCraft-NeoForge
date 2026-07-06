/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.silicon.item;

import java.util.Objects;

import javax.annotation.Nonnull;

import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;

import buildcraft.api.transport.IItemPluggable;
import buildcraft.api.transport.pipe.IFlowItems;
import buildcraft.api.transport.pipe.IPipe;
import buildcraft.api.transport.pipe.IPipeHolder;
import buildcraft.api.transport.pluggable.PipePluggable;
import buildcraft.api.transport.pluggable.PluggableDefinition;

import buildcraft.lib.item.ItemBC_Neptune;
import buildcraft.lib.misc.ColourUtil;
import buildcraft.lib.misc.LocaleUtil;
import buildcraft.lib.misc.NBTUtilBC;
import buildcraft.lib.misc.SoundUtil;

import buildcraft.silicon.BCSiliconPlugs;
import buildcraft.silicon.plug.PluggableLens;

/** <b>Porting note:</b> {@code setMaxDamage(0)}/{@code setHasSubtypes(true)} (1.12) have no modern equivalent -
 * items are non-damageable by default now, and metadata subtypes don't exist at all. {@link LensData} used to
 * pack its variant (colour + filter flag) into the item's damage value (0-33) - {@code DyeColor#byDyeDamage}/
 * {@code getDyeDamage} are gone since dyes aren't damage-encoded any more either - so this now stores the same
 * two fields as plain stack NBT instead (the {@code NBTUtilBC#getItemData} pattern already used by {@code
 * GateVariant}/{@code ItemGateCopier}). {@code getItemStackDisplayName(ItemStack)} -&gt; {@code
 * Item#getName(ItemStack)} (per {@code ItemBC_Neptune}'s own porting note, {@code getDescriptionId()} is
 * {@code final} now). {@code getFontRenderer(ItemStack)} (a 1.12 hook letting an item supply a custom inventory
 * tooltip font) has no modern equivalent at all and is dropped - {@code SpecialColourFontRenderer} (which this
 * used to rely on indirectly via {@code ColourUtil#getTextFullTooltipSpecial}) has since been deleted entirely
 * and replaced by real {@code Component}/{@code Style} RGB colouring, which needed no custom font at all.
 * {@code addSubItems}/{@code addModelVariants} are dropped too - same conclusion already reached for the
 * sibling {@code ItemRedstoneChipset}/{@code ItemPluggableGate} (neither has a per-Item override hook any
 * more). */
public class ItemPluggableLens extends ItemBC_Neptune implements IItemPluggable {
    public ItemPluggableLens(String id) {
        super(id);
    }

    public static LensData getData(ItemStack stack) {
        return new LensData(stack);
    }

    @Nonnull
    public ItemStack getStack(DyeColor colour, boolean isFilter) {
        return getStack(new LensData(colour, isFilter));
    }

    @Nonnull
    public ItemStack getStack(LensData variant) {
        ItemStack stack = new ItemStack(this);
        variant.writeToStack(stack);
        return stack;
    }

    @Override
    public PipePluggable onPlace(@Nonnull ItemStack stack, IPipeHolder holder, Direction side, Player player,
        InteractionHand hand) {
        IPipe pipe = holder.getPipe();
        if (pipe == null || !(pipe.getFlow() instanceof IFlowItems)) {
            return null;
        }
        LensData data = getData(stack);
        SoundUtil.playBlockPlace(holder.getPipeWorld(), holder.getPipePos(), Blocks.STONE.defaultBlockState());
        PluggableDefinition def = BCSiliconPlugs.lens;
        return new PluggableLens(def, holder, side, data.colour, data.isFilter);
    }

    @Override
    public Component getName(ItemStack stack) {
        LensData data = getData(stack);
        Component colour = data.colour == null ? Component.literal(LocaleUtil.localize("color.clear"))
            : ColourUtil.getTextFullTooltipSpecial(data.colour);
        String first = LocaleUtil.localize(data.isFilter ? "item.Filter.name" : "item.Lens.name");
        return colour.copy().append(" ").append(first);
    }

    public static class LensData {
        private static final String NBT_COLOUR = "colour";
        private static final String NBT_FILTER = "filter";

        public final DyeColor colour;
        public final boolean isFilter;

        public LensData(DyeColor colour, boolean isFilter) {
            this.colour = colour;
            this.isFilter = isFilter;
        }

        public LensData(ItemStack stack) {
            CompoundTag nbt = NBTUtilBC.getItemData(stack);
            int colourId = nbt.getIntOr(NBT_COLOUR, -1);
            colour = colourId >= 0 ? DyeColor.byId(colourId) : null;
            isFilter = nbt.getBooleanOr(NBT_FILTER, false);
        }

        public ItemStack writeToStack(ItemStack stack) {
            CompoundTag nbt = NBTUtilBC.getItemData(stack);
            nbt.putInt(NBT_COLOUR, colour == null ? -1 : colour.getId());
            nbt.putBoolean(NBT_FILTER, isFilter);
            return stack;
        }

        @Override
        public boolean equals(Object obj) {
            if (obj == this) return true;
            if (!(obj instanceof LensData other)) return false;
            return other.colour == colour && other.isFilter == isFilter;
        }

        @Override
        public int hashCode() {
            return Objects.hash(colour, isFilter);
        }
    }
}
