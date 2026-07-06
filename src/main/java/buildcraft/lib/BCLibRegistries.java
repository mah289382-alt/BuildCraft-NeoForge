/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib;

import buildcraft.api.core.BuildCraftAPI;
import buildcraft.api.crops.CropManager;
import buildcraft.api.fuels.BuildcraftFuelRegistry;
import buildcraft.api.recipes.BuildcraftRecipeRegistry;
import buildcraft.api.registry.BuildCraftRegistryManager;
import buildcraft.api.transport.pipe.PipeApi;

import buildcraft.lib.crops.CropHandlerPlantable;
import buildcraft.lib.crops.CropHandlerReeds;
import buildcraft.lib.fluid.CoolantRegistry;
import buildcraft.lib.fluid.FuelRegistry;
import buildcraft.lib.guide.GuideBookRegistry;
import buildcraft.lib.misc.FakePlayerProvider;
import buildcraft.lib.recipe.IntegrationRecipeRegistry;
import buildcraft.lib.recipe.RefineryRecipeRegistry;
import buildcraft.lib.registry.PluggableRegistry;
import buildcraft.lib.script.ReloadableRegistryManager;

public class BCLibRegistries {
    /**
     * Wires up BuildCraft's internal registry singletons. Call during mod construction (replaces fmlPreInit).
     * No Forge/NeoForge API calls here — purely BuildCraft-internal singleton assignment.
     */
    public static void init() {
        BuildcraftRecipeRegistry.integrationRecipes = IntegrationRecipeRegistry.INSTANCE;
        BuildcraftRecipeRegistry.refineryRecipes = RefineryRecipeRegistry.INSTANCE;
        BuildcraftFuelRegistry.fuel = FuelRegistry.INSTANCE;
        BuildcraftFuelRegistry.coolant = CoolantRegistry.INSTANCE;
        BuildCraftAPI.fakePlayerProvider = FakePlayerProvider.INSTANCE;
        PipeApi.pluggableRegistry = PluggableRegistry.INSTANCE;

        ReloadableRegistryManager dataManager = ReloadableRegistryManager.DATA_PACKS;
        BuildCraftRegistryManager.managerDataPacks = dataManager;
        dataManager.registerRegistry(GuideBookRegistry.INSTANCE);

        CropManager.setDefaultHandler(CropHandlerPlantable.INSTANCE);
        CropManager.registerHandler(CropHandlerReeds.INSTANCE);
    }

    /** @deprecated renamed to {@link #init()}. Kept as shim until all callers are updated. */
    @Deprecated
    public static void fmlPreInit() { init(); }

    public static void fmlInit() {}
}
