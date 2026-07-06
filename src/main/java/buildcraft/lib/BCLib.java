/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.lib;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
import java.util.function.Consumer;

import net.minecraft.resources.Identifier;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.neoforged.neoforge.client.event.RegisterSpriteSourcesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;

import buildcraft.api.BCModules;
import buildcraft.api.core.BCLog;

import buildcraft.lib.block.VanillaPaintHandlers;
import buildcraft.lib.block.VanillaRotationHandlers;
import buildcraft.lib.chunkload.ChunkLoaderManager;
import buildcraft.lib.client.sprite.BCColourBlindSpriteSource;
import buildcraft.lib.client.sprite.BCWhiteSpriteSource;
import buildcraft.lib.command.CommandBuildCraft;
import buildcraft.lib.expression.ExpressionDebugManager;
import buildcraft.lib.fluid.FluidManager;
import buildcraft.lib.list.VanillaListHandlers;
import buildcraft.lib.marker.MarkerCache;
import buildcraft.lib.misc.ExpressionCompat;
import buildcraft.lib.net.MessageManager;
import buildcraft.lib.net.cache.BuildCraftObjectCaches;
import buildcraft.lib.registry.CreativeTabManager;
import buildcraft.lib.registry.RegistrationHelper;
import buildcraft.lib.registry.TagManager;
import buildcraft.lib.registry.TagManager.EnumTagType;
import buildcraft.lib.registry.TagManager.TagEntry;
import buildcraft.lib.script.ReloadableRegistryManager;
import buildcraft.lib.world.WorldEventListeners;

/**
 * BuildCraft Lib mod entry point.
 *
 * <p><b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b>
 * <ul>
 *   <li>{@code @Mod} annotation simplified — only {@code value} (modid) needed.</li>
 *   <li>The three old lifecycle events ({@code FMLPreInitializationEvent}, {@code FMLInitializationEvent},
 *       {@code FMLPostInitializationEvent}) are replaced by:
 *       <ol>
 *         <li>Mod constructor — runs immediately when the mod class is instantiated (preInit work).</li>
 *         <li>{@code FMLCommonSetupEvent} — post-registration setup (replaces init).</li>
 *         <li>{@code FMLLoadCompleteEvent} — all mods fully loaded (replaces postInit).</li>
 *       </ol></li>
 *   <li>{@code @Instance} field injection is gone — BC doesn't use it.</li>
 *   <li>{@code Loader.instance().activeModContainer()} is gone — {@code ModContainer} was only needed for
 *       {@code ForgeVersion.getResult()}, which is also gone. {@code MOD_CONTAINER} field removed.</li>
 *   <li>{@code NetworkRegistry.INSTANCE.registerGuiHandler} is gone — {@code IGuiHandler} removed.
 *       See {@code BCLibProxy} for the GUI stub.</li>
 *   <li>{@code MinecraftForge.EVENT_BUS} → {@code NeoForge.EVENT_BUS} for game events;
 *       mod-lifecycle events go on the mod event bus ({@code modBus}).</li>
 *   <li>{@code ForgeChunkManager.*} replaced — see {@code ChunkLoaderManager} porting notes.</li>
 *   <li>Server command registration: {@code FMLServerStartingEvent} → {@code RegisterCommandsEvent}
 *       on the game event bus.</li>
 * </ul>
 */
@Mod(BCLib.MODID)
public class BCLib {
    public static final String MODID = "buildcraftlib";

    // Porting note: VERSION/MC_VERSION used to be literal "$version"/"${mcversion}" placeholders that nothing
    // in this project's Gradle build ever substituted, so they were always exactly those literal strings. Real
    // substitution is now wired up via the "buildcraft_version.properties" template (see
    // src/main/templates/buildcraft_version.properties, processed by the existing generateModMetadata task in
    // build.gradle using the same mod_version/minecraft_version properties neoforge.mods.toml's own template
    // already uses), loaded from the classpath here. The "$version" fallback is kept deliberately - DEV's
    // startsWith("$") check below is how the rest of the mod tells a properly-built jar apart from one that's
    // missing its generated resources (e.g. running straight out of an IDE without the Gradle build task).
    public static final String VERSION;
    public static final String MC_VERSION;
    public static final String GIT_BRANCH = "${git_branch}";
    public static final String GIT_COMMIT_HASH = "${git_commit_hash}";
    public static final String GIT_COMMIT_MSG = "${git_commit_msg}";
    public static final String GIT_COMMIT_AUTHOR = "${git_commit_author}";

    static {
        String version = "$version";
        String mcVersion = "${mcversion}";
        try (InputStream in = BCLib.class.getClassLoader().getResourceAsStream("buildcraft_version.properties")) {
            if (in != null) {
                Properties props = new Properties();
                props.load(in);
                version = props.getProperty("version", version);
                mcVersion = props.getProperty("mcversion", mcVersion);
            }
        } catch (IOException e) {
            BCLog.logger.warn("[lib] Failed to load buildcraft_version.properties", e);
        }
        VERSION = version;
        MC_VERSION = mcVersion;
    }

    public static final boolean DEV = VERSION.startsWith("$") || Boolean.getBoolean("buildcraft.dev");

    private static final Identifier COLOUR_BLIND_SPRITE_SOURCE_ID =
        Identifier.fromNamespaceAndPath("buildcraft", "colour_blind");
    private static final Identifier WHITE_SPRITE_SOURCE_ID =
        Identifier.fromNamespaceAndPath("buildcraft", "white");

    public BCLib(IEventBus modBus) {
        // ------------------------------------------------------------------
        // preInit equivalent — called immediately when class is instantiated
        // ------------------------------------------------------------------
        try {
            BCLog.logger.info("");
        } catch (NoSuchFieldError e) {
            throw throwBadClass(e, BCLog.class);
        }
        BCLog.logger.info("Starting BuildCraft " + BCLib.VERSION);
        BCLog.logger.info("Copyright (c) the BuildCraft team, 2011-2018");
        BCLog.logger.info("https://www.mod-buildcraft.com");
        if (!GIT_COMMIT_HASH.startsWith("${")) {
            BCLog.logger.info("Detailed Build Information:");
            BCLog.logger.info("  Branch " + GIT_BRANCH);
            BCLog.logger.info("  Commit " + GIT_COMMIT_HASH);
            BCLog.logger.info("    " + GIT_COMMIT_MSG);
            BCLog.logger.info("    committed by " + GIT_COMMIT_AUTHOR);
        }
        BCLog.logger.info("");
        BCLog.logger.info("Loaded Modules:");
        for (BCModules module : BCModules.VALUES) {
            if (module.isLoaded()) {
                BCLog.logger.info("  - " + module.lowerCaseName);
            }
        }
        BCLog.logger.info("Missing Modules:");
        for (BCModules module : BCModules.VALUES) {
            if (!module.isLoaded()) {
                BCLog.logger.info("  - " + module.lowerCaseName);
            }
        }
        BCLog.logger.info("");

        ExpressionDebugManager.logger = BCLog.logger::info;
        ExpressionCompat.setup();

        BCLibRegistries.init();
        BCLibProxy.getProxy().init();
        BCLibItems.init();
        BuildCraftObjectCaches.init();

        // Register mod-bus events
        modBus.addListener(this::onCommonSetup);
        modBus.addListener(this::onLoadComplete);
        // Porting note: see BCLibProxy#registerReloadListeners' own porting note - the modern hook for resource
        // reload listeners, fired before Minecraft's resource manager seals its listener list (unlike
        // FMLLoadCompleteEvent, which is too late). Only ever fires on the client; harmless to register
        // unconditionally on a dedicated server, since it then simply never fires.
        modBus.addListener((net.neoforged.neoforge.client.event.AddClientReloadListenersEvent event) ->
            BCLibProxy.getProxy().registerReloadListeners(event));

        // Register DeferredRegisters with the mod bus
        RegistrationHelper.register(modBus);
        // FluidManager.register(modBus) also auto-subscribes its @SubscribeEvent methods (onModelsBaked,
        // onRegisterFluidModels) via modBus.register(FluidManager.class) - don't double-register them here.
        FluidManager.register(modBus);
        // Porting note: CreativeTabManager.register(modBus) (wiring its own DeferredRegister<CreativeModeTab>)
        // was never actually called anywhere in this port - every custom tab built via createTab(...) was
        // therefore never really registered at all. BuildCreativeModeTabContentsEvent (the event that actually
        // populates a tab's contents - see CreativeTabManager#onBuildContents's own porting note) was also never
        // handled anywhere. Both wired up here; together they're why no BuildCraft item ever appeared in any
        // creative tab, custom or vanilla.
        CreativeTabManager.register(modBus);
        modBus.addListener(CreativeTabManager::onBuildContents);
        // Porting note: registers the single BC wrapper payload (buildcraftlib:message) that carries every
        // IMessage - see MessageManager's class javadoc. Without this, every packet send in the mod was a
        // silent no-op (tile render sync, engine rotation, markers, pipes, GUIs...).
        modBus.addListener(buildcraft.lib.net.MessageManager::onRegisterPayloads);
        // Clientbound handling must be registered separately in NeoForge 26 (client-only mod-bus event) -
        // see MessageManager#onRegisterClientPayloads.
        if (net.neoforged.fml.loading.FMLEnvironment.getDist().isClient()) {
            modBus.addListener(buildcraft.lib.net.MessageManager::onRegisterClientPayloads);
        }
        modBus.addListener((RegisterSpriteSourcesEvent event) -> {
            event.register(COLOUR_BLIND_SPRITE_SOURCE_ID, BCColourBlindSpriteSource.MAP_CODEC);
            event.register(WHITE_SPRITE_SOURCE_ID, BCWhiteSpriteSource.MAP_CODEC);
        });
        // textureStitchPost/modelBake are plain mod-bus events (not @SubscribeEvent), so they need an explicit
        // listener here rather than being picked up by NeoForge.EVENT_BUS.register(BCLibEventDist.class) below.
        modBus.addListener(BCLibEventDist::textureStitchPost);
        modBus.addListener(BCLibEventDist::modelBake);
        // TODO: RegistryConfig.buildSpec() — wire ModConfigSpec once RegistryConfig is finalized

        // Porting note: RegisterTicketControllersEvent is a mod-bus event (IModBusEvent) - confirmed via its own
        // package (net.neoforged.neoforge.common.world.chunk) and ChunkLoaderManager#onRegisterTicketControllers's
        // own javadoc example. Registering it on NeoForge.EVENT_BUS (the game bus) throws
        // "IModBusEvent events are not allowed on the common NeoForge bus!" - needs modBus instead.
        modBus.addListener(ChunkLoaderManager::onRegisterTicketControllers);

        // Game event bus — chunk loading and commands
        NeoForge.EVENT_BUS.register(BCLibEventDist.class);
        NeoForge.EVENT_BUS.register(WorldEventListeners.class);
        NeoForge.EVENT_BUS.addListener(BCLib::onRegisterCommands);
        // Porting note: see BCLibProxy#onServerStarting's own porting note (GuideManager's deferred content
        // generation). Registered unconditionally on both dists - the proxy hook itself no-ops on the server.
        NeoForge.EVENT_BUS.addListener((ServerStartingEvent event) -> BCLibProxy.getProxy().onServerStarting());
    }

    // -------------------------------------------------------------------------
    // FMLCommonSetupEvent — replaces FMLInitializationEvent
    // -------------------------------------------------------------------------

    private void onCommonSetup(FMLCommonSetupEvent event) {
        BCLibProxy.getProxy().commonSetup();

        BCLibRegistries.fmlInit(); // no-op but kept for compatibility
        VanillaListHandlers.fmlInit();
        VanillaPaintHandlers.fmlInit();
        VanillaRotationHandlers.fmlInit();

        // RegistrationHelper.registerOredictEntries() is a no-op in NeoForge (OreDictionary removed)

        // All mods' RegisterEvents have fired by the time FMLCommonSetupEvent runs (regardless of mod
        // load order), so every DeferredItem/DeferredBlock holder collected via oldReg(...) tags is live now.
        RegistrationHelper.flushMigrations();
    }

    // -------------------------------------------------------------------------
    // FMLLoadCompleteEvent — replaces FMLPostInitializationEvent
    // -------------------------------------------------------------------------

    private void onLoadComplete(FMLLoadCompleteEvent event) {
        ReloadableRegistryManager.loadAll();
        BCLibProxy.getProxy().postInit();
        BuildCraftObjectCaches.postInit();
        VanillaListHandlers.fmlPostInit();
        MarkerCache.postInit();
        MessageManager.fmlPostInit();
        FluidManager.sealRegistration();
    }

    // -------------------------------------------------------------------------
    // Command registration — replaces FMLServerStartingEvent
    // -------------------------------------------------------------------------

    private static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(CommandBuildCraft.register());
    }

    // -------------------------------------------------------------------------
    // Utilities
    // -------------------------------------------------------------------------

    public static Error throwBadClass(Error e, Class<?> cls) throws Error {
        throw new Error(
            "Bad " + cls + " loaded from " + cls.getClassLoader() + " domain: " + cls.getProtectionDomain(), e
        );
    }

    // -------------------------------------------------------------------------
    // Static initializer — tag registration (unchanged logic)
    // -------------------------------------------------------------------------

    static {
        startBatch();
        registerTag("item.guide").reg("guide").locale("buildcraft.guide").model("guide").tab("vanilla.misc");
        registerTag("item.guide.note").reg("guide_note").locale("buildcraft.guide_note").model("guide_note")
            .tab("vanilla.misc");
        registerTag("item.debugger").reg("debugger").locale("debugger").model("debugger").tab("vanilla.misc");
        endBatch(TagManager.prependTags("buildcraft:", EnumTagType.MODEL_LOCATION));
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
