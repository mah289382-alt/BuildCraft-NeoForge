# BCLib Lifecycle — Porting Notes

## Files covered
- `buildcraft/lib/BCLibRegistries.java`
- `buildcraft/lib/BCLibProxy.java`

---

## `BCLibRegistries`

Minimal change — this class only assigns BuildCraft-internal singleton instances to static API fields, with no direct Forge/NeoForge API calls.

| Old | New |
|-----|-----|
| `fmlPreInit()` called from `FMLPreInitializationEvent` | Renamed to `init()`, called from mod constructor |
| `fmlPreInit()` kept as `@Deprecated` shim | Forwards to `init()` |
| `fmlInit()` (empty) | Kept unchanged |

The referenced classes (`FakePlayerProvider`, `CropHandlerPlantable`, `PluggableRegistry`, etc.) still use old MC imports and will be ported in their own passes.

---

## `BCLibProxy`

### `@SidedProxy` replacement

The old `@SidedProxy(modId = BCLib.MODID)` annotation automatically injected either `ServerProxy` or `ClientProxy` depending on the current logical side. This annotation is gone in NeoForge.

**Replacement:** `FMLEnvironment.dist` ternary in the static field initializer:
```java
private static final BCLibProxy PROXY = FMLEnvironment.dist == Dist.CLIENT ? new ClientProxy() : new ServerProxy();
```

This is safe: Java's ternary operator only evaluates one branch at runtime, so `new ClientProxy()` never executes on the server. Since the JVM loads classes lazily (only on first use), `ClientProxy.class` is never loaded on the server, which prevents `NoClassDefFoundError` for client-only classes like `Minecraft`.

### `IGuiHandler` removal

`net.minecraftforge.fml.common.network.IGuiHandler` is gone. The old system opened GUI containers via integer ID + `NetworkRegistry.registerGuiHandler()`. NeoForge replaced this with `MenuType<T extends AbstractContainerMenu>` registration via `DeferredRegister`, with screens attached client-side.

`getServerGuiElement`/`getClientGuiElement` are kept as `@Deprecated` stubs returning `null`. These must be replaced with proper `MenuProvider` / `MenuType` implementations when the GuideBook screen is ported.

### Method renames

| Old | New |
|-----|-----|
| `fmlPreInit()` | `init()` |
| `fmlInit()` | `commonSetup()` |
| `fmlPostInit()` | `postInit()` |
| Old names kept as `@Deprecated` shims | Forward to renamed methods |

### API changes in `ClientProxy`

| Old | New |
|-----|-----|
| `Minecraft.getMinecraft()` | `Minecraft.getInstance()` |
| `Minecraft.mcDataDir` | `Minecraft.getInstance().gameDirectory` |
| `WorldClient` | `net.minecraft.client.multiplayer.ClientLevel` |
| `WorldServer` | `net.minecraft.server.level.ServerLevel` |
| `world.addScheduledTask(task)` | `serverLevel.getServer().execute(task)` |
| `tile.hasWorld()` / `tile.getWorld()` | `tile.hasLevel()` / `tile.getLevel()` |
| `DimensionManager.getWorld(dim)` | `server.getLevel(level.dimension())` |
| `IReloadableResourceManager.registerReloadListener` | `ReloadableResourceManager.registerReloadListener` (same name, new package: `net.minecraft.server.packs.resources`) |
| `manager.getResource(id).getInputStream()` | `manager.getResource(id).get().open()` (returns `Optional<Resource>`) |
| `@SideOnly(Side.CLIENT)` | `@OnlyIn(Dist.CLIENT)` from `net.neoforged.api.distmarker` |
| `ObfuscationReflectionHelper.getPrivateValue(...)` | Not needed — Mojang mappings give readable field names; use direct field access |
| `FMLServerHandler.instance().getServer()` | `ServerLifecycleHooks.getCurrentServer()` |

### Known stubs

| Stub | Reason | What to do |
|------|--------|------------|
| `getPlayerForContext(Object ctx)` | `MessageContext` type gone; network API rewritten | Port when `MessageManager` is migrated to NeoForge payload/channel API |
| `getLoadedResourcePackFiles()` returns empty | Resource-pack file discovery API changed | Port using `PackRepository.getAvailablePacks()` + `Pack` API |
| `getClientGuiElement` returns null | IGuiHandler gone | Port GuideBook/GuideNote to `MenuType` + `Screen` |
| Message handler registration in `init()` | Old `MessageManager.registerMessageClass` gone | Port when `MessageManager` is ported |
