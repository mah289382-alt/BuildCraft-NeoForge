/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.energy;

import java.util.function.Consumer;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;

import buildcraft.lib.registry.MigrationManager;
import buildcraft.lib.registry.RegistryConfig;
import buildcraft.lib.registry.TagManager;
import buildcraft.lib.registry.TagManager.EnumTagType;
import buildcraft.lib.registry.TagManager.TagEntry;

import buildcraft.core.BCCore;
import buildcraft.energy.data.BCEnergyFluidTagsProvider;

/** <b>Porting note (Forge 1.12.2 -&gt; NeoForge 1.21+):</b> templated off the already-ported {@code BCCore.java}/
 * {@code BCLib.java}. The three old lifecycle events ({@code FMLPreInitializationEvent}/{@code
 * FMLInitializationEvent}/{@code FMLPostInitializationEvent}) are replaced by the mod constructor (preInit
 * equivalent, runs immediately on instantiation), {@code FMLCommonSetupEvent} (init equivalent), and {@code
 * FMLLoadCompleteEvent} (postInit equivalent). {@code NetworkRegistry.INSTANCE.registerGuiHandler} is gone -
 * {@code IGuiHandler} was removed entirely; {@code BCEnergyProxy}'s GUI-opening logic needs a real redesign onto
 * NeoForge's {@code MenuProvider}/{@code MenuType} system, tracked separately (cross-module - see {@code
 * BCFactoryProxy}/{@code BCSiliconProxy}/{@code BCTransportProxy}/{@code BCRoboticsProxy}/{@code BCLibProxy}, all
 * of which still have the same {@code IGuiHandler} dependency). {@code BCEnergyConfig.validateBiomeNames()} now
 * needs a {@code RegistryAccess} (biomes are a dynamic registry), only available once the server has started -
 * moved here from postInit to a {@code ServerStartingEvent} handler on the game event bus. */
@Mod(BCEnergy.MODID)
public class BCEnergy {
    public static final String MODID = "buildcraftenergy";

    public BCEnergy(IEventBus modBus) {
        RegistryConfig.useOtherModConfigFor(MODID, BCCore.MODID);
        BCEnergyConfig.preInit();
        BCEnergyEntities.preInit();
        BCEnergyFluids.preInit();
        BCEnergyBlocks.preInit();
        BCEnergyItems.preInit();
        BCEnergyModels.register(modBus);
        BCEnergySprites.register(modBus);
        BCEnergyMenus.register(modBus);

        BCEnergyProxy.getProxy().fmlPreInit();

        modBus.addListener(this::onCommonSetup);
        modBus.addListener(this::onLoadComplete);
        modBus.addListener(this::onGatherData);

        NeoForge.EVENT_BUS.addListener(this::onServerStarting);
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        BCEnergyBlocks.commonSetup();
        registerMigrations();
        BCEnergyWorldGen.init();
        BCEnergyProxy.getProxy().fmlInit();
    }

    private void onLoadComplete(FMLLoadCompleteEvent event) {
        BCEnergyProxy.getProxy().fmlPostInit();
    }

    // Porting note: BCEnergyRecipes.init() builds FluidStacks (new FluidStack(Fluids.WATER, ...), etc.) for fuel
    // and refinery-recipe registration - FluidStack's constructor touches Holder#components(), which throws
    // "Components not bound yet" if called from either FMLCommonSetupEvent OR FMLLoadCompleteEvent (confirmed
    // both, even for vanilla holders like Fluids.WATER - component binding for the fluid registry apparently
    // doesn't complete until sometime after the whole mod-loading sequence finishes). ServerStartingEvent is
    // already used here for the same kind of "needs registries to be truly ready" reason (see this class's own
    // porting note on BCEnergyConfig.validateBiomeNames) - by the time a server/world session is actually
    // starting, registries are unquestionably fully bound. This is run-once-guarded since ServerStartingEvent
    // can fire more than once per game process (e.g. "Reload" in a dev environment).
    private boolean recipesInitialized;

    private void onServerStarting(ServerStartingEvent event) {
        BCEnergyConfig.validateBiomeNames(event.getServer().registryAccess());
        if (!recipesInitialized) {
            recipesInitialized = true;
            BCEnergyRecipes.init();
        }
    }

    /** Generates {@code data/buildcraft/tags/fluid/oil.json}, tagging every fluid this module registers with
     * {@link buildcraft.api.fuels.BCFluidTags#OIL} - see {@link BCEnergyFluidTagsProvider}. */
    private void onGatherData(GatherDataEvent.Server event) {
        event.addProvider(new BCEnergyFluidTagsProvider(event.getGenerator().getPackOutput(), event.getLookupProvider()));
    }

    /** <b>Porting note:</b> {@code BCFluidEntry#getBlock()} is deferred (see {@code FluidManager}'s own porting
     * note) - only safe to call from {@code FMLCommonSetupEvent} onward, unlike 1.12's synchronous-in-constructor
     * original. */
    private static void registerMigrations() {
        /** 7.99.0 */
        // Fluid registration changed from "fluid_block_[FLUID]" to "fluid_block_heat_[HEAT]_[FLUID]"
        MigrationManager.INSTANCE.addBlockMigration(BCEnergyFluids.crudeOil[0].getBlock(), "fluid_block_oil");
        MigrationManager.INSTANCE.addBlockMigration(BCEnergyFluids.fuelLight[0].getBlock(), "fluid_block_fuel");
    }

    static {
        startBatch();
        // Items
        registerTag("item.glob.oil").reg("glob_of_oil").oldReg("glob_oil").locale("globOil").model("glob_oil");

        // Item Blocks
        registerTag("item.block.mj_dynamo").reg("mj_dynamo").locale("mjDynamo").model("mj_dynamo");

        // Blocks
        registerTag("block.mj_dynamo").reg("mj_dynamo").locale("mjDynamo").model("mj_dynamo");

        // Tiles
        registerTag("tile.engine.stone").reg("engine.stone");
        registerTag("tile.engine.iron").reg("engine.iron");
        registerTag("tile.engine.rf").reg("engine.rf");
        registerTag("tile.spring.oil").reg("spring.oil");
        registerTag("tile.mj_dynamo").reg("mj_dynamo");

        endBatch(TagManager.prependTags("buildcraft:", EnumTagType.MODEL_LOCATION)
            .andThen(TagManager.setTab("buildcraft.main")));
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
