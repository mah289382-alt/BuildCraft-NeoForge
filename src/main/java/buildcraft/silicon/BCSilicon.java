/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.silicon;

import java.util.function.Consumer;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.InterModComms;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.neoforged.fml.event.lifecycle.InterModProcessEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartingEvent;

import buildcraft.api.BCModules;
import buildcraft.api.facades.FacadeAPI;

import buildcraft.lib.registry.CreativeTabManager;
import buildcraft.lib.registry.RegistryConfig;
import buildcraft.lib.registry.TagManager;
import buildcraft.lib.registry.TagManager.EnumTagType;
import buildcraft.lib.registry.TagManager.TagEntry;

import buildcraft.core.BCCore;
import buildcraft.silicon.plug.FacadeBlockStateInfo;
import buildcraft.silicon.plug.FacadeInstance;
import buildcraft.silicon.plug.FacadeStateManager;

/** <b>Porting note (Forge 1.12.2 -&gt; NeoForge 1.21+):</b> templated off the already-ported {@code BCEnergy.java}/
 * {@code BCCore.java}. The three old lifecycle events are replaced by the mod constructor (preInit equivalent)
 * and {@code FMLCommonSetupEvent} (init equivalent); there was no real postInit work beyond the proxy hook and
 * the creative-tab item assignments, which now happen in the constructor instead (see below) since they don't
 * depend on any other mod's init-order timing. {@code NetworkRegistry.INSTANCE.registerGuiHandler} is gone - the
 * same cross-module {@code IGuiHandler} gap already tracked for every other proxy in this port.
 * {@code CreativeTabManager.createTab} now returns a {@code ResourceKey<CreativeModeTab>}, not a
 * {@code CreativeTabBC} instance - matches the established convention from the already-ported {@code BCCore.java}:
 * don't keep the return value at all, just call {@code CreativeTabManager.setItem}/{@code setItemStack} with the
 * tab's name string directly. {@code FMLInterModComms.IMCEvent} (an event carrying all messages at once) is gone -
 * the modern API is pull-based: {@code InterModComms.getMessages(modId)} returns a {@code Stream} directly,
 * called during {@code InterModProcessEvent} (fired once every mod has had a chance to send messages via the
 * earlier {@code InterModEnqueueEvent}). */
@Mod(BCSilicon.MODID)
public class BCSilicon {
    public static final String MODID = "buildcraftsilicon";

    public BCSilicon(IEventBus modBus) {
        RegistryConfig.useOtherModConfigFor(MODID, BCCore.MODID);

        CreativeTabManager.createTab("buildcraft.plugs");
        CreativeTabManager.createTab("buildcraft.facades");
        FacadeAPI.registry = FacadeStateManager.INSTANCE;

        BCSiliconConfig.preInit(modBus);
        BCSiliconBlocks.preInit();
        BCSiliconPlugs.preInit();
        BCSiliconItems.preInit();
        BCSiliconStatements.preInit();
        BCSiliconModels.register(modBus);
        BCSiliconRecipes.register(modBus);
        BCSiliconMenus.register(modBus);
        NeoForge.EVENT_BUS.addListener(BCSiliconRecipes::onModifyRecipeJsons);
        // Porting note: see BCSiliconRecipes#registerAssemblyRecipes's own porting note - AssemblyRecipeBasic's
        // real ItemStacks can't safely be constructed during ModifyRecipeJsonsEvent, so registration is deferred
        // to here instead (well after that event's RecipeManager#prepare() pass completes).
        NeoForge.EVENT_BUS.addListener((ServerStartingEvent event) ->
            BCSiliconRecipes.registerAssemblyRecipes(event.getServer().registryAccess()));

        BCSiliconProxy.getProxy().fmlPreInit();

        modBus.addListener(this::onCommonSetup);
        modBus.addListener(this::onLoadComplete);
        modBus.addListener(this::onInterModProcess);
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        BCSiliconProxy.getProxy().fmlInit();
        FacadeStateManager.init();
        BCSiliconModels.fmlInit();
        BCSiliconItems.commonSetup();

        // Porting note: moved from the constructor - DeferredItem#get() throws "Trying to access unbound
        // value" if called before RegisterEvent has fired. FMLCommonSetupEvent fires after registration
        // completes.
        if (BCSiliconItems.plugFacade != null) {
            CreativeTabManager.setItemStack("buildcraft.facades", () -> {
                FacadeBlockStateInfo state = FacadeStateManager.previewState;
                FacadeInstance inst = FacadeInstance.createSingle(state, false);
                return BCSiliconItems.plugFacade.get().createItemStack(inst);
            });
        }

        if (!BCModules.TRANSPORT.isLoaded()) {
            CreativeTabManager.setItem("buildcraft.plugs", BCSiliconItems.plugGate.get());
        }
    }

    private void onLoadComplete(FMLLoadCompleteEvent event) {
        BCSiliconProxy.getProxy().fmlPostInit();
        BCSiliconModels.fmlPostInit();
    }

    private void onInterModProcess(InterModProcessEvent event) {
        InterModComms.getMessages(MODID).forEach(FacadeStateManager::receiveInterModComms);
    }

    static {
        startBatch();
        // Items
        registerTag("item.redstone_chipset").reg("redstone_chipset").locale("redstone_chipset")
            .model("redstone_chipset/");
        registerTag("item.gate_copier").reg("gate_copier").locale("gateCopier")
            .model("gatecopier_");
        registerTag("item.plug.gate").reg("plug_gate").locale("gate").model("pluggable/gate").tab("buildcraft.plugs")
            .oldReg("plug_gate");
        registerTag("item.plug.lens").reg("plug_lens").locale("lens").model("pluggable/lens").tab("buildcraft.plugs")
            .oldReg("plug_lens");
        registerTag("item.plug.pulsar").reg("plug_pulsar").locale("pulsar").model("plug_pulsar").tab("buildcraft.plugs")
            .oldReg("plug_pulsar");
        registerTag("item.plug.light_sensor").reg("plug_light_sensor").locale("light_sensor").model("plug_light_sensor")
            .tab("buildcraft.plugs").oldReg("plug_light_sensor");
        registerTag("item.plug.timer").reg("plug_timer").locale("timer").model("plug_timer")
            .tab("buildcraft.plugs").oldReg("plug_timer");
        registerTag("item.plug.facade").reg("plug_facade").locale("Facade").model("plug_facade")
            .tab("buildcraft.facades").oldReg("plug_facade");
        // Item Blocks
        registerTag("item.block.laser").reg("laser").locale("laserBlock").model("laser");
        registerTag("item.block.assembly_table").reg("assembly_table").locale("assemblyTableBlock")
            .model("assembly_table");
        registerTag("item.block.advanced_crafting_table").reg("advanced_crafting_table")
            .locale("assemblyWorkbenchBlock").model("advanced_crafting_table");
        registerTag("item.block.integration_table").reg("integration_table").locale("integrationTableBlock")
            .model("integration_table");
        registerTag("item.block.charging_table").reg("charging_table").locale("chargingTableBlock")
            .model("charging_table");
        registerTag("item.block.programming_table").reg("programming_table").locale("programmingTableBlock")
            .model("programming_table");
        // Blocks
        registerTag("block.laser").reg("laser").oldReg("laserBlock").locale("laserBlock").model("laser");
        registerTag("block.assembly_table").reg("assembly_table").oldReg("assemblyTableBlock")
            .locale("assemblyTableBlock").model("assembly_table");
        registerTag("block.advanced_crafting_table").reg("advanced_crafting_table").oldReg("advancedCraftingTableBlock")
            .locale("assemblyWorkbenchBlock").model("advanced_crafting_table");
        registerTag("block.integration_table").reg("integration_table").oldReg("integrationTableBlock")
            .locale("integrationTableBlock").model("integration_table");
        registerTag("block.charging_table").reg("charging_table").oldReg("chargingTableBlock")
            .locale("chargingTableBlock").model("charging_table");
        registerTag("block.programming_table").reg("programming_table").oldReg("programmingTableBlock")
            .locale("programmingTableBlock").model("programming_table");
        // Tiles
        registerTag("tile.laser").reg("laser");
        registerTag("tile.assembly_table").reg("assembly_table");
        registerTag("tile.advanced_crafting_table").reg("advanced_crafting_table");
        registerTag("tile.integration_table").reg("integration_table");
        registerTag("tile.charging_table").reg("charging_table");
        registerTag("tile.programming_table").reg("programming_table");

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
