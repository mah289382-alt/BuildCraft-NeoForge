/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.silicon.item;

import java.util.function.Consumer;

import javax.annotation.Nonnull;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;

import buildcraft.api.transport.IItemPluggable;
import buildcraft.api.transport.pipe.IPipeHolder;
import buildcraft.api.transport.pluggable.PipePluggable;
import buildcraft.api.transport.pluggable.PluggableDefinition;

import buildcraft.lib.item.ItemBC_Neptune;
import buildcraft.lib.misc.LocaleUtil;
import buildcraft.lib.misc.NBTUtilBC;
import buildcraft.lib.misc.SoundUtil;
import buildcraft.lib.misc.StackUtil;

import buildcraft.silicon.BCSiliconPlugs;
import buildcraft.silicon.gate.GateVariant;
import buildcraft.silicon.plug.PluggableGate;

/** <b>Porting note:</b> {@code getItemStackDisplayName(ItemStack)} (per-stack translation) has no modern
 * equivalent (per {@code ItemBC_Neptune}'s own porting note, {@code Item#getDescriptionId()} is {@code final}
 * now) - moved to the real modern per-stack display-name hook, {@code Item#getName(ItemStack)}.
 * {@code addInformation(ItemStack, Level, List<String>, TooltipFlag)} -&gt; vanilla's modern
 * {@code appendHoverText(...)} (deprecated but still the live Java-side tooltip hook, matching the established
 * {@code ItemList_BC8}/{@code ItemGateCopier} convention). {@code addSubItems} (creative-tab metadata
 * enumeration of every material/logic/modifier combination) and {@code addModelVariants} are both dropped -
 * neither has a per-Item override hook any more (same conclusion already reached for the sibling
 * {@code ItemRedstoneChipset}/{@code ItemGateCopier}); populating the creative tab with every gate variant and
 * giving each a distinct model now both need to happen elsewhere (tab-definition-time {@code displayItems}, and
 * a custom {@code ItemModel}/component-keyed render mechanism respectively), not as Item overrides. */
public class ItemPluggableGate extends ItemBC_Neptune implements IItemPluggable {
    public ItemPluggableGate(String id) {
        super(id);
    }

    public static GateVariant getVariant(@Nonnull ItemStack stack) {
        return new GateVariant(NBTUtilBC.getItemData(stack).getCompoundOrEmpty("gate"));
    }

    @Nonnull
    public ItemStack getStack(GateVariant variant) {
        ItemStack stack = new ItemStack(this);
        NBTUtilBC.getItemData(stack).put("gate", variant.writeToNBT());
        return stack;
    }

    @Override
    public PipePluggable onPlace(@Nonnull ItemStack stack, IPipeHolder holder, Direction side, Player player, InteractionHand hand) {
        GateVariant variant = getVariant(stack);
        SoundUtil.playBlockPlace(holder.getPipeWorld(), holder.getPipePos(), variant.material.block.defaultBlockState());
        PluggableDefinition def = BCSiliconPlugs.gate;
        return new PluggableGate(def, holder, side, variant);
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.literal(getVariant(StackUtil.asNonNull(stack)).getLocalizedName());
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(
        ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder,
        TooltipFlag flag
    ) {
        GateVariant variant = getVariant(StackUtil.asNonNull(stack));

        builder.accept(Component.literal(LocaleUtil.localize("gate.slots", variant.numSlots)));

        if (variant.numTriggerArgs == variant.numActionArgs) {
            if (variant.numTriggerArgs > 0) {
                builder.accept(Component.literal(LocaleUtil.localize("gate.params", variant.numTriggerArgs)));
            }
        } else {
            if (variant.numTriggerArgs > 0) {
                builder.accept(Component.literal(LocaleUtil.localize("gate.params.trigger", variant.numTriggerArgs)));
            }
            if (variant.numActionArgs > 0) {
                builder.accept(Component.literal(LocaleUtil.localize("gate.params.action", variant.numTriggerArgs)));
            }
        }
    }
}
