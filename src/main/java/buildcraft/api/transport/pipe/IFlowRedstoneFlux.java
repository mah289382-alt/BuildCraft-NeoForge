package buildcraft.api.transport.pipe;

import net.minecraft.core.Direction;

/** <b>Porting note:</b> {@code Direction} -> {@code Direction}, {@code net.minecraftforge.energy.IEnergyStorage} ->
 * NeoForge's newer {@code net.neoforged.neoforge.transfer.energy.EnergyHandler} (the old {@code IEnergyStorage}
 * is deprecated for removal). */
public interface IFlowRedstoneFlux extends IFlowPowerLike {
    /** Makes this pipe reconfigure itself, possibly due to the addition of new modules. */
    @Override
    void reconfigure();

    /** Attempts to extract power from the {@code EnergyHandler} connected to this pipe on the given side.
     *
     * @param maxPower The Maximum amount of power that can be extracted.
     * @param from The side (of this pipe) to take power from.
     * @return The amount of power extracted. */
    int tryExtractPower(int maxPower, Direction from);
}
