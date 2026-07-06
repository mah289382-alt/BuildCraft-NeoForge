/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.net.cache;

import java.io.IOException;

import it.unimi.dsi.fastutil.Hash;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenCustomHashMap;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

import net.neoforged.neoforge.fluids.FluidStack;

import buildcraft.lib.net.PacketBufferBC;

public class NetworkedFluidStackCache extends NetworkedObjectCache<FluidStack> {
    private static final int FLUID_AMOUNT = 1;

    // Porting note: see NetworkedObjectCache's own porting note - this FluidStack(Fluids.WATER, ...) used to be
    // constructed eagerly right here, which touches the fluid's registry Holder#components() far too early
    // (this cache is built from a static field, during mod construction). Wrapped in a Supplier so it's only
    // actually built on first real access.
    public NetworkedFluidStackCache() {
        super(() -> new FluidStack(Fluids.WATER, FLUID_AMOUNT));
    }

    @Override
    protected Object2IntMap<FluidStack> createObject2IntMap() {
        return new Object2IntOpenCustomHashMap<>(new Hash.Strategy<>() {
            @Override
            public int hashCode(FluidStack o) {
                if (o == null) return 0;
                return FluidStack.hashFluidAndComponents(o);
            }

            @Override
            public boolean equals(FluidStack a, FluidStack b) {
                if (a == null || b == null) return a == b;
                return FluidStack.isSameFluidSameComponents(a, b);
            }
        });
    }

    @Override
    protected FluidStack copyOf(FluidStack object) {
        return object.copy();
    }

    @Override
    protected void writeObject(FluidStack obj, PacketBufferBC buffer) {
        buffer.writeUtf(BuiltInRegistries.FLUID.getKey(obj.getFluid()).toString());
        // TODO: serialize fluid components for modded fluids with component data
    }

    @Override
    protected FluidStack readObject(PacketBufferBC buffer) {
        Identifier rl = Identifier.parse(buffer.readUtf(32767));
        Fluid fluid = BuiltInRegistries.FLUID.get(rl).map(net.minecraft.core.Holder::value).orElse(Fluids.EMPTY);
        return new FluidStack(fluid, FLUID_AMOUNT);
    }

    @Override
    protected String getCacheName() {
        return "FluidStack";
    }
}
