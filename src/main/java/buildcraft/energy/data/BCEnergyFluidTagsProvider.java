/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.energy.data;

import java.util.concurrent.CompletableFuture;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.FluidTagsProvider;
import net.minecraft.world.level.material.Fluid;

import buildcraft.api.fuels.BCFluidTags;

import buildcraft.energy.BCEnergyFluids;

/** Tags every fluid that {@link BCEnergyFluids} registers (crude oil and all of its refined products) with
 * {@link BCFluidTags#OIL}, so other modules - like {@code buildcraft.factory}'s {@code TilePump} - can recognise
 * oil-derived fluids via {@code fluid.is(BCFluidTags.OIL)} without a hard compile dependency on this (optional)
 * module. See {@link BCFluidTags}'s javadoc for the full porting rationale. */
public class BCEnergyFluidTagsProvider extends FluidTagsProvider {
    public BCEnergyFluidTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider) {
        // "buildcraft" (not "buildcraftenergy") since that's the namespace FluidManager actually registers all
        // BuildCraft fluids under (see FluidManager's DeferredRegisters) - resolved via BCFluidEntry#getSource()
        // below, since data generation runs well after RegisterEvent has fired.
        super(output, lookupProvider, "buildcraft");
    }

    @Override
    protected void addTags(HolderLookup.Provider registries) {
        tag(BCFluidTags.OIL).add(BCEnergyFluids.allFluids.stream()
            .map(buildcraft.lib.fluid.BCFluidEntry::getSource).toArray(Fluid[]::new));
    }
}
