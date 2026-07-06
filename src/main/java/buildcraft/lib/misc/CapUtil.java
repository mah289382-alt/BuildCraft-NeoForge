/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.misc;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import net.minecraft.core.Direction;

import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilityProvider;

import net.neoforged.neoforge.transfer.energy.EnergyHandler;

import buildcraft.api.core.CapabilitiesHelper;
import buildcraft.api.core.IFluidHandlerAdv;
import buildcraft.api.inventory.IItemTransactor;

import buildcraft.lib.tile.item.IItemHandlerCap;

/**
 * <b>Porting note (Forge 1.12.2 -> NeoForge 1.21+):</b> the real Forge {@code CapabilityManager}/
 * {@code @CapabilityInject}/{@code CapabilityFluidHandler}/{@code CapabilityItemHandler} no longer exist, and the
 * old "wait until {@code LoaderState.INITIALIZATION}" dance is no longer meaningful (the local
 * {@link buildcraft.api.core.CapabilitiesHelper} registry is in-memory and available immediately). All three
 * capability tokens are now obtained directly via {@link CapabilitiesHelper#registerCapability(Class)}.
 * <p>
 * <b>Porting note (transfer API):</b> {@code CAP_ITEMS}/{@code CAP_FLUIDS} used to be typed to NeoForge's
 * deprecated-for-removal {@code IItemHandler}/{@code IFluidHandler}. Since this is purely a local, in-memory
 * typed-key mechanism (not wired to real NeoForge capability dispatch - see {@code
 * net.minecraftforge.common.capabilities.Capability}'s own class javadoc), retyping these is a pure
 * type-parameter change with no behavioural impact on this class itself.
 * <p>
 * {@code CAP_ITEMS} is registered under {@link IItemHandlerCap} (a small, purpose-built marker - see its own
 * class javadoc) rather than {@code IItemHandlerAdv} directly, because {@code ItemHandlerManager} sometimes
 * exposes a plain combined/wrapped handler with no checker semantics through this exact capability (its
 * registration is centralized in one place, behind an unchecked cast). {@code CAP_FLUIDS}, by contrast, is
 * registered directly under {@link IFluidHandlerAdv} (already uniquely-named, avoiding the {@code
 * Class.getName()} collision with {@code CAP_ITEMS} that the generic, type-erased {@code ResourceHandler.class}
 * would cause) - fluid capability registration happens directly at many call sites across many tiles (not
 * centralized), and every one of them genuinely passes a real {@code IFluidHandlerAdv} ({@link
 * buildcraft.lib.fluid.Tank}/{@link buildcraft.lib.fluid.TankManager} or a custom implementor), so no weaker
 * marker is needed here. {@code CAP_ENERGY} is now {@link EnergyHandler} directly - same reasoning as {@code
 * CAP_FLUIDS} (uniquely named, and every real implementor across this codebase genuinely implements it).
 */
public class CapUtil {
    @Nonnull
    public static final Capability<IItemHandlerCap> CAP_ITEMS =
        CapabilitiesHelper.registerCapability(IItemHandlerCap.class);

    @Nonnull
    public static final Capability<IFluidHandlerAdv> CAP_FLUIDS =
        CapabilitiesHelper.registerCapability(IFluidHandlerAdv.class);

    @Nonnull
    public static final Capability<IItemTransactor> CAP_ITEM_TRANSACTOR =
        CapabilitiesHelper.registerCapability(IItemTransactor.class);

    @Nonnull
    public static final Capability<EnergyHandler> CAP_ENERGY = CapabilitiesHelper.registerCapability(EnergyHandler.class);

    /** Attempts to fetch the given capability from the given provider, or returns null if either of those two are
     * null, or if {@code provider} doesn't implement {@link ICapabilityProvider} (e.g. a plain {@code BlockEntity}
     * that isn't a BuildCraft tile). */
    @Nullable
    public static <T> T getCapability(@Nullable Object provider, @Nullable Capability<T> capability, Direction facing) {
        if (!(provider instanceof ICapabilityProvider) || capability == null) {
            return null;
        }
        return ((ICapabilityProvider) provider).getCapability(capability, facing);
    }

    /** @see #getCapability(Object, Capability, Direction) */
    public static boolean hasCapability(@Nullable Object provider, @Nullable Capability<?> capability, Direction facing) {
        return getCapability(provider, capability, facing) != null;
    }
}
