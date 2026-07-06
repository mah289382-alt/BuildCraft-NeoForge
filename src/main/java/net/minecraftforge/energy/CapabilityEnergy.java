package net.minecraftforge.energy;

import net.neoforged.neoforge.transfer.energy.EnergyHandler;

import net.minecraftforge.common.capabilities.Capability;

import buildcraft.api.core.CapabilitiesHelper;

/**
 * <b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b> {@code net.minecraftforge.energy.CapabilityEnergy} no longer
 * exists (NeoForge replaced it with {@code net.neoforged.neoforge.capabilities.Capabilities.Energy}). This is a
 * small local shim providing an {@code ENERGY} token compatible with the local
 * {@link net.minecraftforge.common.capabilities.Capability} shim, so existing 1.12.2-style code referring to
 * {@code CapabilityEnergy.ENERGY} keeps compiling. It is not wired into NeoForge's capability dispatch.
 * <p>
 * <b>Porting note (transfer API):</b> retyped from the deprecated-for-removal {@code IEnergyStorage} to
 * {@link EnergyHandler}, matching the same migration already applied to {@code CapUtil.CAP_ITEMS}/{@code
 * CAP_FLUIDS}.
 */
public final class CapabilityEnergy {
    public static final Capability<EnergyHandler> ENERGY = CapabilitiesHelper.registerCapability(EnergyHandler.class);

    private CapabilityEnergy() {}
}
