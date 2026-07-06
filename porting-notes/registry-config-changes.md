# Registry Config — Porting Notes

## What it did in Forge 1.12.2

`RegistryConfig` let BuildCraft (and its sub-modules) gate every individual item and block behind a per-item `true/false` toggle in a mod config file. When a new item or block was about to be registered, the code called `RegistryConfig.isEnabled(item)`, which:

1. Found the "active mod" at that moment using Forge's `Loader.instance().activeModContainer()`.
2. Looked up that mod's config `File` (previously associated by calling `setRegistryConfig(modid, file)`).
3. Called `configuration.get("items", "quarry", true)` — dynamically inventing a new config line on the fly.
4. Returned the stored boolean. If false, the item was not registered.

Players could open e.g. `config/buildcraftrobotics.cfg` and flip any single item/block to `false` to skip it.

## Why it had to change

NeoForge's config system (`ModConfigSpec`) replaced the old `Configuration` API entirely. The key difference:

| Old Forge | NeoForge |
|-----------|----------|
| Ad-hoc: invent new config entries on the fly at any time | Schema-first: declare every config entry upfront at mod construction, then seal the spec with `.build()` |
| One file per module (`buildcraftlib.cfg`, `buildcraftbuilders.cfg`, …) | One file per type per mod (`buildcraft-common.toml`, etc.) |
| `Property` objects with `setLanguageKey`/`setRequiresMcRestart` | `ModConfigSpec.BooleanValue` / `ConfigValue<List<String>>` with typed accessors |

Because NeoForge requires the full schema declared before content registers, we can't invent a new boolean toggle per item at registration time — the spec is already sealed.

## What it does now

`RegistryConfig` now uses two list-style config entries (declared upfront via `buildSpec()`):

- **`disabled-items`** — a `List<String>` of item registry paths to skip (e.g. `["quarry", "wooden_pipe"]`)
- **`disabled-blocks`** — a `List<String>` of block registry paths to skip

Both live in BuildCraft's single `COMMON` config file (`buildcraft-common.toml`).

### Public API changes

| Old | New | Notes |
|-----|-----|-------|
| `setRegistryConfig(String modid, File file)` | no-op | Config is now centralized |
| `useOtherModConfigFor(String from, String to)` | no-op | Sub-modules no longer have separate config files |
| `isEnabled(Item item)` | ✓ same signature | Checks `disabled-items` list instead of per-item bool |
| `isEnabled(Block block)` | ✓ same signature | Checks `disabled-blocks` list |
| `isEnabled(String, String, String)` | ✓ same signature | Checks set directly |
| `hasItemBeenDisabled(ResourceLocation)` | `hasItemBeenDisabled(Identifier)` | `ResourceLocation` renamed to `Identifier` in MC 1.21+ |
| `hasBlockBeenDisabled(ResourceLocation)` | `hasBlockBeenDisabled(Identifier)` | Same |

### Integration required

In the main `BuildCraft.java` mod class:

```java
// In mod constructor, after DeferredRegisters are attached:
ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, RegistryConfig.buildSpec());

// On the mod event bus:
modBus.addListener(RegistryConfig::onConfigLoad);
```

## Player-facing change

Old: each item/block had its own line in its module's `.cfg` file.  
New: two lists in `buildcraft-common.toml`. To disable an item, add its registry path to the list:

```toml
[registry-toggles]
    # Registry paths of BuildCraft items/pipes to skip registering
    disabled-items = ["quarry", "mining_well"]
    # Registry paths of BuildCraft blocks to skip registering
    disabled-blocks = ["quarry"]
```
