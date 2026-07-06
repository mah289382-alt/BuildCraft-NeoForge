/*
 * Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package buildcraft.lib.fluid;

import javax.annotation.Nonnull;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;

import net.neoforged.neoforge.fluids.FluidStack;

public class SingleUseTank extends Tank {

    private static final String NBT_ACCEPTED_FLUID = "acceptedFluid";

    private FluidStack acceptedFluid;

    public SingleUseTank(@Nonnull String name, int capacity, BlockEntity tile) {
        super(name, capacity, tile);
    }

    @Override
    public int fill(FluidStack resource, boolean doFill) {
        if (resource == null) {
            return 0;
        }

        if (doFill && acceptedFluid == null) {
            acceptedFluid = resource.copyWithAmount(1);
        }

        if (acceptedFluid == null || FluidStack.isSameFluid(acceptedFluid, resource)) {
            return super.fill(resource, doFill);
        }

        return 0;
    }

    public void reset() {
        acceptedFluid = null;
    }

    public void setAcceptedFluid(Fluid fluid) {
        if (fluid == null) {
            this.acceptedFluid = null;
        } else {
            this.acceptedFluid = new FluidStack(fluid, 1);
        }
    }

    public void setAcceptedFluid(FluidStack fluid) {
        if (fluid == null) {
            this.acceptedFluid = null;
        } else {
            this.acceptedFluid = fluid.copyWithAmount(1);
        }
    }

    public FluidStack getAcceptedFluid() {
        return acceptedFluid;
    }

    @Override
    public void writeTankToNBT(CompoundTag nbt) {
        super.writeTankToNBT(nbt);
        if (acceptedFluid != null) {
            Tag tag = FluidStack.CODEC.encodeStart(NbtOps.INSTANCE, acceptedFluid).getOrThrow();
            nbt.put(NBT_ACCEPTED_FLUID, tag);
        }
    }

    @Override
    public void readTankFromNBT(CompoundTag nbt) {
        super.readTankFromNBT(nbt);
        if (nbt.get(NBT_ACCEPTED_FLUID) instanceof StringTag) {
            // Porting note: legacy format from old (pre-port) saves, where the accepted fluid was stored as just
            // its registry name string rather than a full FluidStack compound.
            setAcceptedFluid(BuiltInRegistries.FLUID.getValue(Identifier.parse(nbt.getStringOr(NBT_ACCEPTED_FLUID, ""))));
        } else {
            Tag tag = nbt.get(NBT_ACCEPTED_FLUID);
            acceptedFluid = tag == null ? null : FluidStack.CODEC.parse(NbtOps.INSTANCE, tag).result().orElse(null);
        }
    }
}
