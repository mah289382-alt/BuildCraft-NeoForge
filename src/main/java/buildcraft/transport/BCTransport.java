/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.transport;

import java.util.function.Consumer;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.InterModComms;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.neoforged.fml.event.lifecycle.InterModProcessEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartingEvent;

import buildcraft.api.BCModules;
import buildcraft.api.core.BCLog;
import buildcraft.api.facades.FacadeAPI;
import buildcraft.api.schematics.SchematicBlockFactoryRegistry;

import buildcraft.lib.config.EnumRestartRequirement;
import buildcraft.lib.registry.CreativeTabManager;
import buildcraft.lib.registry.RegistryConfig;
import buildcraft.lib.registry.TagManager;
import buildcraft.lib.registry.TagManager.EnumTagType;
import buildcraft.lib.registry.TagManager.TagEntry;

import buildcraft.core.BCCore;
import buildcraft.silicon.plug.FacadeStateManager;
import buildcraft.transport.pipe.SchematicBlockPipe;

/** <b>Porting note (Forge 1.12.2 -&gt; NeoForge 1.21+):</b> templated directly off the already-ported {@code
 * BCSilicon.java}/{@code BCCore.java}. The three old lifecycle events are replaced by the mod constructor
 * (preInit equivalent) and {@code FMLCommonSetupEvent} (init equivalent); there was no real postInit work beyond
 * the proxy hook, which now happens in {@code FMLLoadCompleteEvent}. {@code NetworkRegistry.INSTANCE
 * .registerGuiHandler} is gone - the same cross-module {@code IGuiHandler} gap already tracked for every other
 * proxy in this port. {@code CreativeTabManager.createTab} now returns a {@code ResourceKey<CreativeModeTab>},
 * not a {@code CreativeTabBC} instance - matches the established convention: don't keep the return value at
 * all, just call {@code CreativeTabManager.setItem}/{@code setItemStack} with the tab's name string directly
 * (and since {@code BCTransportItems.pipeItemDiamond}/{@code plugBlocker} are themselves still un-ported plain
 * fields - a separate, already-flagged larger cluster, see {@code BCTransportItems.java} - these two calls are
 * left referencing those fields directly, unchanged in shape). {@code FMLInterModComms.IMCEvent}/{@code
 * IMCMessage} (an event carrying every message at once) is gone - the modern API is pull-based: {@code
 * InterModComms.getMessages(modId)} returns a {@code Stream} directly, called during {@code
 * InterModProcessEvent}; {@code message.key} (1.12 field) -&gt; {@code message.method()} (record accessor on
 * the modern {@code InterModComms.IMCMessage}). The misdirected-facade-message warn/tantrum/forward logic
 * itself is unchanged, just re-expressed as a {@code Stream#forEach} over the pulled messages instead of a
 * {@code for} loop over the old event's message list. */
@Mod(BCTransport.MODID)
public class BCTransport {
    public static final String MODID = "buildcrafttransport";

    // How much time we wasted during a tantrum
    // We ensure that this never exceeds 15 seconds, even if we receive over a million invalid IMC messages
    private static int totalTantrumTime;

    public BCTransport(IEventBus modBus) {
        RegistryConfig.useOtherModConfigFor(MODID, BCCore.MODID);

        CreativeTabManager.createTab("buildcraft.pipes");
        CreativeTabManager.createTab("buildcraft.plugs");

        BCTransportRegistries.preInit();
        BCTransportConfig.preInit(modBus);
        BCTransportBlocks.preInit();
        BCTransportPipes.preInit();
        BCTransportPlugs.preInit();
        BCTransportItems.preInit();
        BCTransportStatements.preInit();

        // Reload after all of the pipe defs have been created (which they are by now, synchronously - this
        // just also has to wait for ModConfigEvent.Loading like BCTransportConfig#preInit's own reload does,
        // since reading a config value before that fires throws "Cannot get config value before config is
        // loaded").
        modBus.addListener((ModConfigEvent.Loading event) -> BCTransportConfig.reloadConfig(EnumRestartRequirement.GAME));

        // Porting note: pipeItemDiamond's own construction is now deferred (see PipeRegistry#createItemForPipe's
        // porting note) - this setItem call is deferred to onCommonSetup, alongside plugBlocker's (which was
        // already deferred there for the same general reason - see BCTransportItems#init's own porting note).

        SchematicBlockFactoryRegistry.registerFactory("pipe", 300, SchematicBlockPipe::predicate,
            SchematicBlockPipe::new);

        BCTransportModels.register(modBus);
        BCTransportSprites.fmlPreInit(modBus);
        BCTransportMenus.register(modBus);

        BCTransportProxy.getProxy().fmlPreInit();

        NeoForge.EVENT_BUS.register(BCTransportEventDist.INSTANCE);
        NeoForge.EVENT_BUS.addListener(BCTransportRecipes::onModifyRecipeJsons);
        // Porting note: see BCTransportRecipes#registerAssemblyRecipes's own porting note.
        NeoForge.EVENT_BUS.addListener((ServerStartingEvent event) ->
            BCTransportRecipes.registerAssemblyRecipes(event.getServer().registryAccess()));
        // TextureAtlasStitchedEvent fires on the mod bus, not NeoForge.EVENT_BUS - see BCTransportEventDist's
        // class javadoc.
        modBus.addListener(BCTransportEventDist.INSTANCE::onTextureStitch);

        modBus.addListener(this::onCommonSetup);
        modBus.addListener(this::onLoadComplete);
        modBus.addListener(this::onInterModProcess);
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        BCTransportProxy.getProxy().fmlInit();
        BCTransportRegistries.init();
        BCTransportItems.init();
        CreativeTabManager.setItem("buildcraft.plugs", BCTransportItems.plugBlocker);
        CreativeTabManager.setItem("buildcraft.pipes", BCTransportItems.pipeItemDiamond);
        BCTransportModels.fmlInit();
    }

    private void onLoadComplete(FMLLoadCompleteEvent event) {
        BCTransportProxy.getProxy().fmlPostInit();
        BCTransportModels.fmlPostInit();
    }

    private void onInterModProcess(InterModProcessEvent event) {
        InterModComms.getMessages(MODID).forEach(message -> {
            if (FacadeAPI.isFacadeMessageId(message.method())) {
                // As this used to be in transport we will need to
                // pass messages on to silicon

                // Although we'll make a bit of a fuss about doing so
                BCLog.logger.warn(
                    "[transport] Recieved a facade IMC message that should be directed to 'buildcraftsilicon' instead!");

                // a bit bigger fuss
                BCLog.logger.warn("Misdirected facade IMC message", new IllegalArgumentException());

                {
                    // and a tantrum
                    int time = 1000;
                    if (time + totalTantrumTime > 15000) {
                        time = 0;
                    } else {
                        totalTantrumTime += time;
                        try {
                            Thread.sleep(time);
                        } catch (InterruptedException ignored) {
                            // We don't really care about this error
                        }
                    }
                }
                // Ok, tantrum over
                if (BCModules.SILICON.isLoaded()) {
                    FacadeStateManager.receiveInterModComms(message);
                }
            }
        });
    }

    static {
        startBatch();
        // Items
        registerTag("item.waterproof").reg("waterproof").locale("pipeWaterproof").oldReg("pipeWaterproof")
            .model("waterproof");
        registerTag("item.plug.blocker").reg("plug_blocker").locale("PipePlug").model("plug_blocker")
            .tab("buildcraft.plugs");
        registerTag("item.plug.power_adaptor").reg("plug_power_adaptor").locale("PipePowerAdapter")
            .model("plug_power_adaptor").tab("buildcraft.plugs");
        registerTag("item.wire").reg("wire").locale("pipeWire").model("wire/").tab("buildcraft.plugs");
        // Pipes
        startBatch();// Pipes
        registerTag("item.pipe.buildcrafttransport.structure").reg("pipe_structure").locale("PipeStructureCobblestone");
        registerTag("item.pipe.buildcrafttransport.wood_item").reg("pipe_wood_item").locale("PipeItemsWood");
        registerTag("item.pipe.buildcrafttransport.wood_fluid").reg("pipe_wood_fluid").locale("PipeFluidsWood");
        registerTag("item.pipe.buildcrafttransport.wood_power").reg("pipe_wood_power").locale("PipePowerWood");
        registerTag("item.pipe.buildcrafttransport.wood_rf").reg("pipe_wood_rf").locale("PipeRedstoneFluxWood");
        registerTag("item.pipe.buildcrafttransport.stone_item").reg("pipe_stone_item").locale("PipeItemsStone");
        registerTag("item.pipe.buildcrafttransport.stone_fluid").reg("pipe_stone_fluid").locale("PipeFluidsStone");
        registerTag("item.pipe.buildcrafttransport.stone_power").reg("pipe_stone_power").locale("PipePowerStone");
        registerTag("item.pipe.buildcrafttransport.stone_rf").reg("pipe_stone_rf").locale("PipeRedstoneFluxStone");
        registerTag("item.pipe.buildcrafttransport.cobblestone_item").reg("pipe_cobble_item")
            .locale("PipeItemsCobblestone");
        registerTag("item.pipe.buildcrafttransport.cobblestone_fluid").reg("pipe_cobble_fluid")
            .locale("PipeFluidsCobblestone");
        registerTag("item.pipe.buildcrafttransport.cobblestone_power").reg("pipe_cobble_power")
        .locale("PipePowerCobblestone");
        registerTag("item.pipe.buildcrafttransport.cobblestone_rf").reg("pipe_cobble_rf")
        .locale("PipeRedstoneFluxCobblestone");
        registerTag("item.pipe.buildcrafttransport.quartz_item").reg("pipe_quartz_item").locale("PipeItemsQuartz");
        registerTag("item.pipe.buildcrafttransport.quartz_fluid").reg("pipe_quartz_fluid").locale("PipeFluidsQuartz");
        registerTag("item.pipe.buildcrafttransport.quartz_power").reg("pipe_quartz_power").locale("PipePowerQuartz");
        registerTag("item.pipe.buildcrafttransport.quartz_rf").reg("pipe_quartz_rf").locale("PipeRedstoneFluxQuartz");
        registerTag("item.pipe.buildcrafttransport.gold_item").reg("pipe_gold_item").locale("PipeItemsGold");
        registerTag("item.pipe.buildcrafttransport.gold_fluid").reg("pipe_gold_fluid").locale("PipeFluidsGold");
        registerTag("item.pipe.buildcrafttransport.gold_power").reg("pipe_gold_power").locale("PipePowerGold");
        registerTag("item.pipe.buildcrafttransport.gold_rf").reg("pipe_gold_rf").locale("PipeRedstoneFluxGold");
        registerTag("item.pipe.buildcrafttransport.sandstone_item").reg("pipe_sandstone_item")
            .locale("PipeItemsSandstone");
        registerTag("item.pipe.buildcrafttransport.sandstone_fluid").reg("pipe_sandstone_fluid")
            .locale("PipeFluidsSandstone");
        registerTag("item.pipe.buildcrafttransport.sandstone_power").reg("pipe_sandstone_power")
        .locale("PipePowerSandstone");
        registerTag("item.pipe.buildcrafttransport.sandstone_rf").reg("pipe_sandstone_rf")
        .locale("PipeRedstoneFluxSandstone");
        registerTag("item.pipe.buildcrafttransport.iron_item").reg("pipe_iron_item").locale("PipeItemsIron");
        registerTag("item.pipe.buildcrafttransport.iron_fluid").reg("pipe_iron_fluid").locale("PipeFluidsIron");
        registerTag("item.pipe.buildcrafttransport.iron_power").reg("pipe_iron_power").locale("PipePowerIron");
        registerTag("item.pipe.buildcrafttransport.iron_rf").reg("pipe_iron_rf").locale("PipeRedstoneFluxIron");
        registerTag("item.pipe.buildcrafttransport.diamond_item").reg("pipe_diamond_item").locale("PipeItemsDiamond");
        registerTag("item.pipe.buildcrafttransport.diamond_fluid").reg("pipe_diamond_fluid")
            .locale("PipeFluidsDiamond");
        registerTag("item.pipe.buildcrafttransport.diamond_power").reg("pipe_diamond_power").locale("PipePowerDiamond");
        registerTag("item.pipe.buildcrafttransport.diamond_rf").reg("pipe_diamond_rf").locale("PipeRedstoneFluxDiamond");
        registerTag("item.pipe.buildcrafttransport.diamond_wood_item").reg("pipe_diamond_wood_item")
            .locale("PipeItemsWoodenDiamond");
        registerTag("item.pipe.buildcrafttransport.diamond_wood_fluid").reg("pipe_diamond_wood_fluid")
            .locale("PipeFluidsWoodenDiamond");
        registerTag("item.pipe.buildcrafttransport.diamond_wood_power").reg("pipe_diamond_wood_power")
        .locale("PipePowerWoodenDiamond");
        registerTag("item.pipe.buildcrafttransport.diamond_wood_rf").reg("pipe_diamond_wood_rf")
        .locale("PipeRedstoneFluxWoodenDiamond");
        registerTag("item.pipe.buildcrafttransport.clay_item").reg("pipe_clay_item").locale("PipeItemsClay");
        registerTag("item.pipe.buildcrafttransport.clay_fluid").reg("pipe_clay_fluid").locale("PipeFluidsClay");
        registerTag("item.pipe.buildcrafttransport.void_item").reg("pipe_void_item").locale("PipeItemsVoid");
        registerTag("item.pipe.buildcrafttransport.void_fluid").reg("pipe_void_fluid").locale("PipeFluidsVoid");
        registerTag("item.pipe.buildcrafttransport.obsidian_item").reg("pipe_obsidian_item")
            .locale("PipeItemsObsidian");
        registerTag("item.pipe.buildcrafttransport.obsidian_fluid").reg("pipe_obsidian_fluid")
            .locale("PipeFluidsObsidian");
        registerTag("item.pipe.buildcrafttransport.lapis_item").reg("pipe_lapis_item").locale("PipeItemsLapis");
        registerTag("item.pipe.buildcrafttransport.daizuli_item").reg("pipe_daizuli_item").locale("PipeItemsDaizuli");
        registerTag("item.pipe.buildcrafttransport.emzuli_item").reg("pipe_emzuli_item").locale("PipeItemsEmzuli");
        registerTag("item.pipe.buildcrafttransport.stripes_item").reg("pipe_stripes_item").locale("PipeItemsStripes");

        registerTag("item.pipe.buildcrafttransport.wood_power_2").reg("pipe_wood_power_2").locale("PipePowerWood2");
        registerTag("item.pipe.buildcrafttransport.quartz_power_2").reg("pipe_quartz_power_2")
            .locale("PipePowerQuartz2");
        endBatch(TagManager.setTab("buildcraft.pipes"));
        // Item Blocks
        registerTag("item.block.filtered_buffer").reg("filtered_buffer").locale("filteredBufferBlock")
            .model("filtered_buffer");
        // Blocks
        registerTag("block.filtered_buffer").reg("filtered_buffer").oldReg("filteredBufferBlock")
            .locale("filteredBufferBlock").model("filtered_buffer");
        registerTag("block.pipe_holder").reg("pipe_holder").locale("pipeHolder");
        // Tiles
        registerTag("tile.filtered_buffer").reg("filtered_buffer");
        registerTag("tile.pipe_holder").reg("pipe_holder");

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
