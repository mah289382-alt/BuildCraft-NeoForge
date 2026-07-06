package buildcraft.api.items;

import javax.annotation.Nullable;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;

import net.neoforged.neoforge.fluids.FluidStack;

/**
 * <b>Porting note:</b> {@code net.minecraft.item.ItemStack} → {@code net.minecraft.world.item.ItemStack},
 * {@code NonNullList} → {@code net.minecraft.core.NonNullList}, {@code net.minecraftforge.fluids.FluidStack} →
 * {@code net.neoforged.neoforge.fluids.FluidStack}.
 */
public interface IItemFluidShard {
    void addFluidDrops(NonNullList<ItemStack> toDrop, @Nullable FluidStack fluid);
}
