package net.minecraftforge.common.capabilities;

import javax.annotation.Nullable;

import net.minecraft.core.Direction;

/**
 * <b>Porting note:</b> Part of the local {@link Capability} compatibility shim - see {@link Capability} for
 * details. Re-implements Forge 1.12.2's {@code ICapabilityProvider} interface (returning the capability
 * instance directly, rather than NeoForge's typed {@code BlockCapability}/{@code LazyOptional} system) so that
 * BuildCraft's existing capability-provider classes continue to compile and behave the same internally.
 * {@code EnumFacing} → {@code Direction}.
 */
public interface ICapabilityProvider {

    default boolean hasCapability(Capability<?> capability, @Nullable Direction facing) {
        return getCapability(capability, facing) != null;
    }

    @Nullable
    <T> T getCapability(Capability<T> capability, @Nullable Direction facing);
}
