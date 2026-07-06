package buildcraft.api.mj;

import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * <b>Porting note:</b> {@code net.minecraftforge.energy.IEnergyStorage} → NeoForge's newer {@link
 * EnergyHandler} (the old {@code IEnergyStorage} is deprecated for removal).
 * <p>
 * {@code IEnergyStorage#canReceive()}/{@code canExtract()} don't exist on {@code EnergyHandler} at all - its own
 * class javadoc says "the only way to know if a handler will accept... is to try to insert it". {@link #create}
 * replicates the old introspect-once-at-construction-time behaviour by trying a small simulated insert/extract
 * once, rather than always building the most permissive {@code OfBoth} wrapper regardless of whether the
 * handler can actually do both.
 *
 * Automatic conversion utility class for treating an RF {@link EnergyHandler} in the MJ API. */
public class MjToRfAutoConvertor implements IMjReadable {

    final EnergyHandler rf;
    private final boolean canReceive;
    private final boolean canExtract;

    /** @return An {@link MjToRfAutoConvertor} that may implement {@link IMjPassiveProvider} and/or {@link IMjReceiver}
     *         if the given storage can provide/receive energy, or null if the given storage is null, or if
     *         RF&lt;-&gt;MJ autoconversion is not enabled ( {@link MjAPI#isRfAutoConversionEnabled()} ) */
    public static MjToRfAutoConvertor create(EnergyHandler rf) {

        if (rf == null) {
            return null;
        }

        if (!MjAPI.isRfAutoConversionEnabled()) {
            return null;
        }

        boolean canReceive;
        boolean canExtract;
        try (Transaction tx = Transaction.openRoot()) {
            canReceive = rf.insert(1, tx) > 0;
        }
        try (Transaction tx = Transaction.openRoot()) {
            canExtract = rf.extract(1, tx) > 0;
        }

        if (canReceive) {
            if (canExtract) {
                return new OfBoth(rf, true, true);
            } else {
                return new OfReceiver(rf, true, false);
            }
        } else {
            if (canExtract) {
                return new OfProvider(rf, false, true);
            } else {
                return new MjToRfAutoConvertor(rf, false, false);
            }
        }
    }

    /** @return An {@link MjToRfAutoConvertor} that may implements {@link IMjReceiver} if the given storage can receive
     *         energy, or null if the given storage is null, or if RF&lt;-&gt;MJ autoconversion is not enabled (
     *         {@link MjAPI#isRfAutoConversionEnabled()} ) */
    public static IMjReceiver createReceiver(EnergyHandler rf) {
        MjToRfAutoConvertor convertor = create(rf);
        if (convertor instanceof IMjReceiver) {
            return (IMjReceiver) convertor;
        } else {
            return null;
        }
    }

    /** @return An {@link MjToRfAutoConvertor} that may implements {@link IMjPassiveProvider} if the given storage can
     *         provide energy, or null if the given storage is null, or if RF&lt;-&gt;MJ autoconversion is not enabled (
     *         {@link MjAPI#isRfAutoConversionEnabled()} ) */
    public static IMjPassiveProvider createProvider(EnergyHandler rf) {
        MjToRfAutoConvertor convertor = create(rf);
        if (convertor instanceof IMjPassiveProvider) {
            return (IMjPassiveProvider) convertor;
        } else {
            return null;
        }
    }

    MjToRfAutoConvertor(EnergyHandler storage, boolean canReceive, boolean canExtract) {
        this.rf = storage;
        this.canReceive = canReceive;
        this.canExtract = canExtract;
    }

    /** @return true. (Redstone-like engines are expected to not connect due to this class never implementing
     *         {@link IMjRedstoneReceiver}) */
    @Override
    public boolean canConnect(IMjConnector other) {
        return true;
    }

    @Override
    public long getStored() {
        return rf.getAmountAsLong() * MjAPI.getRfConversion().mjPerRf;
    }

    @Override
    public long getCapacity() {
        return rf.getCapacityAsLong() * MjAPI.getRfConversion().mjPerRf;
    }

    long implGetPowerRequested() {
        if (!canReceive) {
            return 0;
        }
        int accepted;
        try (Transaction tx = Transaction.openRoot()) {
            accepted = rf.insert(Integer.MAX_VALUE, tx);
        }
        if (accepted > 0) {
            return accepted * MjAPI.getRfConversion().mjPerRf;
        }
        return 0;
    }

    /** @return excess */
    long implReceivePower(long microJoules, boolean simulate) {
        if (!canReceive) {
            return microJoules;
        }

        long mjPerRf = MjAPI.getRfConversion().mjPerRf;

        int maxRf = (int) (microJoules / mjPerRf);

        if (maxRf <= 0) {
            return microJoules;
        }

        int received;
        try (Transaction tx = Transaction.openRoot()) {
            received = rf.insert(maxRf, tx);
            if (!simulate) {
                tx.commit();
            }
        }

        return microJoules - received * mjPerRf;
    }

    long implExtractPower(long min, long max, boolean simulate) {

        if (!canExtract) {
            return 0;
        }

        long mjPerRf = MjAPI.getRfConversion().mjPerRf;

        int maxRf = (int) (max / mjPerRf);

        if (maxRf <= 0) {
            return 0;
        }

        int extractedRF;
        try (Transaction tx = Transaction.openRoot()) {
            extractedRF = rf.extract(maxRf, tx);
            long extractedMJ = extractedRF * mjPerRf;
            if (extractedMJ < min) {
                return 0;
            }
            if (!simulate) {
                tx.commit();
            }
            return extractedMJ;
        }
    }
}

final class OfReceiver extends MjToRfAutoConvertor implements IMjReceiver {

    OfReceiver(EnergyHandler storage, boolean canReceive, boolean canExtract) {
        super(storage, canReceive, canExtract);
    }

    @Override
    public boolean canReceive() {
        return true;
    }

    @Override
    public long getPowerRequested() {
        return implGetPowerRequested();
    }

    @Override
    public long receivePower(long microJoules, boolean simulate) {
        return implReceivePower(microJoules, simulate);
    }
}

final class OfProvider extends MjToRfAutoConvertor implements IMjPassiveProvider {
    OfProvider(EnergyHandler storage, boolean canReceive, boolean canExtract) {
        super(storage, canReceive, canExtract);
    }

    @Override
    public long extractPower(long min, long max, boolean simulate) {
        return implExtractPower(min, max, simulate);
    }
}

final class OfBoth extends MjToRfAutoConvertor implements IMjReceiver, IMjPassiveProvider {

    OfBoth(EnergyHandler storage, boolean canReceive, boolean canExtract) {
        super(storage, canReceive, canExtract);
    }

    @Override
    public boolean canReceive() {
        return true;
    }

    @Override
    public long getPowerRequested() {
        return implGetPowerRequested();
    }

    @Override
    public long receivePower(long microJoules, boolean simulate) {
        return implReceivePower(microJoules, simulate);
    }

    @Override
    public long extractPower(long min, long max, boolean simulate) {
        return implExtractPower(min, max, simulate);
    }
}
