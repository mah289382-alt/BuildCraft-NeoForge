# BCLib Main Entry Point — Porting Notes

## File: `buildcraft/lib/BCLib.java`

---

## Lifecycle mapping

| Old (Forge 1.12.2) | New (NeoForge 1.21+) |
|--------------------|----------------------|
| `@Mod(modid = "buildcraftlib", name = "...", version = "...", ...)` | `@Mod("buildcraftlib")` — all extra fields gone |
| `@Instance(MODID) public static BCLib INSTANCE` | Removed — NeoForge injects via constructor |
| `public static ModContainer MOD_CONTAINER` | Removed — only used for ForgeVersion check (also gone) |
| `@Mod.EventHandler void preInit(FMLPreInitializationEvent)` | Mod constructor `BCLib(IEventBus modBus)` |
| `@Mod.EventHandler void init(FMLInitializationEvent)` | `void onCommonSetup(FMLCommonSetupEvent)` |
| `@Mod.EventHandler void postInit(FMLPostInitializationEvent)` | `void onLoadComplete(FMLLoadCompleteEvent)` |
| `@Mod.EventHandler void serverStarting(FMLServerStartingEvent)` | `static void onRegisterCommands(RegisterCommandsEvent)` on game bus |

---

## Event bus split

NeoForge has **two** event buses:
- **Mod bus** (`modBus` — passed to constructor) — lifecycle events, DeferredRegister, config, model loading.
- **Game bus** (`NeoForge.EVENT_BUS`) — game events (player join, level load, render, etc.).

Old Forge's `MinecraftForge.EVENT_BUS` was only the game bus; there was no mod bus concept.

### What goes where

| Registration | Bus |
|-------------|-----|
| `FMLCommonSetupEvent` | mod bus |
| `FMLLoadCompleteEvent` | mod bus |
| `ModelEvent.BakingCompleted` | mod bus |
| `RegisterTicketControllersEvent` (chunk loading) | game bus |
| `RegisterCommandsEvent` | game bus |
| `BCLibEventDist` (tick events, world events) | game bus |

---

## Removed calls

| Old call | Reason removed |
|---------|---------------|
| `Loader.instance().activeModContainer()` | FML Loader API gone; `ModContainer` no longer needed |
| `NetworkRegistry.INSTANCE.registerGuiHandler(...)` | `IGuiHandler` system gone; see `BCLibProxy` TODOs |
| `ForgeChunkManager.getConfig().get(...)` | `ForgeChunkManager` config API gone |
| `ForgeChunkManager.syncConfigDefaults()` | Gone |
| `ForgeChunkManager.setForcedChunkLoadingCallback(...)` | Replaced by `TicketController` validation callback |
| `MinecraftForge.EVENT_BUS.register(MigrationManager.INSTANCE)` | `RegistryEvent.MissingMappings` gone |
| `MinecraftForge.EVENT_BUS.register(FluidManager.class)` | Moved to mod bus (`ModelEvent.BakingCompleted`) |

---

## Outstanding TODOs in BCLib.java

1. **RegistryConfig integration** — `RegistryConfig.buildSpec()` needs to be wired:
   ```java
   ModConfigSpec spec = RegistryConfig.buildSpec();
   ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, spec);
   modBus.addListener(RegistryConfig::onConfigLoad);
   ```
2. **CreativeTabManager** — `CreativeTabManager.register(modBus)` must be called in the constructor.
3. **MessageManager** — all `registerMessageClass` calls are stubs; full NeoForge payload registration pending.
4. **BCLibSprites** — `BCLibSprites.fmlPreInitClient()` called in `ClientProxy.init()` — needs porting.
