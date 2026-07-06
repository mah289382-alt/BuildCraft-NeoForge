/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.silicon.item;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import javax.annotation.Nonnull;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import net.minecraft.core.registries.BuiltInRegistries;


import buildcraft.api.facades.FacadeType;
import buildcraft.api.facades.IFacade;
import buildcraft.api.facades.IFacadeItem;
import buildcraft.api.transport.IItemPluggable;
import buildcraft.api.transport.pipe.IPipeHolder;
import buildcraft.api.transport.pluggable.PipePluggable;

import buildcraft.lib.item.ItemBC_Neptune;
import buildcraft.lib.misc.BlockUtil;
import buildcraft.lib.misc.LocaleUtil;
import buildcraft.lib.misc.NBTUtilBC;
import buildcraft.lib.misc.SoundUtil;
import buildcraft.lib.misc.StackUtil;
import buildcraft.lib.misc.StringUtilBC;

import buildcraft.silicon.BCSiliconPlugs;
import buildcraft.silicon.plug.FacadeBlockStateInfo;
import buildcraft.silicon.plug.FacadeInstance;
import buildcraft.silicon.plug.FacadePhasedState;
import buildcraft.silicon.plug.FacadeStateManager;
import buildcraft.silicon.plug.PluggableFacade;

public class ItemPluggableFacade extends ItemBC_Neptune implements IItemPluggable, IFacadeItem {
    // Porting note: setMaxDamage(0)/setHasSubtypes(true) (1.12) have no modern equivalent - items are
    // non-damageable by default now, and metadata subtypes don't exist at all (same conclusion already reached
    // for ItemPipeHolder/ItemWire).
    public ItemPluggableFacade(String id) {
        super(id);
    }

    @Nonnull
    public ItemStack createItemStack(FacadeInstance state) {
        ItemStack item = new ItemStack(this);
        CompoundTag nbt = NBTUtilBC.getItemData(item);
        nbt.put("facade", state.writeToNbt());
        return item;
    }

    public static FacadeInstance getStates(@Nonnull ItemStack item) {
        CompoundTag nbt = NBTUtilBC.getItemData(item);

        String strPreview = nbt.getStringOr("preview", "");
        if ("basic".equalsIgnoreCase(strPreview)) {
            return FacadeInstance.createSingle(FacadeStateManager.previewState, false);
        }

        if (!nbt.contains("facade") && nbt.contains("states")) {
            ListTag states = nbt.getListOrEmpty("states");
            // Porting note: ListTag#tagCount()/#getCompoundTagAt(int) were renamed to size()/getCompoundOrEmpty(int).
            if (!states.isEmpty()) {
                // Only migrate if we actually have a facade to migrate.
                boolean isHollow = states.getCompoundOrEmpty(0).getBooleanOr("isHollow", false);
                CompoundTag tagFacade = new CompoundTag();
                tagFacade.putBoolean("isHollow", isHollow);
                tagFacade.put("states", states);
                nbt.put("facade", tagFacade);
            }
        }

        return FacadeInstance.readFromNbt(nbt.getCompoundOrEmpty("facade"));
    }

    @Nonnull
    @Override
    public ItemStack getFacadeForBlock(BlockState state) {
        FacadeBlockStateInfo info = FacadeStateManager.validFacadeStates.get(state);
        if (info == null) {
            return StackUtil.EMPTY;
        } else {
            return createItemStack(FacadeInstance.createSingle(info, false));
        }
    }

    @Override
    public PipePluggable onPlace(@Nonnull ItemStack stack, IPipeHolder holder, Direction side, Player player,
        InteractionHand hand) {
        FacadeInstance fullState = getStates(stack);
        SoundUtil.playBlockPlace(holder.getPipeWorld(), holder.getPipePos(), fullState.phasedStates[0].stateInfo.state);
        return new PluggableFacade(BCSiliconPlugs.facade, holder, side, fullState);
    }

    // Porting note: addSubItems/isInCreativeTab dropped - same conclusion already reached for the sibling
    // ItemPluggableLens/ItemRedstoneChipset/ItemPluggableGate (no per-Item override hook exists anymore;
    // creative tab population is now CreativeModeTab.Builder#displayItems(...) at tab-definition time).

    @Override
    public Component getName(ItemStack stack) {
        // Porting note: getItemStackDisplayName(ItemStack) -> Item#getName(ItemStack), returning a Component
        // now instead of a String (matching the established ItemPaintbrush_BC8/ItemPluggableLens/ItemWire/
        // ItemPipeHolder convention).
        FacadeInstance fullState = getStates(stack);
        if (fullState.type == FacadeType.Basic) {
            Component displayName = getFacadeStateDisplayName(fullState.phasedStates[0]);
            return super.getName(stack).copy().append(": ").append(displayName);
        } else {
            return Component.literal(LocaleUtil.localize("item.FacadePhased.name"));
        }
    }

    // Porting note: ItemStack#getDisplayName() returns a Component, not a String - this method's own return
    // type was wrong (a leftover from before that mismatch was caught), not just a passthrough rename.
    public static Component getFacadeStateDisplayName(FacadePhasedState state) {
        ItemStack assumedStack = state.stateInfo.requiredStack;
        return assumedStack.getDisplayName();
    }

    // Porting note: addInformation(ItemStack, Level, List<String>, TooltipFlag) (1.12) was replaced by
    // appendHoverText(ItemStack, Item.TooltipContext, TooltipDisplay, Consumer<Component>, TooltipFlag) -
    // matching the established ItemPipeHolder convention. That method is itself @Deprecated on Item now (tooltip
    // data is meant to move onto data components instead), but it's still the only override hook BuildCraft has
    // for this dynamic, per-facade-state tooltip text, so the warning is suppressed rather than worked around.
    // The old List<String>#add(int, String) (inserting the default-state line right after the name line) has no
    // Consumer<Component> equivalent. Lines are collected first so that line can still go first.

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(
        ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag
    ) {
        FacadeInstance states = getStates(stack);
        if (states.type == FacadeType.Phased) {
            String stateString = LocaleUtil.localize("item.FacadePhased.state");
            FacadePhasedState defaultState = null;
            List<String> colourLines = new ArrayList<>();
            for (FacadePhasedState state : states.phasedStates) {
                if (state.activeColour == null) {
                    defaultState = state;
                    continue;
                }
                colourLines.add(StringUtilBC.formatSafe(stateString, LocaleUtil.localizeColour(state.activeColour), getFacadeStateDisplayName(state).getString()));
            }
            if (defaultState != null) {
                builder.accept(Component.literal(StringUtilBC.formatSafe(LocaleUtil.localize("item.FacadePhased.state_default"), getFacadeStateDisplayName(defaultState).getString())));
            }
            colourLines.forEach(line -> builder.accept(Component.literal(line)));
        } else {
            if (flag.isAdvanced()) {
                // Porting note: Block#getRegistryName() is gone - BuiltInRegistries.BLOCK.getKey(block) is the
                // modern equivalent.
                builder.accept(Component.literal(String.valueOf(BuiltInRegistries.BLOCK.getKey(states.phasedStates[0].stateInfo.state.getBlock()))));
            }
            String propertiesStart = ChatFormatting.GRAY + "" + ChatFormatting.ITALIC;
            FacadeBlockStateInfo info = states.phasedStates[0].stateInfo;
            BlockUtil.getPropertiesStringMap(info.state, info.varyingProperties)
                .forEach((name, value) -> builder.accept(Component.literal(propertiesStart + name + " = " + value)));
        }
    }

    // IFacadeItem

    @Override
    public ItemStack createFacadeStack(IFacade facade) {
        return createItemStack((FacadeInstance) facade);
    }

    @Override
    public IFacade getFacade(@Nonnull ItemStack facade) {
        return getStates(facade);
    }
}
