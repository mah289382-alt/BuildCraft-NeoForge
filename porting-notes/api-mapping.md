# API Mapping: Forge 1.12.2 → NeoForge 1.21+ (MC 26.1.2)

Quick reference for the most common import/API translations encountered while porting BuildCraft.
Verified against decompiled sources in `NeoForge-Blank-Reference/decompiled-minecraft-source/`.

---

## Package renames (the "flattening" — MC 1.13+)

| Old (1.12.2) | New (1.21+) |
|--------------|-------------|
| `net.minecraft.block.Block` | `net.minecraft.world.level.block.Block` |
| `net.minecraft.item.Item` | `net.minecraft.world.item.Item` |
| `net.minecraft.item.ItemStack` | `net.minecraft.world.item.ItemStack` |
| `net.minecraft.tileentity.TileEntity` | `net.minecraft.world.level.block.entity.BlockEntity` |
| `net.minecraft.world.World` | `net.minecraft.world.level.Level` |
| `net.minecraft.entity.player.EntityPlayer` | `net.minecraft.world.entity.player.Player` |
| `net.minecraft.entity.player.EntityPlayerMP` | `net.minecraft.server.level.ServerPlayer` |
| `net.minecraft.util.ResourceLocation` | `net.minecraft.resources.Identifier` |
| `net.minecraft.util.math.BlockPos` | `net.minecraft.core.BlockPos` |
| `net.minecraft.util.EnumFacing` | `net.minecraft.core.Direction` |
| `net.minecraft.util.EnumHand` | `net.minecraft.world.InteractionHand` |
| `net.minecraft.util.text.ITextComponent` | `net.minecraft.network.chat.Component` |
| `net.minecraft.nbt.NBTTagCompound` | `net.minecraft.nbt.CompoundTag` |
| `net.minecraft.nbt.NBTTagList` | `net.minecraft.nbt.ListTag` |
| `net.minecraft.creativetab.CreativeTabs` | `net.minecraft.world.item.CreativeModeTab` |
| `net.minecraft.init.Items` | `net.minecraft.world.item.Items` |
| `net.minecraft.init.Blocks` | `net.minecraft.world.level.block.Blocks` |
| `net.minecraft.advancements.AdvancementManager` | `net.minecraft.server.ServerAdvancementManager` |
| `net.minecraft.advancements.PlayerAdvancements` | `net.minecraft.server.PlayerAdvancements` |

---

## Forge → NeoForge API

| Old (Forge 1.12.2) | New (NeoForge 1.21+) |
|--------------------|----------------------|
| `net.minecraftforge.common.MinecraftForge.EVENT_BUS` | `net.neoforged.neoforge.common.NeoForge.EVENT_BUS` (game bus) |
| `net.minecraftforge.fml.common.Mod` | `net.neoforged.fml.common.Mod` |
| `net.minecraftforge.fml.common.Mod.EventHandler` | Removed — use mod-bus `@SubscribeEvent` methods |
| `net.minecraftforge.fml.common.event.FMLPreInitializationEvent` | Removed — use mod constructor + `RegisterEvent` |
| `net.minecraftforge.fml.common.event.FMLInitializationEvent` | Removed — use `FMLCommonSetupEvent` |
| `net.minecraftforge.fml.common.event.FMLPostInitializationEvent` | Removed — use `FMLCommonSetupEvent` |
| `net.minecraftforge.fml.common.event.FMLServerStartingEvent` | `net.neoforged.neoforge.event.server.ServerStartingEvent` |
| `net.minecraftforge.fml.common.event.FMLClientSetupEvent` | `net.neoforged.fml.event.lifecycle.FMLClientSetupEvent` |
| `net.minecraftforge.fml.common.registry.ForgeRegistries` | `net.minecraft.core.registries.BuiltInRegistries` (for vanilla types) |
| `net.minecraftforge.fml.common.registry.GameRegistry.registerTileEntity` | `DeferredRegister<BlockEntityType<?>>` |
| `net.minecraftforge.fml.common.Loader.instance().activeModContainer()` | `net.neoforged.fml.ModList` or mod constructor context |
| `net.minecraftforge.fml.common.FMLCommonHandler.instance().getMinecraftServerInstance()` | `net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer()` |
| `net.minecraftforge.event.RegistryEvent.Register<T>` | `DeferredRegister<T>` (declared upfront, fires automatically) |
| `net.minecraftforge.client.event.ModelRegistryEvent` | Removed — models are JSON-driven; no programmatic variant registration |
| `net.minecraftforge.common.config.Configuration` | `net.neoforged.neoforge.common.ModConfigSpec` |
| `net.minecraftforge.oredict.OreDictionary` | Removed — use vanilla/NeoForge data-driven tags in `data/namespace/tags/` |
| `net.minecraftforge.common.ForgeChunkManager` | `net.neoforged.neoforge.common.world.ForceChunkSetEvent` / chunk forcing API |
| `net.minecraftforge.fml.common.network.NetworkRegistry` | `net.neoforged.neoforge.network.*` (SimpleChannel replaced by payload/channel system) |
| `@SideOnly(Side.CLIENT)` from `net.minecraftforge.fml.relauncher` | `@OnlyIn(Dist.CLIENT)` from `net.neoforged.api.distmarker` |
| `net.minecraftforge.fml.loading.FMLEnvironment` | `net.neoforged.fml.loading.FMLEnvironment` (same class, different package root) |

---

## Method renames (same class, different name)

| Class | Old method | New method |
|-------|-----------|-----------|
| `ResourceLocation` / `Identifier` | `getResourcePath()` | `getPath()` |
| `ResourceLocation` / `Identifier` | `getResourceDomain()` | `getNamespace()` |
| `ResourceLocation` / `Identifier` | `new ResourceLocation(str)` | `Identifier.parse(str)` |
| `ResourceLocation` / `Identifier` | `new ResourceLocation(ns, path)` | `Identifier.fromNamespaceAndPath(ns, path)` |
| `NBTTagCompound` / `CompoundTag` | `hasKey(key, type)` | `contains(key)` (no type arg) |
| `NBTTagCompound` / `CompoundTag` | `getString(key)` → `String` | `getString(key)` → `Optional<String>` |
| `NBTTagCompound` / `CompoundTag` | `setString(key, val)` | `putString(key, val)` |
| `NBTTagCompound` / `CompoundTag` | `setBoolean(key, val)` | `putBoolean(key, val)` |
| `NBTTagCompound` / `CompoundTag` | `setInteger(key, val)` | `putInt(key, val)` |
| `Item` | `getItemStackDisplayName(stack)` → `String` | `getName(stack)` → `Component` |
| `Item` | `getUnlocalizedName()` | `getDescriptionId()` |
| `Item` | `setUnlocalizedName(name)` | Removed — set via `Item.Properties.descriptionId()` or derived from registry name |
| `Item` | `setRegistryName(name)` | Removed — set via `DeferredRegister.register(name, supplier)` |
| `Item` | `setCreativeTab(tab)` | Removed — use `BuildCreativeModeTabContentsEvent` |
| `Item` | `onItemRightClick(world, player, hand)` → `ActionResult<ItemStack>` | `use(level, player, hand)` → `InteractionResult` |
| `Item` | `onItemUseFirst(player, world, pos, side, ...)` | `useOn(UseOnContext)` |
| `World` / `Level` | `getTileEntity(pos)` | `getBlockEntity(pos)` |
| `World` / `Level` | `isRemote` (field) | `isClientSide()` (method) |
| `EntityPlayer` / `Player` | `getHeldItem(hand)` | `getItemInHand(hand)` |
| `EntityPlayer` / `Player` | `capabilities.isCreativeMode` | `getAbilities().instabuild` |
| `Block` | `getRegistryName()` | `BuiltInRegistries.BLOCK.getKey(block)` → `@Nullable Identifier` |
| `Item` | `getRegistryName()` | `BuiltInRegistries.ITEM.getKey(item)` → `@Nullable Identifier` |
| `Advancement` (old) | `advancementManager.getAdvancement(loc)` → `Advancement` | `ServerAdvancementManager.get(id)` → `AdvancementHolder` |
| `PlayerAdvancements` | `grantCriterion(advancement, criterion)` | `award(holder, criterion)` |

---

## ItemStack NBT (major change in 1.20.5+)

Old MC stored arbitrary NBT directly on ItemStack. New MC uses typed `DataComponents`.

| Operation | Old | New |
|-----------|-----|-----|
| Read custom NBT | `stack.getTagCompound()` → nullable `NBTTagCompound` | `stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag()` |
| Write custom NBT | `stack.getTagCompound().setXxx(key, val)` | `CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putXxx(key, val))` |
| Check key exists | `nbt.hasKey(key, type)` | `tag.contains(key)` |

---

## Lifecycle / event timing

| Old event | When to use the new equivalent |
|-----------|-------------------------------|
| `FMLPreInitializationEvent` | Mod constructor — register `DeferredRegister`s, call `init()` methods |
| `RegistryEvent.Register<T>` | Automatic — `DeferredRegister` handles this |
| `FMLInitializationEvent` | `FMLCommonSetupEvent` on mod bus (deferred via `enqueueWork` if not thread-safe) |
| `FMLPostInitializationEvent` | After `FMLCommonSetupEvent`; some logic moves to `AddReloadListenerEvent` |
| `FMLServerStartingEvent` | `ServerStartingEvent` on game bus |

## Known stubs / incomplete ports (as of current progress)

- **GuideBook / GuideNote screen**: `ItemGuide.use()` and `ItemGuideNote.use()` return `SUCCESS` without opening a screen. Requires `MenuType` registration + `AbstractContainerMenu` + client-side `Screen`.
- **Guide survives crafting**: `setContainerItem(this)` removed from `ItemGuide`. Need `Item.Properties.craftRemainder()` pattern or recipe data — handle when recipes are ported.
- **Block/BlockEntity registration**: `RegistrationHelper.addBlock/addForcedBlock/registerTileEntity` are stubs pending `BlockBCBase_Neptune` port.
- **Migration manager integration**: `MigrationManager.addItemMigration()` call in `RegistrationHelper` is stubbed pending `MigrationManager` port.
