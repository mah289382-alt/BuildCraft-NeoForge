/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.robotics;

import java.util.function.Consumer;

import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.neoforged.bus.api.IEventBus;

import buildcraft.lib.registry.RegistryConfig;
import buildcraft.lib.registry.TagManager;
import buildcraft.lib.registry.TagManager.EnumTagType;
import buildcraft.lib.registry.TagManager.TagEntry;

import buildcraft.core.BCCore;

/** <b>Porting note (Forge 1.12.2 -&gt; NeoForge 1.21+):</b> templated off the already-ported {@code BCEnergy.java}.
 * The three old lifecycle events ({@code FMLPreInitializationEvent}/{@code FMLInitializationEvent}/{@code
 * FMLPostInitializationEvent}) are replaced by the mod constructor (preInit equivalent, runs immediately on
 * instantiation) and {@code FMLCommonSetupEvent} (init equivalent). There was no real postInit work here (just
 * the proxy's {@code fmlPostInit()} hook), so {@code FMLLoadCompleteEvent} is wired up the same way for
 * consistency even though it's currently a thin pass-through. {@code NetworkRegistry.INSTANCE.registerGuiHandler}
 * is gone - {@code IGuiHandler} was removed entirely; replaced by {@link BCRoboticsGuis}/{@link BCRoboticsMenus}
 * (mirroring the already-ported {@code BCEnergyGuis}/{@code BCEnergyMenus}), registered below. */
@Mod(BCRobotics.MODID)
public class BCRobotics {
    public static final String MODID = "buildcraftrobotics";

    public BCRobotics(IEventBus modBus) {
        RegistryConfig.useOtherModConfigFor(MODID, BCCore.MODID);

        BCRoboticsBlocks.preInit();

        BCRoboticsProxy.getProxy().fmlPreInit();

        BCRoboticsMenus.register(modBus);

        modBus.addListener(this::onCommonSetup);
        modBus.addListener(this::onLoadComplete);
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        BCRoboticsProxy.getProxy().fmlInit();
        BCRoboticsRecipes.init();
    }

    private void onLoadComplete(FMLLoadCompleteEvent event) {
        BCRoboticsProxy.getProxy().fmlPostInit();
    }

    static {
        startBatch();

        // Items

        // Item Blocks
        registerTag("item.block.zone_planner").reg("zone_planner").locale("zonePlannerBlock").model("zone_planner");

        // Blocks
        registerTag("block.zone_planner").reg("zone_planner").oldReg("zonePlannerBlock").locale("zonePlannerBlock").model("zone_planner");

        // Tiles
        registerTag("tile.zone_planner").reg("zone_planner");

        endBatch(TagManager.prependTags("buildcraft:", EnumTagType.MODEL_LOCATION).andThen(TagManager.setTab("buildcraft.main")));
    }

    private static TagEntry registerTag(String id) {
        return TagManager.registerTag(id);
    }

    private static void startBatch() {
        TagManager.startBatch();
    }

    private static void endBatch(Consumer<TagEntry> consumer) {
        TagManager.endBatch(consumer);
    }
}
