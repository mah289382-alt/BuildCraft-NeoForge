/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */
package buildcraft.lib.fluid;

import net.minecraft.world.level.material.Fluid;

import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Returned by {@link FluidManager#registerFluid} in place of a live {@link BCFluid} instance.
 *
 * <p><b>Porting note:</b> unlike {@code Block}/{@code Item}, {@code Fluid}'s own constructor (see {@code
 * net.minecraft.world.level.material.Fluid}) creates an "intrusive holder" for itself in {@code
 * BuiltInRegistries.FLUID} immediately - this throws {@code IllegalStateException: Registry is already frozen}
 * if the fluid is constructed any time after mod construction begins (the registry is only open for a brief
 * window during the fluid {@code RegisterEvent} itself). The old "eager construction trick" (building the
 * fluid/block up front and handing already-built instances to the {@code DeferredRegister} suppliers) therefore
 * doesn't work for {@code Fluid} the way it does for {@code Block}/{@code Item} - {@link #source}/{@link
 * #flowing}/{@link #block} must be resolved lazily via {@code .get()}, and only after {@code RegisterEvent} has
 * actually fired (safe from {@code FMLCommonSetupEvent} onward). {@link #fluidType} is the one exception: {@code
 * FluidType} isn't an intrusive-holder registry, so it's still safe to access immediately. */
public final class BCFluidEntry {
    public final BCFluidType fluidType;
    public final DeferredHolder<Fluid, BCFluid.Source> source;
    public final DeferredHolder<Fluid, BCFluid.Flowing> flowing;
    public final DeferredBlock<BCFluidBlock> block;

    BCFluidEntry(BCFluidType fluidType, DeferredHolder<Fluid, BCFluid.Source> source,
        DeferredHolder<Fluid, BCFluid.Flowing> flowing, DeferredBlock<BCFluidBlock> block) {
        this.fluidType = fluidType;
        this.source = source;
        this.flowing = flowing;
        this.block = block;
    }

    /** Safe to call any time - {@link BCFluidType} isn't an intrusive-holder registry. */
    public BCFluidType getFluidType() {
        return fluidType;
    }

    /** Only safe to call after the fluid {@code RegisterEvent} has fired (from {@code FMLCommonSetupEvent}
     * onward) - throws if called too early. */
    public BCFluid.Source getSource() {
        return source.get();
    }

    /** Only safe to call after the fluid {@code RegisterEvent} has fired (from {@code FMLCommonSetupEvent}
     * onward) - throws if called too early. */
    public BCFluid.Flowing getFlowing() {
        return flowing.get();
    }

    /** Only safe to call after the block {@code RegisterEvent} has fired (from {@code FMLCommonSetupEvent}
     * onward) - throws if called too early. */
    public BCFluidBlock getBlock() {
        return block.get();
    }
}
