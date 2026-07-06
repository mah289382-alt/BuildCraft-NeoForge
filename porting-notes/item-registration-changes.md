# Item Registration — Porting Notes

## Files covered
- `buildcraft/lib/item/IItemBuildCraft.java`
- `buildcraft/lib/item/ItemBC_Neptune.java`
- `buildcraft/lib/item/ItemGuide.java`
- `buildcraft/lib/item/ItemGuideNote.java`
- `buildcraft/lib/item/ItemDebugger.java`
- `buildcraft/lib/BCLibItems.java`
- `buildcraft/lib/misc/AdvancementUtil.java`

---

## `IItemBuildCraft` / `ItemBC_Neptune`

### What changed

| Old (Forge 1.12.2) | New (NeoForge 1.21+) |
|--------------------|----------------------|
| `item.setUnlocalizedName(name)` in `init()` | Removed — translation key derived automatically from registry name via lang JSON |
| `item.setRegistryName(name)` in `init()` | Removed — registry name set at `DeferredRegister.register(name, supplier)` call |
| `item.setCreativeTab(tab)` in `init()` | Removed — items placed in tabs via `BuildCreativeModeTabContentsEvent` on mod bus |
| `ModelLoader.setCustomModelResourceLocation(item, meta, loc)` | Removed — model system is now purely JSON-driven (`assets/buildcraft/models/item/xxx.json`) |
| `gnu.trove.map.hash.TIntObjectHashMap` (per-damage model variants) | Removed — no item meta/damage model variants in modern MC |
| `@SideOnly(Side.CLIENT)` | Removed — use `@OnlyIn(Dist.CLIENT)` if needed, but model registration no longer requires it |
| `Item()` (no-arg constructor) | `Item(Item.Properties)` — `Item.Properties` required; `ItemBC_Neptune` creates a default one |
| `getSubItems(CreativeTabs, NonNullList<ItemStack>)` | Removed — populate tabs via `BuildCreativeModeTabContentsEvent` |
| `isInCreativeTab(tab)` | Removed |

### What stayed the same
- `id()` method — still used to look up tags in `TagManager`
- `init()` hook — kept as a no-op default; subclasses may override for post-construction setup

---

## `BCLibItems`

### What changed

| Old | New |
|-----|-----|
| `public static ItemGuide guide` | `public static DeferredItem<ItemGuide> guide` |
| `HELPER.addForcedItem(new ItemGuide("item.guide"))` returns `ItemGuide` | `HELPER.addForcedItem("item.guide", () -> new ItemGuide("item.guide"))` returns `DeferredItem<ItemGuide>` |
| Called during `FMLPreInitializationEvent` via `fmlPreInit()` | Called during mod construction via `init()` — must happen before `RegisterEvent` fires |

### How to access item instances
Call `.get()` on the holder after the registry has fired:
```java
// At registration time (mod constructor): items don't exist yet — use DeferredItem
// After RegisterEvent (FMLCommonSetupEvent, gameplay, etc.): call .get()
ItemGuide guide = BCLibItems.guide.get();
```

`fmlPreInit()` is kept as a `@Deprecated` shim forwarding to `init()` until all callers are updated.

---

## `ItemGuide` / `ItemGuideNote`

### What changed

| Old | New |
|-----|-----|
| `stack.getTagCompound()` → nullable `NBTTagCompound` | `stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag()` → `CompoundTag` |
| `nbt.hasKey(key, Constants.NBT.TAG_STRING)` | `tag.contains(key)` (no type argument) |
| `nbt.getString(key)` → `String` | `tag.getString(key)` → `Optional<String>` — use `.orElse("")` |
| `nbt.setString(key, value)` | `tag.putString(key, value)` |
| `NBTUtilBC.getItemData(stack).setString(key, value)` | `CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString(key, value))` |
| `ActionResult<ItemStack>` return type on `onItemRightClick` | `InteractionResult` return type on `use(Level, Player, InteractionHand)` |
| `new ActionResult<>(EnumActionResult.SUCCESS, player.getHeldItem(hand))` | `InteractionResult.SUCCESS` |
| `player.openGui(BCLib.INSTANCE, guiId, world, ...)` | **Stubbed as TODO** — requires `MenuType` + `AbstractContainerMenu` + `Screen` |
| `getItemStackDisplayName(ItemStack)` → `String` | `getName(ItemStack)` → `Component` |
| `setContainerItem(this)` in constructor (guide survives crafting) | **Stubbed as TODO** — modern equivalent is `Item.Properties.craftRemainder(item)` but requires pre-construction reference |

### GUI stub
`ItemGuide.use()` and `ItemGuideNote.use()` currently return `InteractionResult.SUCCESS` without opening a screen. The full guide book GUI needs to be ported separately (involves `MenuType` registration, `AbstractContainerMenu`, and a client-side `Screen`). Track this as a **separate porting task**.

---

## `ItemDebugger`

| Old | New |
|-----|-----|
| `onItemUseFirst(EntityPlayer, World, BlockPos, EnumFacing, float, float, float, EnumHand)` | `useOn(UseOnContext context)` — use `context.getClickedPos()`, `context.getLevel()`, `context.getPlayer()` |
| `world.isRemote` | `level.isClientSide()` |
| `world.getTileEntity(pos)` | `level.getBlockEntity(pos)` |
| `player.capabilities.isCreativeMode` | `player.getAbilities().instabuild` |
| `player.getHeldItem(hand)` | `player.getItemInHand(hand)` |
| `EnumActionResult.SUCCESS/PASS/FAIL` | `InteractionResult.SUCCESS/PASS/FAIL` |

---

## `AdvancementUtil`

| Old | New |
|-----|-----|
| `EntityPlayer` | `Player` |
| `EntityPlayerMP` | `ServerPlayer` |
| `net.minecraft.util.ResourceLocation` | `net.minecraft.resources.Identifier` |
| `playerMP.getServerWorld().getAdvancementManager()` | `serverPlayer.server.getAdvancements()` |
| `AdvancementManager.getAdvancement(loc)` → `Advancement` | `ServerAdvancementManager.get(id)` → `AdvancementHolder` |
| `tracker.grantCriterion(advancement, "code_trigger")` | `tracker.award(holder, "code_trigger")` |
| `tracker.setPlayer(playerMP)` (fake-player guard) | Removed — not needed in modern MC |
| `FMLCommonHandler.instance().getMinecraftServerInstance()` | `ServerLifecycleHooks.getCurrentServer()` |
| `server.getEntityFromUuid(uuid)` | `server.getPlayerList().getPlayer(uuid)` |
