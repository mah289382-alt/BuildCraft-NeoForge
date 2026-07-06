/** Copyright (c) 2011-2015, SpaceToad and the BuildCraft Team http://www.mod-buildcraft.com
 *
 * The BuildCraft API is distributed under the terms of the MIT License. Please check the contents of the license, which
 * should be located as "LICENSE.API" in the BuildCraft source code distribution. */
package buildcraft.api.core;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;

import net.neoforged.neoforge.fluids.FluidStack;

/**
 * <b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b>
 * <ul>
 *   <li>{@code net.minecraft.block.Block} → {@code net.minecraft.world.level.block.Block}</li>
 *   <li>{@code net.minecraft.item.Item}/{@code ItemStack} → {@code net.minecraft.world.item.*}</li>
 *   <li>{@code net.minecraftforge.fluids.Fluid} → {@code net.minecraft.world.level.material.Fluid}</li>
 *   <li>{@code net.minecraftforge.fluids.FluidStack} → {@code net.neoforged.neoforge.fluids.FluidStack}</li>
 *   <li>Item damage/metadata ({@code getItemDamage}/{@code getHasSubtypes}/{@code setItemDamage}) and
 *       {@code getTagCompound} no longer exist; equality/hashing of {@link ItemStack}s is now done with the
 *       {@code isSameItemSameComponents}/{@code hashItemAndComponents} helpers.</li>
 *   <li>{@code FluidStack.amount}/{@code .tag}/{@code .isFluidEqual} → {@code getAmount()},
 *       components, and {@code isSameFluidSameComponents}.</li>
 *   <li>The {@code (item/block, amount, damage)} factory overloads were removed since items no longer have a
 *       damage/metadata value; only an {@code amount} overload remains.</li>
 * </ul>
 *
 * This class is used whenever stacks needs to be stored as keys. */
public final class StackKey {
    public final ItemStack stack;
    public final FluidStack fluidStack;

    public StackKey(FluidStack fluidStack) {
        this(null, fluidStack);
    }

    public StackKey(ItemStack stack) {
        this(stack, null);
    }

    public StackKey(ItemStack stack, FluidStack fluidStack) {
        this.stack = stack;
        this.fluidStack = fluidStack;
    }

    public static StackKey stack(Item item, int amount) {
        return new StackKey(new ItemStack(item, amount));
    }

    public static StackKey stack(Block block, int amount) {
        return new StackKey(new ItemStack(block, amount));
    }

    public static StackKey stack(Item item) {
        return new StackKey(new ItemStack(item, 1));
    }

    public static StackKey stack(Block block) {
        return new StackKey(new ItemStack(block, 1));
    }

    public static StackKey stack(ItemStack itemStack) {
        return new StackKey(itemStack);
    }

    public static StackKey fluid(Fluid fluid, int amount) {
        return new StackKey(new FluidStack(fluid, amount));
    }

    public static StackKey fluid(Fluid fluid) {
        return new StackKey(new FluidStack(fluid, 1000));
    }

    public static StackKey fluid(FluidStack fluidStack) {
        return new StackKey(fluidStack);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || o.getClass() != StackKey.class) {
            return false;
        }
        StackKey k = (StackKey) o;
        if ((stack == null ^ k.stack == null) || (fluidStack == null ^ k.fluidStack == null)) {
            return false;
        }
        if (stack != null) {
            if (!ItemStack.isSameItemSameComponents(stack, k.stack)) {
                return false;
            }
        }
        if (fluidStack != null) {
            if (!FluidStack.isSameFluidSameComponents(fluidStack, k.fluidStack) || fluidStack.getAmount() != k.fluidStack.getAmount()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public int hashCode() {
        int result = 7;
        if (stack != null) {
            result = 31 * result + ItemStack.hashItemAndComponents(stack);
        }
        result = 31 * result + 7;
        if (fluidStack != null) {
            result = 31 * result + FluidStack.hashFluidAndComponents(fluidStack);
            result = 31 * result + fluidStack.getAmount();
        }
        return result;
    }

    public StackKey copy() {
        return new StackKey(stack != null ? stack.copy() : null, fluidStack != null ? fluidStack.copy() : null);
    }
}
