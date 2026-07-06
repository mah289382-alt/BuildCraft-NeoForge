package buildcraft.api.items;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * <b>Porting note:</b> {@code net.minecraft.item.ItemStack} → {@code net.minecraft.world.item.ItemStack},
 * {@code NonNullList} → {@code net.minecraft.core.NonNullList}, {@code net.minecraftforge.fluids.FluidStack} →
 * {@code net.neoforged.neoforge.fluids.FluidStack}.
 * <p>
 * {@code net.neoforged.neoforge.fluids.IFluidTank} is deprecated for removal - its own class javadoc names
 * {@code ResourceHandler<FluidResource>} as the direct replacement (a single-tank handler, like {@link
 * buildcraft.lib.fluid.Tank}, just has size 1). The single-tank overload below now takes one directly.
 */
public class FluidItemDrops {

    public static IItemFluidShard item;

    public static void addFluidDrops(NonNullList<ItemStack> toDrop, FluidStack... fluids) {
        if (item != null) {
            for (FluidStack fluid : fluids) {
                item.addFluidDrops(toDrop, fluid);
            }
        }
    }

    public static void addFluidDrops(NonNullList<ItemStack> toDrop, ResourceHandler<FluidResource>... tanks) {
        if (item != null) {
            for (ResourceHandler<FluidResource> tank : tanks) {
                for (int i = 0; i < tank.size(); i++) {
                    item.addFluidDrops(toDrop, tank.getResource(i).toStack(tank.getAmountAsInt(i)));
                }
            }
        }
    }
}
