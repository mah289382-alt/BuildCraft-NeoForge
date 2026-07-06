/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.api.fuels;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.Fluid;

/** Shared fluid tags used to identify groups of BuildCraft fluids across modules without one module needing a
 * hard compile dependency on another's concrete fluid registration class.
 *
 * <p>
 * <b>Porting note:</b> in 1.12.2, cross-module fluid checks (e.g. "is this an oil-derived fluid?") used a direct
 * reference to {@code buildcraft.energy.BCEnergyFluids}. That's both a hard dependency on an optional module and
 * brittle if the concrete fluid list changes. The modern, decoupled way to do this is a {@link TagKey}: {@code
 * buildcraft.energy} tags its own fluids via a {@code FluidTagsProvider} (see {@code
 * buildcraft.energy.data.BCEnergyFluidTagsProvider}), and any module - including this lib-level API one - can
 * just check {@code fluid.is(BCFluidTags.OIL)} with zero compile-time coupling. */
public final class BCFluidTags {
    /** Crude oil and every fluid derived from refining it (residues, distillates, and all refined fuel grades).
     * Populated at data-gen time by {@code buildcraft.energy}'s {@code BCEnergyFluidTagsProvider}. */
    public static final TagKey<Fluid> OIL = TagKey.create(Registries.FLUID, Identifier.fromNamespaceAndPath("buildcraft", "oil"));

    private BCFluidTags() {}
}
