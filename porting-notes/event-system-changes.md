# Event System — Porting Notes

## Files covered
- `buildcraft/lib/BCLibEventDist.java`
- `buildcraft/lib/script/ReloadableRegistryManager.java`

---

## Event bus split

NeoForge has **two** event buses. Subscribing to the wrong bus is a silent failure (events never fire).

| Bus | Access | What subscribes |
|-----|--------|----------------|
| **Mod bus** | `modBus` (constructor param) or `@Mod.EventBusSubscriber(bus = MOD)` | Lifecycle events, DeferredRegister, `TextureAtlasStitchedEvent`, `ModelEvent.*`, `RegisterTicketControllersEvent`, `RegisterPayloadsEvent`, `RegisterCommandsEvent` |
| **Game bus** | `NeoForge.EVENT_BUS` | Entity/level/player/tick/render events |

Old Forge's `MinecraftForge.EVENT_BUS` → **game bus** (`NeoForge.EVENT_BUS`).

---

## Event renames

| Old (Forge 1.12.2) | New (NeoForge 1.21+) | Bus |
|--------------------|----------------------|-----|
| `EntityJoinWorldEvent` | `EntityJoinLevelEvent` | game |
| `WorldEvent.Unload` | `LevelEvent.Unload` | game |
| `ClientConnectedToServerEvent` | `ClientPlayerNetworkEvent.LoggingIn` | game (client-only) |
| `TextureStitchEvent.Pre` | No equivalent — use `RegisterSpriteSourcesEvent` or atlas JSON | mod |
| `TextureStitchEvent.Post` | `TextureAtlasStitchedEvent` | **mod** |
| `ModelBakeEvent` | `ModelEvent.BakingCompleted` | **mod** |
| `RenderWorldLastEvent` | `RenderLevelStageEvent` (use `.Stage.AFTER_ENTITIES`) | game |
| `ServerTickEvent` (phase check) | `ServerTickEvent.Post` | game |
| `ClientTickEvent` (phase check) | `ClientTickEvent.Post` (`net.neoforged.neoforge.client.event`) | game |

### Critical: `LevelEvent.getLevel()` returns `LevelAccessor`

Old `WorldEvent.getWorld()` returned `World`. New `LevelEvent.getLevel()` returns `LevelAccessor`.
Cast to `Level` or `ServerLevel` as needed (use `instanceof` pattern).

---

## Removed events

| Event | Replacement |
|-------|-------------|
| `FMLServerStartingEvent.registerServerCommand(cmd)` | `RegisterCommandsEvent.getDispatcher().register(...)` |
| `FMLNetworkEvent.ClientConnectedToServerEvent` | `ClientPlayerNetworkEvent.LoggingIn` |
| `RegistryEvent.MissingMappings` | Removed — use DFU (DataFixerUpper) |

---

## `@SideOnly(Side.CLIENT)` → `@OnlyIn(Dist.CLIENT)`

| Old | New |
|-----|-----|
| `import net.minecraftforge.fml.relauncher.Side` | (removed) |
| `import net.minecraftforge.fml.relauncher.SideOnly` | (removed) |
| `@SideOnly(Side.CLIENT)` | `@OnlyIn(Dist.CLIENT)` (`net.neoforged.api.distmarker`) |
| `@SideOnly(Side.SERVER)` | Remove annotation — server-only code doesn't need it |

---

## `BCLibEventDist` status

| Handler | Status |
|---------|--------|
| `onEntityJoinWorld` | ✅ Ported |
| `onWorldUnload` | ✅ Ported |
| `onReloadFinish` | ✅ Ported |
| `onClientJoinServer` | ✅ Ported (uses `ClientPlayerNetworkEvent.LoggingIn`) |
| `serverTick` | ✅ Ported |
| `clientTick` | ✅ Ported (stubs: `MessageDebugRequest` send pending network port) |
| `textureStitchPost` | ⚠️ Stub — pending `SpriteHolderRegistry`, `FluidRenderer` port |
| `modelBake` | ⚠️ Stub — pending `ModelHolderRegistry`, `LaserRenderer_BC8`, `ModelVariableData` port |
| `renderWorldLast` | ⚠️ Stub — pending `DetachedRenderer` port |

Texture/model event handlers (`textureStitchPost`, `modelBake`) must be registered on the **mod bus**,
not the game bus. Wire via `modBus.addListener(BCLibEventDist::textureStitchPost)` etc. in BCLib constructor.
