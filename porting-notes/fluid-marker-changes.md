# Fluid & Marker System — Porting Notes

## Files covered
- `buildcraft/lib/fluid/FluidManager.java`
- `buildcraft/lib/marker/MarkerCache.java`
- `buildcraft/lib/marker/MarkerSubCache.java`

---

## `FluidManager`

### Fluid registration system — complete replacement

Old Forge (1.12.2) had a single-class fluid: extend `Fluid`, register via `FluidRegistry.registerFluid(fluid)`,
then create a `BlockFluidBase` using `Material`.

NeoForge (1.21+) uses a three-layer model:

| Layer | Old | New |
|-------|-----|-----|
| Fluid type | implicit | `FluidType` — registered via `DeferredRegister<FluidType>` with `NeoForgeRegistries.FLUID_TYPES` |
| Fluid instances | single `Fluid` subclass | Two registrations: `BaseFlowingFluid.Source` + `BaseFlowingFluid.Flowing` |
| Block form | `BlockFluidBase` (extends `Block`) | `LiquidBlock(Supplier<FlowingFluid>, BlockBehaviour.Properties)` |
| Bucket | `FluidRegistry.addBucketForFluid` | Register `BucketItem` as normal item; link via `BaseFlowingFluid.Properties` |
| Linking | implicit per-class | `BaseFlowingFluid.Properties` links source ↔ flowing ↔ block ↔ bucket |

`FluidRegistry.registerFluid` and `BlockFluidBase` are gone. `Material` is gone (MC 1.19.4+) — use
`BlockBehaviour.Properties` methods (`.liquid()`, `.replaceable()`, `.noCollission()`, etc.).

### `register(F fluid)` status

**Stubbed** — `BCFluid` and `BCFluidBlock` still reference the old Forge API and need their own ports
before the full DeferredRegister-based pipeline can be implemented. The stub preserves the early-init
guard (old: `Loader` state; new: `registrationOpen` boolean flag).

### Model registration

Old: `@SideOnly(Side.CLIENT) @SubscribeEvent ModelBakeEvent` — registered a `StateMap.Builder` that
ignored `BlockFluidBase.LEVEL` to reduce model variants.

New: `ModelEvent.BakingCompleted` — **no longer needed in practice**. Modern `LiquidBlock` blockstate
JSONs handle fluid variants declaratively; there is no equivalent to `BlockFluidBase.LEVEL` state
property in the new system.

---

## `MarkerCache`

### API changes

| Old | New |
|-----|-----|
| `EntityPlayerMP` | `net.minecraft.server.level.ServerPlayer` |
| `World` | `net.minecraft.world.level.Level` |
| `world.isRemote` | `level.isClientSide()` |
| `world.provider.getDimension()` (int) | `level.dimension()` → `ResourceKey<Level>` |
| Map key type `Integer` | `ResourceKey<Level>` |
| `Loader.instance().hasReachedState(LoaderState.POSTINITIALIZATION)` | `private static boolean postInitDone` flag |
| `Loader.instance().activeModContainer().getModId()` | Removed from log (not available outside FML event context) |

### Dimension ID type change

The old code stored dimension IDs as `int` (from `world.provider.getDimension()`).
Modern MC uses `ResourceKey<Level>` (e.g. `Level.OVERWORLD`, `Level.NETHER`, `Level.END`, or custom).
Both `cacheClient` and `cacheServer` maps changed from `Map<Integer, S>` to `Map<ResourceKey<Level>, S>`.

---

## `MarkerSubCache`

### API changes

Same MC API renames as `MarkerCache` above. Additional changes:

| Old | New |
|-----|-----|
| `int dimensionId` field | `ResourceKey<Level> dimensionKey` field |
| `world.provider.getDimension()` assignment in constructor | `world.dimension()` assignment |
| `@SideOnly(Side.CLIENT)` | `@OnlyIn(Dist.CLIENT)` |
| `MessageManager.sendTo(message, player)` | **Stubbed** — TODO when MessageManager is ported |
| `MessageManager.sendToDimension(message, dimensionId)` | **Stubbed** — TODO when MessageManager is ported; signature will change to use `ResourceKey<Level>` |

### Downstream impact: `MessageManager.sendToDimension`

This method signature will need to change from `sendToDimension(msg, int)` to
`sendToDimension(msg, ResourceKey<Level>)` when `MessageManager` is ported to the NeoForge
payload/channel API. All callers in `MarkerSubCache` pass `dimensionKey` and are commented with TODO.
