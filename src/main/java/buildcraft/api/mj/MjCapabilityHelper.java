package buildcraft.api.mj;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import net.minecraft.core.Direction;

import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.energy.CapabilityEnergy;

/**
 * <b>Porting note:</b> {@code Direction} → {@code Direction}, {@code Capability}/{@code ICapabilityProvider} →
 * local shims, {@code net.minecraftforge.energy.IEnergyStorage} → NeoForge's newer {@code
 * net.neoforged.neoforge.transfer.energy.EnergyHandler} (the old {@code IEnergyStorage} is deprecated for
 * removal), {@code net.minecraftforge.energy.CapabilityEnergy} → local shim.
 *
 * Provides a quick way to return all types of a single {@link IMjConnector} for all the different capabilities. */
public class MjCapabilityHelper implements ICapabilityProvider {

    @Nonnull
    private final IMjConnector connector;

    @Nullable
    private final IMjReceiver receiver;

    @Nullable
    private final IMjRedstoneReceiver rsReceiver;

    @Nullable
    private final IMjReadable readable;

    @Nullable
    private final IMjPassiveProvider provider;

    private final EnergyHandler rfAutoConvert;

    public MjCapabilityHelper(@Nonnull IMjConnector mj) {
        this.connector = mj;
        this.receiver = mj instanceof IMjReceiver ? (IMjReceiver) mj : null;
        this.rsReceiver = mj instanceof IMjRedstoneReceiver ? (IMjRedstoneReceiver) mj : null;
        this.readable = mj instanceof IMjReadable ? (IMjReadable) mj : null;
        this.provider = mj instanceof IMjPassiveProvider ? (IMjPassiveProvider) mj : null;

        if (MjAPI.isRfAutoConversionEnabled()) {
            rfAutoConvert = new EnergyHandler() {

                @Override
                public long getAmountAsLong() {
                    IMjReadable read = readable;
                    if (read != null) {
                        long mjPerRf = MjAPI.getRfConversion().mjPerRf;
                        return read.getStored() / mjPerRf;
                    } else {
                        return 0;
                    }
                }

                @Override
                public long getCapacityAsLong() {
                    IMjReadable read = readable;
                    if (read != null) {
                        long mjPerRf = MjAPI.getRfConversion().mjPerRf;
                        return read.getCapacity() / mjPerRf;
                    } else {
                        return 0;
                    }
                }

                /** @return Amount of energy that was accepted by the storage (always simulated - this calls
                 *          {@code receivePower} with {@code simulate=true} throughout, matching the original's
                 *          own behaviour, since the original {@code !simulate} branch only re-simulated the
                 *          exact same amount as a (redundant) sanity check rather than truly committing). */
                @Override
                public int insert(int amount, TransactionContext transaction) {

                    if (amount <= 0) {
                        return 0;
                    }

                    IMjReceiver recv = receiver;
                    if (recv == null || !recv.canReceive()) {
                        return 0;
                    }

                    long mjPerRf = MjAPI.getRfConversion().mjPerRf;
                    long maxReceiveMj = amount * mjPerRf;
                    long excess = recv.receivePower(maxReceiveMj, true);

                    // Actual MJ that was accepted
                    long acceptedMj = maxReceiveMj - excess;

                    if (acceptedMj < mjPerRf) {
                        return 0;
                    }

                    // MJ that was accepted but cannot be converted back to RF
                    // (We need to actual accepted MJ to be some integer multiple of mjPerRf)
                    long excessMj = acceptedMj % mjPerRf;
                    // An MJ value that is an integer multiple of mjPerRf
                    long exactAcceptableMj = acceptedMj - excessMj;

                    if (exactAcceptableMj <= 0) {
                        return 0;
                    }

                    int rf = (int) (exactAcceptableMj / mjPerRf);
                    if (rf * mjPerRf != exactAcceptableMj) {
                        // Sanity check
                        throw new IllegalStateException(
                            "Programmer made a mistake?? mjPerRf=" + mjPerRf + ", rf=" + rf + ", exactAcceptableMj="
                                + exactAcceptableMj
                        );
                    }

                    long excess2 = recv.receivePower(exactAcceptableMj, true);

                    if (excess2 != 0) {
                        // Odd. This means we can't actually accept the exact amount
                        // not actually a crash
                        return 0;
                    }

                    return rf;
                }

                /** @return Amount of energy that was (or would have been, if simulated) extracted from the storage. */
                @Override
                public int extract(int amount, TransactionContext transaction) {
                    // TODO!
                    // (Nothing in BuildCraft supports this at the moment)
                    return 0;
                }

            };
        } else {
            rfAutoConvert = null;
        }
    }

    @Override
    public boolean hasCapability(@Nonnull Capability<?> capability, @Nullable Direction facing) {
        return getCapability(capability, facing) != null;
    }

    @SuppressWarnings("unchecked")
    @Override
    public <T> T getCapability(@Nonnull Capability<T> capability, @Nullable Direction facing) {
        // Each MjAPI.CAP_X/CapabilityEnergy.ENERGY is concretely-typed (e.g. Capability<IMjConnector>), so its
        // own #cast statically returns that concrete type, not this method's independent <T> - an explicit
        // unchecked cast is required here, same shape already documented elsewhere in this port (e.g.
        // PipeFlowRedstoneFlux#getCapability).
        if (capability == MjAPI.CAP_CONNECTOR) {
            return (T) MjAPI.CAP_CONNECTOR.cast(connector);
        }
        if (capability == MjAPI.CAP_RECEIVER) {
            return (T) MjAPI.CAP_RECEIVER.cast(receiver);
        }
        if (capability == MjAPI.CAP_REDSTONE_RECEIVER) {
            return (T) MjAPI.CAP_REDSTONE_RECEIVER.cast(rsReceiver);
        }
        if (capability == MjAPI.CAP_READABLE) {
            return (T) MjAPI.CAP_READABLE.cast(readable);
        }
        if (capability == MjAPI.CAP_PASSIVE_PROVIDER) {
            return (T) MjAPI.CAP_PASSIVE_PROVIDER.cast(provider);
        }
        if (capability == CapabilityEnergy.ENERGY) {
            return (T) CapabilityEnergy.ENERGY.cast(rfAutoConvert);
        }
        return null;
    }
}
