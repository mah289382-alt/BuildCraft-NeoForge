package buildcraft.transport.plug;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;

import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.energy.CapabilityEnergy;

import buildcraft.api.mj.IMjReadable;
import buildcraft.api.mj.IMjReceiver;
import buildcraft.api.mj.MjAPI;
import buildcraft.api.transport.pipe.IPipeHolder;
import buildcraft.api.transport.pluggable.PipePluggable;
import buildcraft.api.transport.pluggable.PluggableDefinition;
import buildcraft.api.transport.pluggable.PluggableModelKey;

import buildcraft.transport.BCTransportItems;
import buildcraft.transport.client.model.key.KeyPlugPowerAdaptor;

public class PluggablePowerAdaptor extends PipePluggable {

    private static final AABB[] BOXES = new AABB[6];

    static {
        double ll = 0 / 16.0;
        double lu = 4 / 16.0;
        double ul = 12 / 16.0;
        double uu = 16 / 16.0;

        double min = 3 / 16.0;
        double max = 13 / 16.0;

        BOXES[Direction.DOWN.get3DDataValue()] = new AABB(min, ll, min, max, lu, max);
        BOXES[Direction.UP.get3DDataValue()] = new AABB(min, ul, min, max, uu, max);
        BOXES[Direction.NORTH.get3DDataValue()] = new AABB(min, min, ll, max, max, lu);
        BOXES[Direction.SOUTH.get3DDataValue()] = new AABB(min, min, ul, max, max, uu);
        BOXES[Direction.WEST.get3DDataValue()] = new AABB(ll, min, min, lu, max, max);
        BOXES[Direction.EAST.get3DDataValue()] = new AABB(ul, min, min, uu, max, max);
    }

    private long storedMJ = 0;

    public PluggablePowerAdaptor(PluggableDefinition definition, IPipeHolder holder, Direction side) {
        super(definition, holder, side);
    }

    public PluggablePowerAdaptor(PluggableDefinition definition, IPipeHolder holder, Direction side, CompoundTag nbt) {
        super(definition, holder, side);
        storedMJ = nbt.getLongOr("storedMJ", 0L);
    }

    @Override
    public CompoundTag writeToNbt() {
        CompoundTag nbt = super.writeToNbt();
        nbt.putLong("storedMJ", storedMJ);
        return nbt;
    }

    @Override
    public AABB getBoundingBox() {
        return BOXES[side.get3DDataValue()];
    }

    @Override
    public boolean isBlocking() {
        return true;
    }

    @Override
    public ItemStack getPickStack() {
        return new ItemStack(BCTransportItems.plugPowerAdaptor);
    }

    @Override
    @Nullable
    public PluggableModelKey getModelRenderKey(ChunkSectionLayer layer) {
        if (layer == ChunkSectionLayer.CUTOUT) {
            return new KeyPlugPowerAdaptor(side);
        }
        return null;
    }

    @SuppressWarnings({ "unchecked", "deprecation" })
    @Override
    public <T> T getCapability(@Nonnull Capability<T> cap) {
        if (cap == MjAPI.CAP_CONNECTOR || cap == MjAPI.CAP_RECEIVER || cap == MjAPI.CAP_REDSTONE_RECEIVER) {
            return holder.getPipe().getBehaviour().getCapability(cap, side);
        }
        if (MjAPI.isRfAutoConversionEnabled() && cap == CapabilityEnergy.ENERGY) {
            IMjReceiver receiver = holder.getPipe().getBehaviour().getCapability(MjAPI.CAP_RECEIVER, side);
            if (receiver == null) {
                return null;
            }
            // CapabilityEnergy.ENERGY is concretely-typed Capability<EnergyHandler>, so #cast statically
            // returns EnergyHandler, not this method's own <T> - same unchecked-cast shape already documented
            // and suppressed for PipeFlowRedstoneFlux#getCapability.
            //
            // Porting note: previously implemented the deprecated-for-removal IEnergyStorage. Migrated to
            // EnergyHandler - canReceive()/canExtract() don't exist any more (its own javadoc: "the only way to
            // know if a handler will accept... is to try"), so those checks are now made directly against
            // `receiver` (BC's own IMjReceiver) where needed instead of being separate override points.
            // receiveEnergy(int, boolean simulate) -> insert(int, TransactionContext) - the simulate/commit
            // decision moves to the caller's transaction, though `storedMJ` itself isn't snapshot-journalled
            // (kept consistent with the same simplification used elsewhere in this port).
            return (T) CapabilityEnergy.ENERGY.cast(new EnergyHandler() {

                @Override
                public int insert(int amount, TransactionContext transaction) {
                    if (amount <= 0 || !receiver.canReceive()) {
                        return 0;
                    }

                    // TODO: Validate!

                    long mjPerRf = MjAPI.getRfConversion().mjPerRf;
                    long maxReceiveMj = amount * mjPerRf + storedMJ;
                    long excess = receiver.receivePower(maxReceiveMj, false);

                    // Actual MJ that was accepted
                    long acceptedMj = maxReceiveMj - excess;

                    if (acceptedMj <= 0) {
                        return 0;
                    }

                    long acceptedRF = acceptedMj / mjPerRf;
                    long mjExcess = acceptedMj % mjPerRf;

                    if (mjExcess > 0) {
                        acceptedRF++;
                        storedMJ = mjPerRf - mjExcess;
                    }

                    return (int) acceptedRF;
                }

                @Override
                public long getCapacityAsLong() {
                    if (receiver instanceof IMjReadable) {
                        long mjPerRf = MjAPI.getRfConversion().mjPerRf;
                        return ((IMjReadable) receiver).getCapacity() / mjPerRf;
                    } else {
                        return 0;
                    }
                }

                @Override
                public long getAmountAsLong() {
                    return 0;
                }

                @Override
                public int extract(int amount, TransactionContext transaction) {
                    return 0;
                }

            });
        }
        return null;
    }
}
