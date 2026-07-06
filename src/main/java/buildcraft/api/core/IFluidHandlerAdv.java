package buildcraft.api.core;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * A version of {@code ResourceHandler<FluidResource>} that can drain a fluid that a fluid filter accepts.
 *
 * <b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b>
 * <ul>
 *   <li>{@code net.minecraftforge.fluids.FluidStack} → {@code net.neoforged.neoforge.fluids.FluidStack}</li>
 *   <li>{@code net.minecraftforge.fluids.capability.IFluidHandler} → NeoForge's newer {@code
 *       ResourceHandler<FluidResource>} (the old {@code IFluidHandler} is deprecated for removal).</li>
 *   <li>{@code FluidStack} is now non-null; "nothing drained" is represented by {@link FluidStack#EMPTY}
 *       rather than {@code null}.</li>
 * </ul>
 */
public interface IFluidHandlerAdv extends ResourceHandler<FluidResource> {
    /**
     * Drains fluid out of internal tanks, distribution is left entirely to the handler.
     *
     * @param filter   A filter to filter the possible fluids that can be extracted.
     * @param maxDrain The maximum amount of fluid to drain
     * @param doDrain  If false, drain will only be simulated.
     * @return FluidStack representing the Fluid and amount that was (or would have been, if simulated) drained, or
     *         {@link FluidStack#EMPTY} if nothing was drained.
     */
    FluidStack drain(IFluidFilter filter, int maxDrain, boolean doDrain);
}
