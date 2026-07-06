/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.inventory.filter;

import javax.annotation.Nonnull;

import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.FuelValues;

import buildcraft.api.core.IStackFilter;

/** This interface is used with several of the functions in IItemTransfer to provide a convenient means of dealing with
 * entire classes of items without having to specify each item individually. */
public enum StackFilter implements IStackFilter {

    ALL {
        @Override
        public boolean matches(@Nonnull ItemStack stack) {
            return true;
        }
    },
    /** <b>Porting note:</b> 1.12's {@code TileEntityFurnace.getItemBurnTime(stack)} was a static global lookup.
     * Modern fuel values are data-driven and only exposed per-{@code Level} via {@code Level#fuelValues()} -
     * there's no live level available in this no-context {@code matches(ItemStack)} signature (a public BC API
     * method, so its signature can't change without breaking every implementer), so this builds its own
     * vanilla-default {@link FuelValues} once from the static registries instead. This won't reflect any
     * datapack that changes fuel values, but matches vanilla's defaults exactly. */
    FUEL {
        private final FuelValues fuelValues = FuelValues.vanillaBurnTimes(
            RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY), FeatureFlags.DEFAULT_FLAGS
        );

        @Override
        public boolean matches(@Nonnull ItemStack stack) {
            return fuelValues.burnDuration(stack) > 0;
        }
    };

    @Override
    public abstract boolean matches(@Nonnull ItemStack stack);
}
