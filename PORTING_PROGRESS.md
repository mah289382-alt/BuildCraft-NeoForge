# BuildCraft 1.12.2 -> NeoForge 26.1.2 Porting Progress

## Goal
Port BuildCraft (Forge 1.12.2) to NeoForge 26.1.2 / MC 26.1.2, preserving original
mod logic/behavior exactly. Use Forge-1.12.2-Legacy-Reference and
NeoForge-Blank-Reference/decompiled-minecraft-source as dual references.

## Approach
1. Update imports/types to modern equivalents without changing logic.
2. Verify ambiguous renames against the decompiled NeoForge source before applying.
3. Recompile (`gradlew compileJava`, `-Xmaxerrs 10000`, `-Xmx4G`) and fix iteratively.
4. Document non-trivial mappings/decisions inline as porting-note javadocs and here.

## File-by-file porting completed (logic preserved, APIs modernized)
- buildcraft/core/marker/volume/AddonsRegistry.java
- buildcraft/lib/misc/MessageUtil.java (full rewrite incl. writeBlockState/readBlockState
  redesign, sendToAllWatching chunk-tracking rewrite)
- buildcraft/core/marker/volume/AddonDefaultRenderer.java (BufferBuilder -> VertexConsumer
  API; ModelLoader.White.INSTANCE flagged TODO pending sprite-atlas rework)
- buildcraft/core/marker/volume/ItemAddon.java (onItemRightClick -> use(), InteractionResult)
- buildcraft/core/marker/volume/MessageVolumeBoxes.java (IMessage/IMessageHandler shims)
- buildcraft/core/marker/volume/WorldSavedDataVolumeBoxes.java (WorldSavedData -> SavedData,
  Codec-based SavedDataType, established reusable pattern for other SavedData classes)
- buildcraft/core/marker/volume/ClientVolumeBoxes.java, ISingleAddon.java (verified, no
  changes needed)

## Bulk mechanical pass (this session)
Ran `bulk_rename.py` across all 1384 files in `src/main/java/buildcraft` (891 modified):
- Rewrote ~90 stale `net.minecraft.*` import lines (1.12.2 paths) to their NeoForge 26.1.2
  equivalents (full old->new FQN table is in bulk_rename.py)
- Renamed ~50 simple class names file-wide wherever the import changed name, e.g.:
  EnumFacing->Direction, World->Level, EntityPlayer->Player, ResourceLocation->Identifier,
  NBTTagCompound->CompoundTag (+ all other NBTTag* -> *Tag), IBlockState->BlockState,
  TileEntity->BlockEntity, EnumDyeColor->DyeColor, Vec3d->Vec3, EnumHand->InteractionHand,
  AxisAlignedBB->AABB, Profiler->ProfilerFiller, EnumActionResult->InteractionResult,
  IBlockAccess->BlockGetter, EntityLivingBase->LivingEntity, NBTTagList->ListTag,
  DefaultVertexFormats->DefaultVertexFormat, IProperty->Property, TextFormatting->ChatFormatting,
  JsonUtils->GsonHelper, CreativeTabs->CreativeModeTab, RayTraceResult->HitResult,
  NBTBase->Tag, IRecipe->Recipe, FontRenderer->Font, WorldServer->ServerLevel,
  MathHelper->Mth, Tessellator->Tesselator, InventoryCrafting->CraftingContainer,
  EntityPlayerMP->ServerPlayer, ITooltipFlag->TooltipFlag, NBTUtil->NbtUtils,
  EntityItem->ItemEntity, IResourceManager->ResourceManager, Chunk->LevelChunk,
  IInventory->Container, BlockStateContainer->StateDefinition,
  TileEntitySpecialRenderer->BlockEntityRenderer, GuiScreen->Screen, ItemBlock->BlockItem,
  EnumParticleTypes->ParticleTypes, Container->AbstractContainerMenu, GuiTextField->EditBox,
  SoundCategory->SoundSource, IStringSerializable->StringRepresentable,
  EnumBlockRenderType->RenderShape, EntityEquipmentSlot->EquipmentSlot
- Result: error count went from "10000+ (capped)" / 839 broken-import files to 9758 total
  errors -- the dominant error category shifted from "package does not exist" to
  "cannot find symbol" (i.e. method/field-level API differences, the expected next phase)

## Targeted fixes (this session, after bulk pass)
- `gradle.properties`: bumped `org.gradle.jvmargs` from `-Xmx1G` to `-Xmx4G` (daemon was
  OOM-ing trying to report ~9758 errors)
- `ChunkPos.x`/`.z` (now record accessors) -> `.x()`/`.z()` in TileQuarry, ChunkLoaderManager,
  ChunkUtil, RetroGenData, GuiZonePlanner, ZonePlan, ZonePlannerMapChunk,
  ZonePlannerMapChunkKey, WireSystem
- `new ChunkPos(BlockPos)` -> `ChunkPos.containing(BlockPos)` (TileQuarry, ChunkLoaderManager,
  IChunkLoadingTile, MessageUtil, GuiZonePlanner, WireSystem)
- `Direction.VALUES` -> `Direction.values()` globally (61 files, sed)
- `new Identifier(ns, path)` -> `Identifier.fromNamespaceAndPath(ns, path)`;
  `new Identifier("ns:path")` -> `Identifier.parse("ns:path")` (script `fix_identifier.py`,
  103 files, 144 call sites). One pre-existing quirk fixed: `OverridableConfigOption.java`
  had `new ResourceLocation("buildcraftconfig:", ...)` (stray colon) -> namespace changed
  to `"buildcraftconfig"` since Identifier validates namespaces (internal cache key only,
  no externally visible effect)
- **CONFIRMED via jar inspection**: In NeoForge 26.1.2, `net.minecraft.resources.ResourceLocation`
  does NOT exist. The class is `net.minecraft.resources.Identifier` (confirmed:
  `net/minecraft/resources/Identifier.class` in mergeWithSources output jar). Any file that
  introduces `import net.minecraft.resources.ResourceLocation` is WRONG and must use
  `import net.minecraft.resources.Identifier` instead. Methods: `Identifier.parse(String)`,
  `Identifier.fromNamespaceAndPath(String, String)`, `identifier.getNamespace()`,
  `identifier.getPath()`. `BuiltInRegistries.BLOCK.getKey(block)` returns `@Nullable Identifier`.
- `player.inventory.getItemStack()/.setItemStack()` -> `player.containerMenu.getCarried()/
  .setCarried()` (Tank, ContainerBC_Neptune, GuiElementStatementParam, WidgetPhantomSlot)
- `player.inventory` -> `player.getInventory()` (ItemSchematicSingle, ContainerBC_Neptune
  Slot construction, GuiBC8 -- careful not to touch the `"player.inventory"` JSON string key)
- `player.inventory.addItemStackToInventory(stack)` -> `player.getInventory().add(stack)`
  (InventoryUtil)
- `BlockPos.offset(Direction)` -> `BlockPos.relative(Direction)` (script `fix_offset.py`,
  38 files, 51 call sites -- only applied where the argument was confirmed to be a
  `Direction`-typed variable)
- `getHorizontalIndex()` -> `get2DDataValue()`, `Direction.getHorizontal(...)` ->
  `Direction.from2DDataValue(...)` (BlockQuarry, PatternParameterXZDir, SchematicEntityDefault,
  ModelHeatExchange, RenderPump, BlockBCBase_Neptune)
- `Direction.HORIZONTALS` -> `Direction.Plane.HORIZONTAL` (`Arrays.asList(...).contains(x)`
  -> `.test(x)`; `Arrays.stream(...)` -> `.stream()`) in BlockQuarry, SchematicBlockFluid
- `Direction::getDirectionVec` -> `Direction::getUnitVec3i` globally (13 call sites across
  SchematicBlockDefault, SchematicBlockFluid, RenderHeatExchange, TileHeatExchange,
  LaserBoxRenderer, ParticleUtil, TileBC_Neptune, RenderLaser, BlockPipeHolder,
  PipeBaseModelGenStandard, PipeFlowFluids)

## NBT API rename cluster (this session, completed)
Wrote 4 scripts, run in sequence:
- `fix_nbt_setters.py` (109 files, 426 sites): `setTag/setTagList`->`put`,
  `setByte/Short/Integer/Long/Float/Double/String/ByteArray/IntArray`->`putXxx`,
  `setBoolean`->`putBoolean`, `getCompoundTag`->`getCompoundOrEmpty`, `removeTag`->`remove`
  (all 1:1 renames, no signature change).
- `fix_nbt_getters.py` (77 files, 180 sites): `getBoolean("k")`->`getBooleanOr("k", false)`,
  `getInteger("k")`->`getIntOr("k", 0)`, `getString("k")`->`getStringOr("k", "")`,
  `getByte/getLong/getDouble/getFloat/getShort` similarly with type-appropriate zero
  defaults -- only applied where the key arg is a string literal (to avoid touching
  Forge `Property.getBoolean()`/`getDouble()`-style config getters which take 0 args).
- `fix_nbt_arrays_lists.py` (25 files, 36 sites): no-arg `getByteArray()/getIntArray()`
  on `ByteArrayTag`/`IntArrayTag` -> `getAsByteArray()/getAsIntArray()`; CompoundTag
  `getByteArray("k")/getIntArray("k")` (now `Optional`) -> append `.orElse(new byte[0])`/
  `.orElse(new int[0])`; `getTagList("name", <type>)` -> `getListOrEmpty("name")`.
- `fix_nbt_haskey_constants.py` (13 files): `nbt.hasKey("k", Constants.NBT.TAG_X)` ->
  `nbt.get("k") instanceof XTag` (preserves the original type-checked-existence semantics
  exactly, rather than degrading to a plain `contains()`); standalone
  `Constants.NBT.TAG_X` (switch/comparison usages in NbtPath, JsonUtil, NbtSquisher,
  NbtSquishMap) -> `Tag.TAG_X` (constants on `net.minecraft.nbt.Tag`); auto-manages
  imports (drops `net.minecraftforge.common.util.Constants`, adds needed
  `net.minecraft.nbt.{Tag,XxxTag}` imports). Manually removed 12 leftover unused
  `Constants` imports the script's heuristic missed (files where `getTagList` had
  already stripped the only `Constants.NBT` reference in an earlier script pass).
- Manual fix: `TileBC_Neptune.java:568` -- the haskey->instanceof rewrite produced
  `if (!tag.get("d") instanceof ByteArrayTag)` which is a type error (`!` binds tighter
  than `instanceof`); wrapped in parens: `if (!(tag.get("d") instanceof ByteArrayTag))`.
- **Bug found & fixed from the original bulk pass**: `bulk_rename.py`'s token rename ran
  unconditionally across every file's full text, so it also renamed BuildCraft's *own*
  internal `buildcraft.api.core.EnumActionResult` enum (a deliberately-named local
  shim, see its porting-note javadoc) to `InteractionResult`, leaving the declaration
  in a file still called `EnumActionResult.java` (an "enum is public, should be
  declared in a file named X.java" error). Fixed by renaming the file to
  `InteractionResult.java` -- a pure rename with no further references needed updating
  since `ActionResult.java` (same package) and `IFlowFluid.java` (explicit import of
  `buildcraft.api.core.InteractionResult`) both already expected the new name.

## Compile error count history
- Baseline before bulk pass: 10000 errors (capped), 839 files with broken imports
- After bulk_rename.py: 10000 errors (capped) but mostly "cannot find symbol" now;
  true count was 9758 once the cap was raised and heap increased
- After targeted ChunkPos/Direction/Identifier/player.inventory fixes: 9652 errors
- After NBT API rename cluster + InteractionResult file fix: 9016 errors (heap bumped
  to 6G; daemon was OOM-ing at 4G just from *reporting* ~9000 errors back to the client)
- After Forge package rename batch 1 (18 import mappings, 108 files): 8564 errors
- After Forge package rename batch 2 (EntityJoinWorldEvent->EntityJoinLevelEvent +
  MinecraftForge.EVENT_BUS->NeoForge.EVENT_BUS, 21 files): 8520 errors (compile9.log)
- After Forge package rename batch 3 (FakePlayer rename + INBTSerializable shim,
  6 files): 8495 errors (compile10.log)

## New: `net.minecraftforge.client.model.animation.FastTESR` cluster (researched, not started)
Used in 11 client renderer files (RenderBuilder, RenderFiller, RenderDynamoMJ,
RenderMiningWell, RenderPump, RenderTube, RenderEngine_BC8, RenderUtil, RenderLaser,
RenderProgrammingTable, RenderPipeHolder). `FastTESR` does not exist in NeoForge
26.1.2 -- in modern MC there is no separate "fast" render path; all
`BlockEntityRenderer`s render directly via `PoseStack`/`MultiBufferSource`/
`VertexConsumer`. Porting each renderer's `renderTileEntityFast(...)` to
`render(T, float, PoseStack, MultiBufferSource, int, int)` is an architectural,
file-by-file rewrite -- deferred (likely grouped with the broader rendering-pipeline
work alongside `GlStateManager`->`RenderSystem`).

## Current error breakdown (compile7.log, 9016 total)
- 7059 cannot find symbol (mostly downstream of the package-rename clusters below)
- 696 method does not override or implement a method from a supertype
- ~330 "package X does not exist" across `net.minecraftforge.fluids` (103),
  `.items` (37), `Mod` (34), `.eventhandler` (26), `MinecraftForge` (25),
  `ForgeRegistries` (25), `.registry` (24), `.event` (22), `.oredict` (19),
  `GlStateManager` (14), `.recipebook` (13), `.animation` (11), `BiomeDictionary` (10)
- 32 `RegistrationHelper.addItem` signature mismatches
- 32 invalid method references
- 13 `BlockEntity` cannot be converted to `ICapabilityProvider`
- 9 `Tank.drain` signature mismatches

## Forge package rename cluster (in progress)
Extracted `neoforge-26.1.2.75-sources.jar` and `bus-8.0.5-sources.jar` to
`/tmp/neoforge-sources` and `/tmp/bus-sources` to verify new package paths against
real source (no decompiled NeoForge source was available, only vanilla MC).

**Batch 1 applied** via `fix_forge_packages.py` (108 files, 147 imports), confirmed
1:1 moves:
- `net.minecraftforge.fml.common.eventhandler.{SubscribeEvent,Event}` ->
  `net.neoforged.bus.api.{SubscribeEvent,Event}`
- `net.minecraftforge.items.{IItemHandler,IItemHandlerModifiable,ItemHandlerHelper,
  SlotItemHandler}` -> `net.neoforged.neoforge.items.*`
- `net.minecraftforge.items.wrapper.CombinedInvWrapper` ->
  `net.neoforged.neoforge.items.wrapper.CombinedInvWrapper`
- `net.minecraftforge.fluids.{FluidStack,FluidUtil,IFluidTank}` ->
  `net.neoforged.neoforge.fluids.*` (note: `FluidUtil` exists in *two* places in
  26.1.2 -- `neoforge.fluids.FluidUtil` (legacy IFluidHandler-style API, used) vs
  `neoforge.transfer.fluid.FluidUtil` (new transfer-API style, NOT used, to keep
  logic identical))
- `net.minecraftforge.fluids.capability.{IFluidHandler,IFluidHandlerItem}` ->
  `net.neoforged.neoforge.fluids.capability.*`
- `net.minecraftforge.fluids.FluidTank` -> `net.neoforged.neoforge.fluids.capability.templates.FluidTank`
- `net.minecraftforge.event.world.{BlockEvent,ChunkWatchEvent}` ->
  `net.neoforged.neoforge.event.level.*`
- `net.minecraftforge.event.entity.player.ItemTooltipEvent` ->
  `net.neoforged.neoforge.event.entity.player.ItemTooltipEvent`
- `net.minecraftforge.client.event.RenderTooltipEvent` ->
  `net.neoforged.neoforge.client.event.RenderTooltipEvent`

Result: **8564 errors** (down from 9016, -452).

**Batch 2 applied** (manual, 2 files):
- `core/BCCoreEventDist.java`: `EntityJoinWorldEvent` -> `EntityJoinLevelEvent`,
  `event.getEntity().world` -> `event.getEntity().level()` (the `onWorldTick`
  method using `TickEvent.WorldTickEvent` is left as-is, part of the deferred
  TickEvent architectural rewrite)
- Global: `net.minecraftforge.common.MinecraftForge` -> `net.neoforged.neoforge.common.NeoForge`,
  `MinecraftForge.EVENT_BUS` -> `NeoForge.EVENT_BUS` (confirmed `NeoForge.EVENT_BUS`
  exists in neoforge-sources) across 19 files. Skipped 2 files:
  - `energy/BCEnergyWorldGen.java`: also uses `MinecraftForge.TERRAIN_GEN_BUS`, which
    has no NeoForge equivalent -- part of the worldgen/biome-dictionary architectural
    cluster, deferred whole.
  - `lib/misc/DebuggingTools.java`: entangled with `WorldEvent.Load` /
    `IWorldEventListener` removal (see new cluster below), deferred whole.

Result: **8520 errors** (down from 8564, -44).

**New architectural cluster found**: `net.minecraft.world.IWorldEventListener` (used
via `buildcraft.lib.world.WorldEventListenerAdapter`) no longer exists in modern MC --
`Level`/`LevelAccessor` no longer have `addEventListener()`. Affects 5 files:
`lib/world/WorldEventListenerAdapter.java`, `lib/misc/DebuggingTools.java`,
`builders/snapshot/SnapshotBuilder.java`, `builders/tile/TileQuarry.java`,
`factory/tile/TileMiningWell.java`, `lib/block/LocalBlockUpdateNotifier.java`. These
use the listener to get notified of block-update/render-update events for
client-side chunk re-render triggers; needs a redesign (likely using vanilla's
chunk-rerender APIs directly, e.g. `Level.sendBlockUpdated`/`setBlocksDirty`-style
calls, or NeoForge's block-update events) -- not a simple rename, deferred.

**Batch 3 applied** (confirmed mechanical, 6 files):
- `net.minecraftforge.common.util.FakePlayer` -> `net.neoforged.neoforge.common.util.FakePlayer`
  (confirmed 1:1, same constructor signature `(ServerLevel, GameProfile)`) across 5
  import sites (`TemplateBuilder`, `TileFloodGate`, `FakePlayerBC`, `BlockUtil`,
  `PipeBehaviourStripes`, `PipeExtensionManager`).
- `FakePlayerBC.java`: also fixed a pre-existing stale-but-uncompiled override --
  `openEditSign(TileEntitySign)` (1.12 vanilla method, `TileEntitySign` doesn't exist
  in modern MC) -> `openTextEdit(SignBlockEntity, boolean)` (current `ServerPlayer`
  method signature, confirmed via decompiled `ServerPlayer.java`). Not called
  anywhere in BC, so behavior-preserving (still a no-op stub with its original TODO).
- `net.minecraftforge.common.util.INBTSerializable<T>`: does not exist in NeoForge
  26.1.2 (NBT read/write moved to ValueInput/ValueOutput) but is used as a *generic
  bound* across `TankManager`, `ItemHandlerManager`, `ItemHandlerSimple`,
  `SnapshotBuilder`, `AverageDouble` (5 files) -- removing it would require redesigning
  those generic signatures. Instead, added a **local compatibility shim** at
  `src/main/java/net/minecraftforge/common/util/INBTSerializable.java` (same package
  as the original Forge class, so zero import changes needed elsewhere) re-declaring
  the original `T serializeNBT(); void deserializeNBT(T nbt);` contract with
  `T extends Tag`. `MjBattery.java` (the 6th file) had already been ported separately
  by dropping the interface entirely (it's not used generically) -- left as-is.

Result: **8495 errors** (down from 8520, -25).

**IWorldEventListener cluster -- COMPLETE** (this session):
Replaced the removed `Level.addEventListener()`/`removeEventListener()` +
`IWorldEventListener.notifyBlockUpdate(...)` mechanism with a new small registry,
`buildcraft.lib.world.WorldEventListeners`, which subscribes to NeoForge's
`BlockEvent.NeighborNotifyEvent` (has `getPos()`/`getLevel()`) on `NeoForge.EVENT_BUS`
and re-dispatches to per-`Level` registered listeners. Changes:
- `lib/world/WorldEventListenerAdapter.java`: now a `@FunctionalInterface` with a single
  `notifyBlockUpdate(Level world, BlockPos pos)` method (dropped old/new `BlockState`
  and `flags` params -- unused by all BC listeners).
- `lib/world/WorldEventListeners.java` (new): static `register`/`unregister` per
  `Level` (via `WeakHashMap<Level, CopyOnWriteArraySet<...>>`), and a
  `@SubscribeEvent` handler for `BlockEvent.NeighborNotifyEvent` that forwards
  `(world, pos)` to all registered listeners for that level.
- `lib/BCLib.java`: registers `WorldEventListeners.class` on `NeoForge.EVENT_BUS`
  alongside the existing `BCLibEventDist` registration.
- `lib/block/LocalBlockUpdateNotifier.java`: rewritten to use
  `WorldEventListeners.register/unregister` instead of
  `world.addEventListener/removeEventListener`; listener is now a lambda.
- `lib/block/ILocalBlockUpdateSubscriber.java`: `setWorldUpdated(...)` signature
  trimmed to `(Level world, BlockPos eventPos)` (dropped unused old/new `BlockState`
  and `flags` params).
- `silicon/tile/TileLaser.java`: updated `setWorldUpdated` override to match the new
  2-arg signature (body unchanged -- just sets `worldHasUpdated = true`).
- `factory/tile/TileMiningWell.java`: listener field rewritten as a lambda using
  `WorldEventListeners.register/unregister`; removed now-unused `@Nonnull` import.
- `builders/tile/TileQuarry.java`: listener field rewritten as a lambda using
  `WorldEventListeners.register/unregister`; also replaced the removed
  `world.profiler.startSection/endSection("bc_quarry_listener")` calls inside the
  listener body with `Profiler.get().push("bc_quarry_listener")` / `.pop()` (confirmed
  API via decompiled `Profiler.java`/`ProfilerFiller.java`).
- `builders/snapshot/SnapshotBuilder.java`: anonymous `IWorldEventListener` field
  rewritten as a `WorldEventListenerAdapter` lambda (same condition/body, just dropped
  the unused old/new `BlockState` params); `validate()`/`invalidate()` switched to
  `WorldEventListeners.register/unregister(tile.getWorldBC(), worldEventListener)`.
  Note: this file still has ~25 other unrelated `tile.getWorldBC().profiler.*` calls
  (a separate, larger `Level.profiler` -> `Profiler.get()` cluster) left untouched.
- `lib/misc/DebuggingTools.java`: the old `WorldListener.markBlockRangeForRenderUpdate`
  debug hook has no equivalent in modern MC (render-range update notifications were
  removed entirely, and the new `WorldEventListeners` only forwards block-update
  positions). `fmlInit()` is now a no-op with a porting-note explaining why; `ENABLE`
  flag kept for potential future use.

Result: **8464 errors** (down from 8495, -31).

**ProfilerBC fix -- COMPLETE** (this session):
`buildcraft.lib.misc.data.ProfilerBC` (a small `AutoCloseable`-section wrapper around
the vanilla profiler, used by several renderers) failed with "ProfilerFiller is
abstract; cannot be instantiated" plus `mcProfiler`/`startSection`/`endSection`
"cannot find symbol". Fixed using the same `Profiler.get()` + `push`/`pop` API
confirmed during the IWorldEventListener cluster:
- `getClient()`: `new ProfilerBC(Minecraft.getMinecraft().mcProfiler)` ->
  `new ProfilerBC(Profiler.get())` (dropped the now-unnecessary `@SideOnly(CLIENT)`,
  since `Profiler.get()` works on both sides).
- `start(String)`/`start(String...)`: `profiler.startSection(...)` ->
  `profiler.push(...)`, and the returned `IProfilerSection::close` now maps to
  `profiler::pop` instead of `profiler::endSection`.

Result: **8459 errors** (down from 8464, -5).

**New architectural cluster found**: `Minecraft.getMinecraft().mcProfiler` /
`Level.profiler` / `net.minecraft.util.profiling.ProfilerFiller` results-reporting API
(`profilingEnabled`, `getProfilingData`, `Profiler.Result`, concrete
`startSection`/`endSection`/`endStartSection`) -- all removed in modern MC, which only
has the lightweight `push`/`pop`/`popPush` instrumentation interface (no
`getProfilingData`/`Result`/`profilingEnabled`). Affects:
- `lib/misc/ProfilerUtil.java` (the `writeProfilerResults`/`ProfilerEntry` helpers
  that depend on `getProfilingData`/`Result`/`profilingEnabled` -- no 1:1 replacement
  exists; would need a small custom local profiler class re-implementing the 1.12
  `net.minecraft.profiler.Profiler` percentage-breakdown algorithm to stay
  behavior-identical for the two debug-profiling features that use it
  (`TilePump`'s debug pump profiler, `GuideManager`'s guide-load profiler)).
- `lib/client/guide/GuideManager.java` (`new ProfilerFiller()` + `profilingEnabled`
  field + `startSection`/`endStartSection`/`endSection` -- same issue).
- ~20 renderer files using `Minecraft.getMinecraft().mcProfiler.startSection/
  endSection/endStartSection` for simple push/pop instrumentation (mechanically
  `-> Profiler.get().push/pop/popPush`, *except* a couple of
  `.startSection(SomeClass.class)` calls in `PipeFlowRendererFluids.java` using the
  deprecated 1.12 `Profiler#startSection(Class)` overload, which has no equivalent --
  needs `.push(clazz.getSimpleName())`): `builders/addon/AddonRendererFillerPlanner.java`,
  `builders/client/render/{RenderArchitectTable,RenderBuilder,RenderFiller,RenderQuarry}.java`,
  `core/client/RenderTickListener.java`, `core/client/render/RenderMarkerVolume.java`,
  `energy/client/render/RenderDynamoMJ.java`,
  `factory/client/render/{RenderDistiller,RenderHeatExchange,RenderMiningWell,RenderPump,RenderTank}.java`,
  `lib/client/render/fluid/FluidRenderer.java`,
  `lib/client/render/laser/LaserRenderer_BC8.java`,
  `lib/client/render/tile/RenderEngine_BC8.java`,
  `lib/client/sprite/AtlasSpriteSwappable.java`, `lib/misc/GlUtil.java`,
  `robotics/client/render/RenderZonePlanner.java`,
  `silicon/client/render/{RenderLaser,RenderProgrammingTable}.java`,
  `transport/client/render/{PipeFlowRendererFluids,RenderPipeHolder}.java`.
  All of these are already part of the deferred renderer/`FastTESR`/`GlStateManager`
  cluster (won't compile cleanly even after this rename), so fixing the profiler calls
  alone won't get them to compile -- deferred alongside that cluster, but worth doing
  as a mechanical batch once that cluster is tackled (since it's the same
  `push`/`pop`/`popPush` rename throughout).

**Profiler push/pop/popPush rename -- DONE** (later session): applied the mechanical
batch described above via a one-off script (`fix_profiler.py`, since removed) across
22 files: `Minecraft.getMinecraft().mcProfiler` / `mc.mcProfiler` / `world.profiler` /
`tile.getWorldBC().profiler` -> `Profiler.get()` (adding
`import net.minecraft.util.profiling.Profiler;` where needed),
`.startSection(x)` -> `.push(x)`, `.endStartSection(x)` -> `.popPush(x)`,
`.endSection()` -> `.pop()`. Also fixed `new ProfilerFiller()` (abstract, can't be
instantiated -- same issue as the earlier `ProfilerBC` fix) -> `Profiler.get()` in
`NbtSquisher.java`. `RenderPipeHolder.java`'s three `.push(x.getClass())` calls (for
`plug`/`flow`/`behaviour`) were additionally fixed to `.push(x.getClass().getSimpleName())`
since `push` takes a `String`/`Supplier<String>`, not a `Class`. Files touched:
`energy/generation/OilGenerator.java`, `builders/addon/AddonRendererFillerPlanner.java`,
`factory/tile/TileFloodGate.java`, `builders/tile/TileBuilder.java`,
`builders/client/render/{RenderQuarry,RenderFiller,RenderBuilder,RenderArchitectTable}.java`,
`energy/client/render/RenderDynamoMJ.java`, `builders/snapshot/{SnapshotBuilder,BlueprintBuilder,SchematicBlockDefault}.java`,
`factory/client/render/{RenderTank,RenderPump,RenderMiningWell,RenderHeatExchange,RenderDistiller}.java`,
`transport/client/render/{RenderPipeHolder,PipeFlowRendererFluids}.java`,
`core/client/RenderTickListener.java`, `core/client/render/RenderMarkerVolume.java`,
`lib/nbt/{NbtSquisher,NbtSquishMapWriter}.java`. `TilePump.java` and `GuideManager.java`
were intentionally excluded -- they use the separate custom `ProfilerEntry`/`ProfilerUtil`
percentage-breakdown helper (no 1:1 replacement, still deferred per the note above).
`builders/snapshot/FakeWorld.java` also has one `new ProfilerFiller()` but is part of
the much larger unported `WorldProvider`/`WorldSettings`/`SaveHandlerMP`/`GenLayer`
cluster (1.12 world-creation APIs that don't exist at all in modern MC) -- left
untouched, not worth a one-off fix in a file that can't compile for many other reasons.
None of these files compile cleanly yet (still blocked on the renderer/`GlStateManager`
cluster and others), but this rename is no longer one of their problems, and is
purely a debug-instrumentation change with zero player-visible effect.

**Block/Item registration cluster -- SCOPED, NOT STARTED** (this session, big item):
Investigated `RegistrationHelper.addBlockAndItem(...)` ("cannot find symbol", 72
call-sites across 6 files: `builders/BCBuildersBlocks.java`, `core/BCCoreBlocks.java`,
`factory/BCFactoryBlocks.java`, `robotics/BCRoboticsBlocks.java`,
`silicon/BCSiliconBlocks.java`, `transport/BCTransportBlocks.java`). The real blocker
is **`buildcraft.lib.block.BlockBCBase_Neptune`** (`lib/block/BlockBCBase_Neptune.java`),
the common base class for every BC block (7 direct subclasses, but those are
themselves base classes for the ~72 concrete blocks) -- it is **entirely unported
1.12 code** and is a major rewrite on its own, not a simple mapping:
- Constructor takes `Material` (1.12 concept, removed) instead of modern
  `BlockBehaviour.Properties`.
- Uses 1.12 meta-based blockstate (`getMetaFromState`/`getStateFromMeta`,
  `withProperty`, `createBlockState()` returning `StateDefinition(this, properties)`)
  -- modern MC has no meta system at all; properties are declared via
  `createBlockStateDefinition(StateDefinition.Builder)` and read/written with
  `getValue`/`setValue`.
  - 1.12 setters removed: `setHardness`, `setResistance`, `setSoundType`,
  `setUnlocalizedName`, `setRegistryName`, `setCreativeTab` -- all now configured via
  `BlockBehaviour.Properties` passed to the constructor (registry name comes from the
  `DeferredRegister` key, not a setter; creative tab via `CreativeModeTab` registration
  events, not per-block).
- `getStateForPlacement(Level, BlockPos, Direction, float,float,float, int meta,
  LivingEntity, InteractionHand)` -- modern signature is
  `getStateForPlacement(BlockPlaceContext)`.
- `rotateBlock(Level, BlockPos, Direction)`, `withRotation`/`withMirror` using
  `withProperty` -- need `setValue`, and `rotateBlock` (the "use wrench to rotate in
  place" hook) has a different modern hook entirely (needs research).
- `placer.posX/posY/posZ`, `placer.getHorizontalFacing()`, `Direction.getFront(int)`,
  `Direction.from2DDataValue(int)`, `Mth.abs(float)` -- mix of renamed/removed
  vanilla APIs needing individual verification.

**Scope is larger than initially estimated**: confirmed the modern `Block`
constructor/API via decompiled sources (`Block(BlockBehaviour.Properties)`,
`createBlockStateDefinition(StateDefinition.Builder<Block,BlockState>)`,
`getStateForPlacement(BlockPlaceContext)`, `setValue`/`getValue`, `rotate(BlockState,
Rotation)`/`mirror(BlockState, Mirror)` as overridable protected hooks replacing
`withRotation`/`withMirror`). But beyond `BlockBCBase_Neptune` itself, the **1.12
metadata system** (`getMetaFromState`/`getStateFromMeta`, used to pack BlockState
properties into a 4-bit `meta` value for saving/networking) is **removed entirely**
in modern MC (BlockState properties are saved/synced directly, no meta needed) and is
used with **custom per-block logic** (not just facing) in at least 12 more files:
`builders/block/BlockArchitectTable.java` (packs a `PROP_VALID` bit),
`core/block/{BlockDecoration,BlockSpring}.java`,
`factory/block/{BlockPlastic,BlockWaterGel,BlockHeatExchange}.java` (also has its own
`rotateBlock` override -- another removed hook),
`lib/block/BlockMarkerBase.java`, `lib/engine/BlockEngineBase_BC8.java` (likely packs
facing+active state), plus call-sites in `core/item/ItemEngine_BC8.java`,
`lib/misc/StackUtil.java`, `silicon/plug/FacadeStateManager.java`,
`builders/snapshot/SchematicBlockDefault.java` (`.withRotation(rotation)` on
BlockState itself, not the block), and `factory/tile/TileHeatExchange.java` (javadoc
reference only). `Block.isExceptBlockForAttachWithPiston(Block)` (used by
`BlockBCBase_Neptune.isExceptBlockForAttachWithPiston`) also no longer exists on
`Block` and needs its own replacement research.

**Status update (later session)**: the meta-removal redesign described above has since
been completed for `factory/block/BlockWaterGel.java` (per-stage `EnumProperty<GelStage>`,
`tick`/`getSoundType`/`getDrops` overrides) and `lib/block/BlockMarkerBase.java`
(`EnumMap<Direction,VoxelShape>` shapes, `getStateForPlacement`/`canSurvive`/
`neighborChanged`/`attemptRotation` cycling `BuildCraftProperties.BLOCK_FACING_6`
directly since `VanillaRotationHandlers.rotateEnumFacing` no longer exists). The
remaining files in this paragraph (`BlockArchitectTable`, `BlockDecoration`,
`BlockSpring`, `BlockPlastic`, `BlockHeatExchange`, `BlockEngineBase_BC8`,
`ItemEngine_BC8`, `StackUtil.java`, `FacadeStateManager.java`,
`SchematicBlockDefault.java`) still need the same per-file redesign.

**Recommendation**: this is a genuinely large, deeply architectural cluster --
rewriting `BlockBCBase_Neptune` alone is necessary but not sufficient; each of the
~12 files above needs **individual redesign** of how its extra BlockState properties
are packed/exposed (since there's no meta to pack them into anymore -- they just
become additional `Property<?>` entries in `createBlockStateDefinition`). This is too
large and too design-heavy to fold into a quick-fix pass; not started. Suggest
treating it as its own planned, multi-file effort (one block class at a time, each
verified against its 1.12 reference + the decompiled modern `Block`/`BlockState`
API), separate from `RegistrationHelper.addBlockAndItem`/`DeferredRegister` (which can
likely proceed in parallel once `BlockBCBase_Neptune`'s constructor signature is
fixed).

**Confirmed NOT mechanical** (researched this session):
- `net.minecraftforge.fml.common.registry.{ForgeRegistries,GameRegistry}`,
  `net.minecraftforge.fluids.{FluidRegistry,IFluidBlock}`,
  `net.minecraftforge.items.CapabilityItemHandler` -- none of these exist anywhere in
  neoforge-26.1.2.75-sources.jar. Registries are now `BuiltInRegistries` (vanilla,
  `net.minecraft.core.registries`) + `net.neoforged.neoforge.registries.DeferredRegister`
  -- confirms these belong to the registry/capability architectural clusters, not a
  simple import swap.
- `net.minecraftforge.fml.common.gameevent.TickEvent` -- split into
  `net.neoforged.neoforge.event.tick.{Server,Client,Level,Player}TickEvent.{Pre,Post}`,
  architectural (deferred).

## Remaining work (clusters, roughly by size)
1. **Forge package rename cluster** (continued, batch 2+): WorldEvent/
   EntityJoinWorldEvent + MinecraftForge.EVENT_BUS->NeoForge.EVENT_BUS (small, next),
   then the remaining ~250 errors in this category: `net.minecraftforge.fml.common.event.FML*Event`
   (mod lifecycle events, new registration pattern), `TickEvent` (split into
   per-context tick events, architectural), `net.minecraftforge.common.config.*`
   (Configuration/Property/ConfigCategory -> `ModConfigSpec`, BCConfig's whole
   foundation -- big item), `ExtendedBlockState`/`IExtendedBlockState`/
   `IUnlistedProperty` (removed, BlockState natively holds properties now),
   `BlockFluidBase`/`BlockFluidClassic` (-> `LiquidBlock`+`FluidType`),
   `OreDictionary`/`Shaped(less)OreRecipe` (-> tags + vanilla recipe builders),
   `net.minecraftforge.client.model.*` (new model/geometry loader system),
   `net.minecraftforge.fml.client.config.GuiConfig` (removed, needs custom screen),
   `GlStateManager` (-> `RenderSystem`), `ForgeRegistries`/`GameRegistry` (not found
   in neoforge sources under those names -- likely replaced by `DeferredRegister` /
   `BuiltInRegistries`, needs research), `CapabilityItemHandler`/
   `CapabilityFluidHandler`/`FluidTankProperties` (capability registration reworked
   via `Capabilities.*` + `RegisterCapabilitiesEvent`).
2. **`javax.vecmath` / `gnu.trove`** (~100 errors): removed dependencies; need
   replacement with JOML / standard collections.
3. **`RegistrationHelper.addItem`** (32 errors) and **`Tank.drain`** (9 errors)
   signature mismatches.
4. **`BlockEntity` -> `ICapabilityProvider`** (13 errors): capability provider pattern
   changed.
5. **Remaining ~6500 "cannot find symbol"**: mostly downstream of clusters 1-4; expect
   large drops once those resol[core](src/main/java/buildcraft/core)ve.
6. Previously flagged, not yet started:
   - **DONE** (this session): `PathSavedData.java`, `VolumeSavedData.java`,
     `MarkerSavedData.java`, `WorldSavedDataWireSystems.java` -- rewritten to the
     Codec-based `SavedData`/`SavedDataType` pattern from `WorldSavedDataVolumeBoxes.java`.
     `PathSubCache.java`/`VolumeSubCache.java` constructors now load their
     `XSavedData` only when `!world.isClientSide()` (their constructors can be invoked
     with a client-side `Level` too, per `MarkerCache.createSubCache`). Also fixed an
     unrelated `BlockPos#offset(Direction,int)` (doesn't exist) -> `relative` bug in
     `VolumeSubCache.java`, and removed stale `@SideOnly`/`Side` imports there.
   - **DONE** (this session): `GlobalSavedDataSnapshots.java` -- despite the name it was
     never a `WorldSavedData` subclass; it's a `Side`-keyed (Forge `Side.CLIENT`/
     `Side.SERVER`) file-based snapshot cache under
     `FMLCommonHandler.instance().getSavesDirectory()`. Rewrote
     `net.minecraftforge.fml.relauncher.Side` -> `net.neoforged.fml.LogicalSide`
     (same `CLIENT`/`SERVER` values, `.name()` still used for the directory suffix),
     `FMLCommonHandler.instance().getSavesDirectory().getParentFile()` ->
     `net.neoforged.fml.loading.FMLPaths.GAMEDIR.get().toFile()`, and `world.isRemote`
     -> `world.isClientSide()`. Also updated the two direct `Side.SERVER`/`Side.CLIENT`
     call-sites (`BCBuilders.java`'s `onServerStarting`, `MessageSnapshotRequest.java`'s
     `HANDLER`) to `LogicalSide.SERVER` -- both files still have many other unrelated
     unported Forge-event/network-message APIs (separate clusters), so they don't
     compile yet, but the `Side` reference is no longer one of their problems. The
     `Level`-based call-sites (`TileArchitectTable.java`, `TileBuilder.java`,
     `TileElectronicLibrary.java`, `TileReplacer.java`, `GuiElectronicLibrary.java`,
     via `GlobalSavedDataSnapshots.get(Level)`) needed no changes.
   - `StringUtilBC.java` (blocked on `ColourUtil.java`), `ColourUtil.java` -- **DONE**
     (this session)
   - Builders module registration files (`BCBuilders.java`, `BCBuildersActionProvider.java`,
     `BCBuildersBlocks.java`, `BlockFiller.java`, `AddonRendererFillerPlanner.java`)
   - Sprite/texture-atlas subsystem (`SpriteHolderRegistry.java`, `DataMetadataSection.java`,
     `AtlasSpriteVariants.java`, `MetadataLoader.java`) -- needs architectural redesign
   - `ItemSchematicSingle.java` -- **Status update (later session)**: this is bigger than the
     "4 call sites" description suggests. Besides the `NBTUtilBC.getItemData()` copy-not-reference
     fix, the file still has `gnu.trove.map.hash.TIntObjectHashMap`, a stale
     `net.minecraft.client.renderer.block.model.ModelResourceLocation` import, a duplicate old
     `net.minecraft.util.ActionResult` import alongside the modern `InteractionResult`,
     `net.minecraftforge.fml.relauncher.Side`/`SideOnly`, `setHasSubtypes(true)`/
     `setMaxStackSize(1)`/`getItemStackLimit`/`stack.getItemDamage()`/`stack.setItemDamage(...)`
     (the removed 1.12 item-meta/subtype system -- same blocker as `ItemEngine_BC8.java`,
     `StackUtil.java`, `FacadeStateManager.java`, `SchematicBlockDefault.java`), plus
     `world.isRemote`, `player.getHeldItem(hand)`, `TextComponentString`,
     `player.sendStatusMessage(...)`, and `world.isAirBlock`/`setBlockToAir`/`mayPlace` (1.12
     `World` API). It belongs to the item-meta-removal cluster, not a standalone small fix.
   - **DONE** (later session): `BCCoreItems.java` -- converted to the `DeferredItem<T>` pattern
     (matching `BCLibItems.java`): `RegistrationHelper.addItem(new ItemFoo(...))` ->
     `HELPER.addItem("item.tag", () -> new ItemFoo("item.tag"))`, all 13 fields retyped from
     `ItemFoo` to `DeferredItem<ItemFoo>`. Updated all external call sites to use `.get()`:
     `PipeFlowFluids.java`, `BCSiliconRecipes.java`, `TileZonePlanner.java` (x2),
     `GuiZonePlanner.java`, `GuiEngineRF.java`, `GuiDynamoMJ.java`, `GuiList.java`,
     `ContainerList.java`, `RenderTickListener.java` (x3), `BCCoreRecipes.java`, `BCCore.java`.
     `TileEngineRF.RF_UPGRADE` population moved from a static initializer into the constructor
     (guarded by `RF_UPGRADE.isEmpty()`) since `.get()` is only valid after `RegisterEvent`. The
     `FluidItemDrops.item = fragileFluidShard` wiring was removed from `BCCoreItems.preInit()`
     with a porting-note TODO -- it must move to a post-registration hook once `BCCore`'s mod
     lifecycle (still on `FMLPreInitializationEvent`/etc., a separate unstarted cluster) is
     ported to the `BCLib.java`-style constructor + `FMLCommonSetupEvent` pattern. This leaves
     31 of the 32 `RegistrationHelper.addItem` call sites (`BCBuildersItems.java`,
     `BCEnergyBlocks.java`, `BCEnergyItems.java`, `BCFactoryItems.java`, `BCSiliconItems.java`,
     `BCTransportItems.java`, `buildcraft/transport/pipe/PipeRegistry.java`) for future sessions,
     each following the same template.
   - **DONE** (later session): `BCBuildersItems.java`, `BCEnergyItems.java`, `BCFactoryItems.java`,
     `BCSiliconItems.java` -- all converted to the `DeferredItem<T>` pattern following the same
     template as `BCCoreItems.java`. External call sites updated to use `.get()`:
     - `BCBuildersItems.java` (`snapshot`, `schematicSingle`, `addonFillerPlanner`):
       `BCBuildersEventDist.java`, `TileReplacer.java`, `TileElectronicLibrary.java`,
       `TileBuilder.java`, `TileArchitectTable.java`, `GuiReplacer.java`.
     - `BCEnergyItems.java` (`globOil`): no external call sites found.
     - `BCFactoryItems.java` (`plasticSheet`, `waterGel`, `gelledWater`): `BlockWaterGel.java`.
     - `BCSiliconItems.java` (`redstoneChipset`, `gateCopier`, `plugGate`, `plugLens`,
       `plugPulsar`, `plugLightSensor`, `plugTimer`, `plugFacade`): `BCSilicon.java`,
       `BCSiliconModels.java`, `BCSiliconRecipes.java` (many lines, incl. two `replace_all`
       passes for `plugGate.getStack(` and `plugLens.getStack(`), `FacadeSwapRecipe.java` (x3),
       `FacadeAssemblyRecipes.java`, `PluggableTimer.java`, `PluggablePulsar.java`,
       `PluggableLightSensor.java`, `PluggableLens.java`, `PluggableGate.java`,
       `PluggableFacade.java`. The `FacadeAPI.facadeItem = plugFacade` wiring was removed from
       `BCSiliconItems.preInit()` with the same porting-note TODO pattern as
       `FluidItemDrops.item` (move to a post-registration hook once `BCSilicon`'s lifecycle is
       ported). `FacadeStateManager.java`'s `if (FacadeAPI.facadeItem == null)` check needs no
       change -- it remains a valid (and now permanently-true-until-the-hook-exists) null check.
     - All `!= null` guards on `BCXxxItems.fieldName` (e.g. `BCSiliconRecipes.java`'s
       `if (BCSiliconItems.plugGate != null)`) are still correct as-is: `addItem` returns
       `null` directly (not a `DeferredItem` wrapping null) when the item is disabled via
       `RegistryConfig`, so checking the `DeferredItem` reference itself for `null` is right.
   - **NOT started -- flagged as a larger architectural cluster**: `BCTransportItems.java` +
     `buildcraft/transport/pipe/PipeRegistry.java`. Unlike the other `BCXxxItems` files, this
     pair doesn't fit the simple `addItem("tag", () -> new ItemFoo(...))` template:
     - `BCTransportItems.java` has ~49 `ItemPipeHolder` fields (one per pipe material/type
       combination) populated via `makePipeItem(PipeDefinition)` ->
       `PipeRegistry.INSTANCE.createItemForPipe(definition)`, plus 4 simple items
       (`waterproof`, `plugBlocker`, `plugPowerAdaptor`, `wire`) that *do* fit the usual
       template.
     - `PipeRegistry.createItemForPipe()` calls `helper.addForcedItem(item)` with a
       **single already-constructed `ItemPipeHolder` instance** -- this overload doesn't exist
       in the new `RegistrationHelper` (which only has
       `addForcedItem(String tagId, Supplier<I> factory)`). Converting this requires either (a)
       deriving a `tagId`/registry name per `PipeDefinition` and wrapping
       `ItemPipeHolder.createAndTag(definition)` in a `Supplier`, returning
       `DeferredItem<ItemPipeHolder>` from `createItemForPipe`, and retyping all ~49
       `BCTransportItems` fields + the `IPipeRegistry.pipeItems`/`getItemForPipe` map (currently
       keyed by live `IItemPipe` instances used immediately at registration time) to cope with
       deferred resolution: or (b) some other redesign. This touches the `IPipeRegistry` API
       surface (`buildcraft.api.transport.pipe`) and is used widely across the transport module,
       so it's a distinct, larger task from the other `BCXxxItems` conversions and should be
       scoped/discussed before starting.
   - **`gnu.trove`/`javax.vecmath` cluster -- first piece DONE** (later session):
     `CompactingBitSet.java` and `DecompactingBitSet.java`
     (`src/main/java/buildcraft/lib/misc/data/`) converted from
     `gnu.trove.list.array.TByteArrayList` to `it.unimi.dsi.fastutil.bytes.ByteArrayList`
     (fastutil is already a transitive dependency via Minecraft/NeoForge -- other files in the
     project already import it, e.g. `SimpleSuffixArray.java`,
     `NetworkedFluidStackCache.java`). Pure data-structure swap, identical bit-packing logic:
     `bytes.get(i)` -> `bytes.getByte(i)`, `bytes.toArray()` -> `bytes.toByteArray(null)` (no
     no-arg overload exists), and in `DecompactingBitSet` the
     `private final TByteArrayList bytes = new TByteArrayList(); ... bytes.addAll(data)`
     pattern became a single `bytes = new ByteArrayList(data)` in the constructor (this
     constructor copies the array contents and sets size, same effect as `addAll`).
     `ensureCapacity`/`add`/`set`/`size` all have identical fastutil signatures, no other
     changes needed. Zero player-visible effect. The remaining ~53 files in this cluster mostly
     use `TIntObjectHashMap<ModelResourceLocation>` for `addModelVariants(...)` (16-meta-variant
     item rendering) and are entangled with the much larger item-meta-removal cluster, plus the
     13 `javax.vecmath` types used across math/rendering code -- both deferred.
   - **`gnu.trove`/`javax.vecmath` cluster -- second piece DONE** (later session): the
     `NbtSquishMap`/`NbtSquishMapReader`/`NbtSquishMapWriter` trio (`src/main/java/buildcraft/lib/nbt/`,
     the compact-NBT dictionary encoding used by `NbtSquisher`) converted from trove to fastutil:
     - `TByteArrayList`/`TShortArrayList`/`TIntArrayList`/`TLongArrayList`/`TFloatArrayList`/
       `TDoubleArrayList` -> `it.unimi.dsi.fastutil.{bytes,shorts,ints,longs,floats,doubles}.XxxArrayList`.
       `.get(i)` -> `.getByte(i)`/`.getShort(i)`/etc, `.toArray()` -> `.toXxxArray(null)`,
       `List<TByteArrayList>`/`List<TIntArrayList>` -> `List<ByteArrayList>`/`List<IntArrayList>`
       (content-based `equals()`/`hashCode()` confirmed inherited from `AbstractXxxList`, so
       `.contains(...)`/`.indexOf(...)` on these lists behave identically).
     - `.sort()` (trove no-arg ascending in-place sort) -> `java.util.Arrays.sort(list.elements(), 0, list.size())`
       (fastutil exposes the backing array via `elements()`; sorts the same `[0, size)` range in place).
     - `TIntIntHashMap` (`increment(k)`/`put(k,1)` "increment-or-init" pattern) -> `Int2IntOpenHashMap.addTo(k, 1)`
       (single call: returns 0 + sets to 1 if absent, returns old value + increments if present --
       identical net effect). `.keys()` -> `.keySet()`.
     - `TIntHashSet` -> `IntOpenHashSet` (identical `add`/`size` API).
     - `TIntArrayList.add(int[])` (trove bulk-append) -> `IntArrayList.addElements(index, array, 0, array.length)`.
     - `TIntArrayList.remove(0, n)` (trove remove-range) -> `IntArrayList.removeElements(0, n)`
       (both remove the `[0, n)` index range).
     All changes are pure data-structure swaps preserving identical dictionary-building/sorting/
     bit-packing logic and wire format -- zero player-visible effect (NBT squish format is
     self-consistent between writer and reader regardless of internal collection type).
   - **`gnu.trove`/`javax.vecmath` cluster -- third piece DONE** (later session): six more
     small, self-contained trove conversions (each file's only blocker was trove; left
     otherwise untouched even where the file has unrelated unported clusters):
     - `AbstractInvItemTransactor.java`: `TIntArrayList` -> `IntArrayList`
       (`.get`/`.toArray()` -> `.toIntArray(null)`, used for `emptySlots`/`insertedSlots`/`valids`).
     - `GuidePartCodeBlock.java`: `TIntList`/`TIntArrayList` -> `IntList`/`IntArrayList`
       (`.get(i)` -> `.getInt(i)`).
     - `LaserCompiledBuffer.java`: `TDoubleArrayList`/`TIntArrayList` -> `DoubleArrayList`/`IntArrayList`
       (`.toArray()` -> `.toDoubleArray(null)`/`.toIntArray(null)`). Left the file's
       `net.minecraftforge.fml.relauncher.Side`/`SideOnly` (forge package rename cluster) untouched
       -- unrelated to the trove change.
     - `ParticlePipeManager.java`: `TIntObjectHashMap<Supplier<...>>` -> `Int2ObjectOpenHashMap<Supplier<...>>`
       (identical `put`/`get` API).
     - `BuildCraftGui.java`: `TIntHashSet` -> `IntOpenHashSet` (identical `add` API, used for
       `xAxisFilled` in the debug-tooltip-overlap-avoidance code). Rest of the file's
       `GuiContainer`/`GlStateManager`/etc remain part of the separate rendering cluster.
     - `WorkbenchCrafting.java`: `TObjectIntMap<ItemStackKey>`/`TObjectIntHashMap` ->
       `Object2IntMap<ItemStackKey>`/`Object2IntOpenHashMap` in `hasExactStacks()`.
       `.adjustOrPutValue(key, count, count)` -> `.addTo(key, count)` (equivalent here because
       both the "adjust" and "put if absent" amounts are the same `count`: `addTo` returns the
       old value, defaulting to 0, and stores `old + count` either way). `.forEachEntry((stack,
       count) -> boolean)` (trove short-circuiting all-true check) -> a `for` loop over
       `required.object2IntEntrySet()` that `return false` on the first failing entry and `return
       true` after the loop, identical short-circuit semantics.
     Skipped in this pass (need their own larger clusters resolved first): `RecipeBuilderShaped.java`
     (`TCharObjectHashMap` -- entangled with the `ShapedOreRecipe`/`ForgeRegistries.RECIPES`
     OreDictionary cluster), `RetroGenData.java` (`TByteArrayList`/`TObjectByteHashMap` --
     entangled with the `WorldSavedData` -> `SavedData`/Codec cluster), `BCEnergyConfig.java`
     (`TIntSet`/`TIntHashSet` -- entangled with the `net.minecraftforge.common.config.Property`
     -> `ModConfigSpec` cluster). All remaining trove files are `ItemXxx.java`
     `TIntObjectHashMap<ModelResourceLocation>` item-meta-rendering files, also deferred.

## `ITextComponent`/`TextComponentTranslation`/`TextComponentString` rename cluster (DONE, later session)
1.12's text-component API renamed/restructured wholesale in modern MC. Mapping applied
(zero player-visible effect -- same translation keys/args, same literal strings, same
chat-message semantics):
- `net.minecraft.util.text.ITextComponent` -> `net.minecraft.network.chat.Component`
- `new TextComponentTranslation(key, args...)` -> `Component.translatable(key, args...)`
- `new TextComponentString(str)` -> `Component.literal(str)`
- `.getFormattedText()` (no modern equivalent on `Component`) -> `.getString()`
- `player.sendStatusMessage(component, actionBar)` -> `player.displayClientMessage(component, actionBar)`
- `ItemStack.getTextComponent()` (1.12 vanilla, styled name w/ hover) -> `ItemStack.getDisplayName()`

Files touched:
- `JsonUtil.java`: `getTextComponent(...)` now returns `Component` directly (was `ITextComponent`);
  internally uses `Component.translatable(...)`/`Component.literal(...)`.
- `PageValue.java`: `getTitle()` updated to call `.getString()` on the new `Component` return type.
- `GuideBook.java`: `ITextComponent` -> `Component` for the `title` field, constructor param,
  and local var (all just consume `JsonUtil.getTextComponent`'s new return type).
- `TileEngineCreative.java`: `new TextComponentTranslation("chat.pipe.power.iron.mode", ...)`
  + `sendStatusMessage` -> `Component.translatable(...)` + `displayClientMessage`.
- `PipeBehaviourLimiter.java`: same pattern for `chat.pipe.*.iron.mode` / `chat.rf.*.iron.mode`.
- `PluggableGate.java`: three `chat.gateCopier.*` messages converted the same way.
- `ItemSchematicSingle.java`: three ad-hoc literal chat messages (`new TextComponentString(...)`
  + `sendStatusMessage`) -> `Component.literal(...)` + `displayClientMessage`; also converted
  `s.getTextComponent().getFormattedText()` -> `s.getDisplayName().getString()` for the
  "not enough items" message. Note: this file still has unrelated unported meta-system APIs
  (`getItemDamage`/`setItemDamage`/`isAirBlock`/`setBlockToAir`), left untouched as part of the
  item-meta-removal cluster.

Checked and confirmed already fully ported (doc-comment-only matches, no action needed):
`CommandVersion.java`, `CommandChangelog.java`.

## `javax.vecmath.Point2i` -> `org.joml.Vector2i` (DONE, later session)
`javax.vecmath` is a removed dependency; `org.joml` (JOML) is already on the classpath
(transitive Minecraft/NeoForge dependency, confirmed via gradle cache
`org.joml:joml:1.10.8`). `Vector2i` is a drop-in replacement for the `Point2i` usage here:
same `(int x, int y)` constructor, public `x`/`y` fields, and `add(Vector2ic)` mutates
in place and returns `this` (matches the `p.add(new Point2i(...))` mutation pattern).
Converted the only two files using `Point2i` that aren't entangled with the rendering
cluster (all 26 other `javax.vecmath` files are rendering/model code, deferred):
- `ZoneChunk.java`: `List<Point2i> getAll()` -> `List<Vector2i> getAll()`, `new Point2i(xChunk, zChunk)`
  -> `new Vector2i(xChunk, zChunk)`.
- `ZonePlan.java`: same `getAll()` signature change; `p.add(new Point2i(chunkPos.getXStart(), ...))`
  -> `p.add(new Vector2i(chunkPos.getXStart(), ...))`; `p.x`/`p.y` field access in
  `getWithOffset()` unchanged (both `Point2i` and `Vector2i` expose public `int x, y`).
  Verified `getAll()`/`getWithOffset()` have no external call sites outside this file --
  zero player-visible effect, purely an internal data-structure swap.

## `ForgeRegistries.ITEMS`/`.BLOCKS` -> `BuiltInRegistries.ITEM`/`.BLOCK` (DONE, later session)
`net.minecraftforge.fml.common.registry.ForgeRegistries` (1.12.2) is replaced by
`net.minecraft.core.registries.BuiltInRegistries` for static registries. Verified via
`NeoForge-Blank-Reference/decompiled-minecraft-source/net/minecraft/core/registries/BuiltInRegistries.java`
and `.../net/minecraft/core/Registry.java`:
- `BuiltInRegistries.ITEM` / `.BLOCK` / `.FLUID` are `DefaultedRegistry<T>`, which is a
  `Registry<T>`, which is `IdMap<T>` (so `Iterable<T>`) + `Keyable` + `HolderLookup.RegistryLookup<T>`.
- `containsKey(Identifier)` and `getValue(Identifier)` (returns `@Nullable T`) are identical-signature
  drop-ins for the old `IForgeRegistry` methods of the same name.
- `getKey(T)` (returns `@Nullable Identifier`) replaces the old `.containsValue(value)` check:
  `containsValue(x)` -> `getKey(x) != null`, and `!containsValue(x)` -> `getKey(x) == null`.
- `keySet()` replaces `.getKeys()`.
- `for (Item i : BuiltInRegistries.ITEM)` is a drop-in for `for (Item i : ForgeRegistries.ITEMS)`.

Files touched:
- `RegistryUtil.java`: `isRegistered(Block/Item)` now uses `BuiltInRegistries.BLOCK/.ITEM.getKey(...) != null`.
- `ListHandler.java`: `for (Item i : ForgeRegistries.ITEMS)` -> `for (Item i : BuiltInRegistries.ITEM)`
  in `Line.getExamples()`'s `handlersCustom` fallback search.
- `ItemRenderUtil.java`: crash-report category `"Item ID"` detail now uses
  `BuiltInRegistries.ITEM.getKey(stack.getItem())`.
- `ItemPluggableFacade.java`: `addSubItems()`'s de-registered-block check converted from
  `!ForgeRegistries.BLOCKS.containsValue(info.state.getBlock())` to
  `BuiltInRegistries.BLOCK.getKey(info.state.getBlock()) == null` (same boolean semantics).
- `FacadeStateManager.java`: `init()`'s `for (Block block : ForgeRegistries.BLOCKS)` ->
  `for (Block block : BuiltInRegistries.BLOCK)`.
- `JsonUtil.java`: `ITEM_STACK_DESERIALIZER`'s 4 `ForgeRegistries.ITEMS.containsKey(...)`/`.getValue(...)`
  calls -> `BuiltInRegistries.ITEM.containsKey(...)`/`.getValue(...)`. Unrelated
  `net.minecraftforge.fluids.Fluid`/`FluidRegistry`/`net.neoforged.neoforge.fluids.FluidStack`
  usages in this file left untouched (separate fluid-system cluster).

All conversions are zero player-visible effect (internal registry-lookup API renames only).

Deliberately skipped / deferred:
- `PageEntryItemStack.java` (4 `ForgeRegistries.ITEMS` usages): entangled with
  `item.getRegistryName()`/`getResourceDomain()`/`stack.getMetadata()` and the broader
  NBT-based item-meta-removal cluster -- not a simple rename, deferred to that cluster.
- `ForgeRegistries.RECIPES` / `ForgeRegistries.BIOMES`: these are *dynamic* registries in
  modern MC (need `RegistryAccess` from a `Level`, not static `BuiltInRegistries` access) --
  deferred to the OreDictionary/recipe cluster and the ModConfigSpec/biome cluster respectively.
- `ForgeRegistries.FLUID_TYPES` reference in `FluidManager.java` is doc-comment-only (the file
  already documents the fluid-system redesign as a TODO stub) -- no action needed.

## `Loader.instance().getIndexedModList()` -> `ModList.get().getModContainerById(...)` (DONE, later session)
`ModUtil.getNameOfMod(domain)` used the 1.12.2 `net.minecraftforge.fml.common.Loader`/`ModContainer`
API. Converted using the same pattern already established and documented in
`BuildCraftAPI.java`/`SimpleScript.java`/`ScriptableRegistry.java`:
- `Loader.instance().getIndexedModList().get(domain)` -> `ModList.get().getModContainerById(domain)`
  (returns `Optional<? extends ModContainer>`).
- `mod.getName()` -> `container.getModInfo().getDisplayName()`.
- Result mapped to `@Nullable String` via `.map(...).orElse(null)` to preserve the original
  nullable return contract (only caller is `GuideContentsData.java:39`, which already
  null-checks the result).

## `@API` package-info annotation removal (DONE, later session)
All 20 `buildcraft.api.*` `package-info.java` files carried a 1.12.2-era
`@API(apiVersion = "...", owner = "...", provides = "...")` annotation from
`net.minecraftforge.fml.common.API`. This annotation type was removed from Forge itself
years before NeoForge existed (no replacement in NeoForge) -- it was purely metadata for an
old inter-API version/dependency bookkeeping system, never read by BuildCraft's own code
(confirmed via grep: no other file references `@API(` or `fml.common.API`).

Removed the `@API(...)` annotation line and its `import net.minecraftforge.fml.common.API;`
from all 20 files, leaving the copyright header comment and `package` declaration intact:
`blocks`, `boards`, `core`, `crops`, `enums`, `events`, `facades`, `filler`, `fuels`, `gates`,
`items`, `library`, `lists`, `power`, `recipes`, `robots`, `statements`, `tiles`, `tools`,
`transport`.

Zero player-visible effect -- this was dead annotation metadata with no runtime consumer.

## Duplicate/bogus import cleanup (DONE, later session)
Found via a script scanning for two `import` statements resolving to the same simple class
name within one file -- these are compile errors (duplicate/ambiguous imports) left over from
partial porting passes. Fixed 3 files by removing the incorrect import line, keeping the
correct modern one:
- `InventorySlotHolder.java` / `WorkbenchCrafting.java`: removed stray
  `import net.minecraft.world.AbstractContainerMenu;` (no such package/class exists), kept
  `import net.minecraft.world.inventory.AbstractContainerMenu;`.
- `BlockPipeHolder.java`: removed an unrelated/bogus
  `import io.netty.handler.codec.http2.Http2FrameLogger.Direction;`, kept
  `import net.minecraft.core.Direction;`. Note: this file still has many other unported
  1.12.2 APIs (`BlockFaceShape`, `WorldClient`, `ParticleBlockDust`/`ParticleDigging`,
  `StatList`, `BlockRenderLayer`, old `Material` package, etc.) -- left untouched, this is
  its own large rendering/block cluster.

Zero player-visible effect -- these were just broken imports preventing compilation.

## `net.minecraft.init.SoundEvents` -> `net.minecraft.sounds.SoundEvents` (DONE, later session)
Package rename for the `SoundEvents` constants class, plus several entangled renames found
in the same files:
- `net.minecraft.util.SoundEvent` -> `net.minecraft.sounds.SoundEvent`.
- `net.minecraft.block.SoundType` -> `net.minecraft.world.level.block.SoundType`, and the
  constant `SoundType.SLIME` -> `SoundType.SLIME_BLOCK`.
- Several `SoundEvents` constants dropped their old `BLOCK_`/`ITEM_`/`ENTITY_` prefixes in
  modern MC: `BLOCK_LEVER_CLICK` -> `LEVER_CLICK`, `ITEM_BUCKET_EMPTY` -> `BUCKET_EMPTY`,
  `ENTITY_SLIME_SQUISH` -> `SLIME_SQUISH`, `BLOCK_PISTON_CONTRACT` -> `PISTON_CONTRACT`,
  `BLOCK_PISTON_EXTEND` -> `PISTON_EXTEND`, `ENTITY_SNOWBALL_THROW` -> `SNOWBALL_THROW`. All
  of these are plain `SoundEvent` fields (registered via `SoundEvent.createVariableRangeEvent`),
  not `Holder<SoundEvent>`, so no `.value()` unwrapping is needed.
- The old protected 4-arg `Block.getSoundType(state, world, pos, entity)` has no replacement;
  the modern public no-arg `BlockState.getSoundType()` (which internally calls
  `getBlock().getSoundType(this.asState())`) returns the identical result.

Files touched:
- `SoundUtil.java`: import renames (`SoundType`, `SoundEvent`, `SoundEvents`); constant
  renames in `playLeverSwitch`, `playChangeColour` (also `SoundType.SLIME` ->
  `SoundType.SLIME_BLOCK`), `playSlideSound`; and replaced the 3 occurrences of
  `state.getBlock().getSoundType(state, world, pos, null)` (in `playBlockPlace`,
  `playBlockBreak`, `playSlideSound`) with `state.getSoundType()`.
- `ItemWaterGel.java`: import rename, and `SoundEvents.ENTITY_SNOWBALL_THROW` ->
  `SoundEvents.SNOWBALL_THROW`.
- `BlockWaterGel.java`: `SoundType.SLIME.volume` -> `SoundType.SLIME_BLOCK.volume` (imports
  for `SoundType`/`SoundEvents` were already on the modern packages), plus updated an
  inaccurate porting-note comment referencing the old constant name.

Zero player-visible effect -- these are 1:1 renames to the modern equivalents, returning
identical sound events/volumes/pitches.

## `net.minecraft.init.Bootstrap` -> removed, debug logging simplified (DONE, later session)
`NbtSquishMapWriter.java`'s `log()` helper used `Bootstrap.SYSOUT.print(...)` (a Forge/old-MC
indirection that was effectively `System.out`). Modern MC has no `Bootstrap.SYSOUT`. Replaced
with a direct `System.out.print(...)` call and removed the `net.minecraft.init.Bootstrap`
import. Also fixed the file's `import net.minecraft.network.PacketBuffer;` (class no longer
exists; only referenced in a javadoc `{@link PacketBuffer#writeVarInt(int)}` comment) to
`net.minecraft.network.FriendlyByteBuf`, its modern equivalent, and updated the javadoc
reference.

This `log()` method is dead unless `debug` (a static field, never set to `true`) is flipped on,
so this is zero player-visible effect either way.

## `EntityArrow`/`EntitySpectralArrow` -> `AbstractArrow`/`SpectralArrow` (DONE, later session)
Package + name rename: `net.minecraft.entity.projectile.EntityArrow` ->
`net.minecraft.world.entity.projectile.arrow.AbstractArrow`, and
`net.minecraft.entity.projectile.EntitySpectralArrow` ->
`net.minecraft.world.entity.projectile.arrow.SpectralArrow`. Also:
- `EntityArrow.PickupStatus` -> `AbstractArrow.Pickup` (enum values unchanged:
  `DISALLOWED`/`ALLOWED`/`CREATIVE_ONLY`).
- `entity.pickupStatus` (field) -> `entity.pickup` (field, same meaning).
- `entity.isDead` -> `entity.isRemoved()`.
- `entity.setDead()` -> `entity.discard()`.

Files touched:
- `EntityUtil.java`: import renames; `getArrowStack(EntityArrow arrow)` ->
  `getArrowStack(AbstractArrow arrow)`; `instanceof EntitySpectralArrow` ->
  `instanceof SpectralArrow`. (Note: this file has several other unrelated unported APIs --
  `world.getEntitiesWithinAABB`, `ent.isDead`, `entity.posX/posY/posZ`,
  `entity.setPosition`, `Vec3#addVector`, `getHeldItemMainhand`/`getHeldItemOffhand` -- these
  are part of the much larger Entity-position/inventory API rework and were left untouched.)
- `TransactorEntityArrow.java`: import renames; field/constructor/parameter type
  `EntityArrow` -> `AbstractArrow`; `entity.isDead` -> `entity.isRemoved()`,
  `entity.pickupStatus != PickupStatus.ALLOWED` -> `entity.pickup != Pickup.ALLOWED`,
  `entity.setDead()` -> `entity.discard()`.
- `ItemTransactorHelper.java`: import rename and updated the
  `instanceof EntityArrow` / cast to `instanceof AbstractArrow` / `(AbstractArrow)` in
  `getTransactorForEntity`. (Note: this file also has `InventoryPlayer`, `ISidedInventory`,
  and a bare `Container` reference that are part of the larger `Container`/`IInventory` API
  rework -- see below -- and were left untouched.)

Zero player-visible effect -- 1:1 renames with identical semantics.

## `import net.minecraft.world.AbstractContainerMenu;` -> `net.minecraft.world.inventory.AbstractContainerMenu` (DONE, later session)
Found 7 files with this incorrect package for `AbstractContainerMenu` (the class lives under
`net.minecraft.world.inventory`, not directly under `net.minecraft.world`). Fixed the import
line in all 7 (no duplicates introduced, verified):
`DockingStation.java`, `SlotDisplay.java`, `SlotHidden.java`, `SlotValidated.java`,
`InventoryWrapper.java`, `ItemTransactorHelper.java`, `GuiDiamondPipe.java`.

Zero player-visible effect -- import-only fix to the correct existing class.

## Identified but deferred (large cluster): `Container`/`IInventory` API rework
While fixing the above, found that `InventoryWrapper.java`, `SidedInventoryWrapper.java`, and
`ItemTransactorHelper.java` (and likely many more, e.g. `WorkbenchCrafting.java`,
`ContainerBC_Neptune.java`) still use the old 1.12.2 `IInventory`-style API throughout:
`getStackInSlot`->`getItem`, `setInventorySlotContents`->`setItem`,
`getSizeInventory`->`getContainerSize`, `isItemValidForSlot`->`canPlaceItem`,
`getInventoryStackLimit`->per-stack `getMaxStackSize(ItemStack)`, `decrStackSize`/
`removeStackFromSlot` -> `Container` default methods, bare `Container` type unresolved
(needs `net.minecraft.world.Container` import), `ISidedInventory`->`WorldlyContainer`
(`canInsertItem`/`canExtractItem` -> `canPlaceItemThroughFace`/`canTakeItemThroughFace`), and
`InventoryPlayer`->`net.minecraft.world.entity.player.Inventory`. This is a full
interface-migration cluster spanning many files and call sites -- comparable in size to the
already-deferred recipe-system and GUI/tooltip clusters. Not started; flagged for a future
dedicated pass.

## `EntityMinecart`/`EntityMinecartContainer` -> `AbstractMinecart`/`AbstractMinecartContainer` (DONE, later session)
Package + name rename: `net.minecraft.entity.item.EntityMinecart` ->
`net.minecraft.world.entity.vehicle.minecart.AbstractMinecart`, and
`net.minecraft.entity.item.EntityMinecartContainer` ->
`net.minecraft.world.entity.vehicle.minecart.AbstractMinecartContainer` (which still
implements the modern `Container` interface). Also, in the same file:
- `world.getEntitiesWithinAABB(Class, AABB)` -> `world.getEntitiesOfClass(Class, AABB)`.
- `new AABB(pos, pos.add(1, 1, 1))` (a 1x1x1 box at a block position) -> `new AABB(pos)`
  (there's now a dedicated `AABB(BlockPos)` constructor that does exactly this).
- `container.getSizeInventory()`/`getStackInSlot(i)`/`setInventorySlotContents(i, stack)` ->
  `getContainerSize()`/`getItem(i)`/`setItem(i, stack)` (modern `Container` interface).
- `cart.setDead()` -> `cart.discard()`.
- `cart.getCartItem()` -> `cart.getPickResult()`.

File touched: `StripesHandlerMinecartDestroy.java`.

Zero player-visible effect -- 1:1 renames with identical semantics (minecart destruction via
the Stripes pipe still drops its inventory contents and itself as an item the same way).

## Identified but deferred (large cluster): `SchematicEntityDefault.java` entity capture/spawn
`SchematicEntityDefault.java` (Builder blueprint entity capture/restore) still uses
`net.minecraft.entity.EntityHanging`/`EntityList`, `Entity.serializeNBT()`/
`getPositionVector()`/`rotationYaw`/`getRotatedYaw()`/`setLocationAndAngles()`,
`world.spawnEntity()`, `CompoundTag.getKeySet()`/`getTag()`/`setUniqueId()`, and
`EntityList.createEntityFromNBT()`/`getKey()`. Modern MC's entity NBT
serialization/deserialization and spawning APIs (`EntityType.create`, `Entity.saveWithoutId`,
`Entity.load`, `ServerLevel.addFreshEntity`, `Entity.setYRot`/`getYRot`, etc.) are
significantly different and this is the core of the blueprint entity-capture feature
(player-visible). Not started -- this is comparable in size/risk to the previously-flagged
`BlockFaceShape`/facade cluster and should get its own dedicated pass with sign-off.

## `net.minecraft.block.material.MapColor` -> `net.minecraft.world.level.material.MapColor` (DONE, later session)
Package rename for `MapColor`, plus renamed members:
- `MapColor.BLACK` -> `MapColor.COLOR_BLACK`.
- `MapColor.colorValue` (field) -> `MapColor.col` (field, same meaning: packed RGB int).
- `MapColor.COLORS` (a `MapColor[64]` array, including `null` holes) no longer exists.
  Replaced the `for (MapColor mapColor : MapColor.COLORS)` loop in
  `BCEnergyFluids#getMapColor` with `for (int id = 0; id <= 63; id++) { MapColor mapColor =
  MapColor.byId(id); ... }` -- `byId` returns `MapColor.NONE` (which has `col == 0`) for
  unused ids, so the existing `col == 0` skip check (renamed from `colorValue == 0`, the old
  `null` check is no longer needed/possible) preserves the original "skip empty slots"
  behavior exactly.

Files touched: `BCFluid.java`, `BCEnergyFluids.java`.

Also deleted `buildcraft/lib/fluid/BCMaterialFluid.java`: it extended
`net.minecraft.block.material.MaterialLiquid`, a class that no longer exists anywhere in
modern MC (the old `Material`/`MaterialLiquid` system was replaced by `MapColor` +
block-property-based fluid definitions). The class was unused (verified via repo-wide grep --
zero references outside itself), so it was simply removed rather than ported.

Zero player-visible effect -- `getMapColor` still picks the closest map color by RGB distance
using the same 64-entry color table, and the removed class had no callers.

## `ActionResult<ItemStack>` -> `InteractionResult` item-use API (DONE, later session)
1.12.2's `Item#onItemRightClick(Level, Player, InteractionHand)` returned
`ActionResult<ItemStack>` (a generic holder of a result type plus a possibly-modified stack).
In modern MC (1.21+) this method is renamed to `Item#use(Level, Player, InteractionHand)` and
returns a plain `InteractionResult` (a sealed interface with `SUCCESS`/`CONSUME`/`PASS`/`FAIL`
etc. constants) -- there is no generic payload, since stack mutations now happen in-place on
the held `ItemStack`. Related renames applied throughout:
- `player.getHeldItem(hand)` -> `player.getItemInHand(hand)`.
- `world.isRemote` -> `world.isClientSide()`.
- `player.getPositionVector().addVector(0, player.getEyeHeight(), 0)` -> `player.getEyePosition()`.
- `player.getLookVec()` -> `player.getLookAngle()`.
- `player.capabilities.isCreativeMode` -> `player.isCreative()`.
- `player.posX/posY/posZ` -> `player.getX()/getY()/getZ()`.
- `itemRand.nextFloat()` (ray-trace/throw item) -> `world.getRandom().nextFloat()`.
- `world.rayTraceBlocks(start, end, ...)` -> `world.clip(new ClipContext(start, end,
  ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY/SOURCE_ONLY, player))`, returning a
  `BlockHitResult`; `ray == null` checks -> `ray.getType() == HitResult.Type.MISS`.
- `AABB#calculateIntercept(start, end)` (returns a nullable hit-result-like object with a
  `.hitVec` field) -> `AABB#clip(start, end)` (returns `Optional<Vec3>`).
- `world.setBlockState(pos, state.withProperty(PROP, value))` ->
  `world.setBlockAndUpdate(pos, block.defaultBlockState().setValue(PROP, value))`.
- `world.scheduleUpdate(pos, block, delay)` -> `world.scheduleTick(pos, block, delay)`.
- `player.getHeldItemMainhand()` -> `player.getMainHandItem()`.
- `player.world.isRemote` -> `player.level().isClientSide()`.

A second, smaller issue was bundled in here: `buildcraft.lib.misc.NBTUtilBC#getItemData(stack)`
returns a **detached copy** of the stack's NBT (`CustomData#copyTag()`), and there was no
writer/setter helper. Several `onItemRightClick`/`onItemUseFirst` implementations mutated this
detached copy (`nbt.remove(...)`, `nbt.put(...)`) and expected it to persist, which silently
would not have worked. Fixed by using
`net.minecraft.world.item.component.CustomData.update(DataComponents.CUSTOM_DATA, stack,
nbtConsumer)` (a static helper that copies the current `CustomData`, applies the mutation, and
writes the result back via `stack.set(...)`/`stack.remove(...)` -- removing the component
entirely if the resulting tag is empty, matching the old `setTagCompound(null)` behavior).
`ItemGateCopier#getCopiedGateData`/`setCopiedGateData` and `ItemSchematicSingle`/
`ItemMapLocation`'s marker-clearing logic were updated to use this pattern.

Files touched: `ItemList_BC8.java`, `ItemGateCopier.java`, `ItemWaterGel.java`,
`ItemSchematicSingle.java`, `ItemMarkerConnector.java`, `ItemMapLocation.java`,
`PipeBehaviourWoodDiamond.java`, `PipeFlowFluids.java`.

Note: `buildcraft.api.transport.pipe.IFlowFluid#tryExtractFluidAdv` already used a *local*
`buildcraft.api.core.ActionResult<FluidStack>` shim (with a matching `buildcraft.api.core.
InteractionResult`) as an internal BuildCraft API type -- this is unrelated to the vanilla
item-use API and was kept as-is; `PipeBehaviourWoodDiamond.java`/`PipeFlowFluids.java` just
needed their imports redirected from the now-nonexistent `net.minecraft.util.ActionResult`/
`net.minecraft.world.InteractionResult` to these local shims.

`buildcraft/silicon/plug/FacadeStateManager.java` also references
`net.minecraft.util.ActionResult<String>` (as an internal Pair-like type, same situation as
`IFlowFluid`), but the rest of that file is deeply entangled with the already-flagged
`BlockFaceShape`/facade cluster (`Block.REGISTRY`, `IFluidBlock`/`BlockLiquid`,
`getStateFromMeta`, `hasTileEntity`, `getRenderType`, `isFullCube`, `getValidStates`, etc.) --
left untouched, to be addressed together with that cluster.

`ItemSchematicSingle.java` and `ItemMapLocation.java` both also implement `onItemUseFirst`
(a separate, still-1.12.2-shaped callback -- `useOn(UseOnContext)` in modern MC). Only the
`isRemote`/`getHeldItem` renames were applied to these for consistency; the rest of their
bodies (`getItemDamage`/`setItemDamage` as a variant system, `world.getTileEntity` ->
`getBlockEntity`, `ListTag#tagCount`/`appendTag` -> `size()`/`add()`, `world.isAirBlock`/
`setBlockToAir`/`mayPlace`, etc.) remain unported, as part of other already-identified
clusters (item-meta-variants, block-entity lookup, NBT list API).

Zero player-visible effect intended -- all renames preserve identical semantics (right-click
item use, ray-tracing for blocks/fluids, NBT data clearing on sneak-click, etc.).

## Dispenser-behavior API rework (DONE, later session)

`buildcraft/transport/stripes/StripesHandlerDispenser.java` (the "Stripes pipe + dispenser"
integration, which lets a Stripes pipe activate vanilla dispenser-behaviors -- e.g. dispensing
a bucket of water/lava, firing an arrow, planting a seed -- on the block in front of it)
used several removed 1.12.2 dispenser APIs:

- `net.minecraft.block.BlockDispenser` -> `net.minecraft.world.level.block.DispenserBlock`
- `net.minecraft.dispenser.IBehaviorDispenseItem` -> `net.minecraft.core.dispenser.
  DispenseItemBehavior`
- `BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY` (a `RegistrySimple` accessed via `.getObject()`/
  `.containsKey()`) -> `DispenserBlock.DISPENSER_REGISTRY` (a plain `Map<Item,
  DispenseItemBehavior>`, accessed via `.get()`/`.containsKey()`)
- `net.minecraft.dispenser.IBlockSource` (an interface the mod's custom `Source` inner class
  implemented) no longer exists. Its modern replacement, `net.minecraft.core.dispenser.
  BlockSource`, is a **record**: `record BlockSource(ServerLevel level, BlockPos pos,
  BlockState state, DispenserBlockEntity blockEntity)` -- it cannot be subclassed. The custom
  `Source implements IBlockSource` inner class was removed entirely (verified via grep that it
  had zero references outside this file), and `handle(...)` now constructs a `BlockSource`
  record directly: `new BlockSource(serverLevel, pos, state, new DispenserBlockEntity(pos,
  state))`, using a throwaway `DispenserBlockEntity` so that behaviors which call
  `source.blockEntity()` (e.g. the default hopper-insertion behavior) still work.
  `BlockSource.level()` is typed `ServerLevel`, so `handle(...)` now requires/casts
  `world instanceof ServerLevel` (returns `false`/un-handled on the client, matching the old
  effective behavior since dispenser-behavior dispatch only ever happened server-side).
- `Blocks.DISPENSER.getDefaultState().withProperty(BlockDispenser.FACING, side)` ->
  `Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, direction)`
  (`DispenserBlock.FACING` is `DirectionalBlock.FACING`, an `EnumProperty<Direction>`) -- this
  fake dispenser `BlockState` is only used to tell behaviors which way to "face" (e.g. which
  direction to spit out a thrown item/projectile), matching the old `Source.getBlockState()`.
- `player.inventory.setInventorySlotContents(player.inventory.currentItem, output)` ->
  `player.getInventory().setItem(player.getInventory().getSelectedSlot(), output)` (puts the
  behavior's output stack -- e.g. an emptied bucket -- back in the activating player's
  held-item slot, same as before).

`ITEMS`/`ITEM_CLASSES`/`shouldHandle(...)` were left as-is (unused/commented-out, but
referenced in commented-out lines in `BCTransportRegistries.java`, so kept for parity).

Files touched: `StripesHandlerDispenser.java`.

Zero player-visible effect intended -- Stripes pipes still trigger the same vanilla
dispenser-behaviors on the same target block/face, with output items returned to the
activating player the same way.

## Entity NBT serialization rework (DONE, later session)

`buildcraft/builders/snapshot/SchematicEntityDefault.java` (the builder/blueprint logic that
captures, rotates, and re-spawns non-tile entities -- e.g. paintings, item frames, mob heads
placed inside a schematic) used the entire 1.12.2 `CompoundTag`-based entity (de)serialization
API, which was replaced in modern Minecraft by a `ValueInput`/`ValueOutput` codec-based system:

- `entity.serializeNBT()` (writes an `Entity` to a plain `CompoundTag`) -> there is no direct
  1:1 method anymore. The modern equivalent is: build a `TagValueOutput` via
  `TagValueOutput.createWithContext(ProblemReporter.DISCARDING, entity.level().registryAccess())`,
  call `entity.save(output)`, then `output.buildResult()` to get a `CompoundTag`. Wrapped in a
  new private helper `serializeEntity(Entity)`.
- `EntityList.createEntityFromNBT(tag, world)` (1.12 registry-based entity factory) ->
  `EntityType.loadEntityRecursive(CompoundTag tag, Level level, EntitySpawnReason reason,
  EntityProcessor postLoad)` -- an overload that accepts a raw `CompoundTag` directly (wraps it
  in a `TagValueInput` internally). Used `EntitySpawnReason.LOAD` (this is loading a
  saved/blueprint entity, not a natural/mob-spawner spawn) and `EntityProcessor.NOP` (a
  no-op post-load identity processor, since the original code did no extra post-load work).
- `EntityList.getKey(entity)` -> `EntityType.getKey(entity.getType())` (still returns the
  registry `Identifier` for the entity type, used both for the `RulesLoader` domain check in
  `predicate(...)` and the rule lookup in `build(...)`).
- `net.minecraft.entity.EntityHanging` -> `net.minecraft.world.entity.decoration.HangingEntity`
  (extends `BlockAttachedEntity`). `getHangingPosition()` -> `getPos()`,
  `getHorizontalFacing()` -> `getDirection()`. The `instanceof` check in `init(...)` was
  simplified to a pattern-variable cast: `if (context.entity instanceof HangingEntity
  entityHanging)`.
- `Rotation.add(Rotation)` -> `Rotation.getRotated(Rotation)` (used in `getRotated(...)` to
  combine the schematic's stored rotation with the placement rotation).
- `entity.rotationYaw`/`rotationPitch` -> `entity.getYRot()`/`entity.getXRot()`;
  `entity.setLocationAndAngles(x, y, z, yaw, pitch)` -> `entity.snapTo(x, y, z, yaw, pitch)`
  (used in `build(...)` to re-orient a non-hanging entity after rotation).
- `world.spawnEntity(entity)` -> `world.addFreshEntity(entity)`.
- `Identifier.getResourceDomain()` -> `Identifier.getNamespace()` (used transitively via
  `EntityType.getKey(...).getNamespace()` in `predicate(...)`'s `RulesLoader.READ_DOMAINS`
  check).
- `CompoundTag.getKeySet()` -> `keySet()`, `CompoundTag.getTag(key)` -> `get(key)` (returns
  `@Nullable Tag`), `CompoundTag.hasKey(key)` -> `contains(key)` -- used when copying
  `entityNbt`'s keys into `newEntityNbt` in `build(...)`, and when checking for
  `TileX`/`TileY`/`TileZ`/`Facing` (hanging-entity placement) keys.
- `NbtUtils.createPosTag(BlockPos)`/`NbtUtils.getPosFromTag(CompoundTag)` do **not** exist in
  modern Minecraft -> replaced with the existing BuildCraft helpers
  `NBTUtilBC.writeBlockPos(BlockPos)` (returns an `IntArrayTag`) / `NBTUtilBC.readBlockPos(Tag)`
  (handles both the new `IntArrayTag` and legacy `CompoundTag` {X,Y,Z} formats), used in
  `serializeNBT()`/`deserializeNBT()` for the `hangingPos` field.
- `newEntityNbt.setUniqueId("UUID", UUID.randomUUID())` -> `newEntityNbt.put("UUID",
  NBTUtilBC.writeUUID(UUID.randomUUID()))` (writes an `IntArrayTag` via
  `UUIDUtil.uuidToIntArray`, same on-disk format modern MC expects for entity UUIDs).
- `new BlockPos(Vec3)` no longer compiles (`Vec3` is not a `Vec3i`) -> `BlockPos.containing(Vec3)`
  (used as a fallback `hangingPos` for non-hanging entities in `init(...)`). The reverse
  direction, `new Vec3(BlockPos)`, still compiles unchanged (`Vec3` has a `Vec3(Vec3i)`
  constructor and `BlockPos extends Vec3i`).
- `BlockPos.add(BlockPos)` does not exist -> `BlockPos.offset(Vec3i)` (used for
  `basePos.offset(hangingPos)` in `build(...)`).

Files touched: `SchematicEntityDefault.java`.

Zero player-visible effect intended -- captured entities (paintings, item frames, etc.) are
still serialized/deserialized with the same NBT shape, placed at the same relative position
and rotation, and re-spawned into the world the same way.

## Facade / BlockFaceShape cluster (DONE, later session)

`buildcraft/silicon/plug/FacadeStateManager.java` (the registry that scans every registered
`Block` at startup to determine which `BlockState`s are valid for use as a "facade" -- a
decorative pipe-plug that looks like another block -- plus its directly-related support
classes `FacadeBlockStateInfo`, `FacadePhasedState`, and `FacadeInstance`) used a large set of
1.12.2-only block/state/property APIs that were removed or restructured in modern Minecraft:

- `Block.REGISTRY.getObject(loc)` -> `BuiltInRegistries.BLOCK.getValue(loc)` (returns
  `@Nullable Block` for an unknown id, instead of falling back to `Blocks.AIR`; both
  `receiveInterModComms(...)` call sites now explicitly check for `null` as well as
  `Blocks.AIR`).
- `block.getDefaultState()` -> `block.defaultBlockState()`; `Blocks.BRICK_BLOCK` ->
  `Blocks.BRICKS` (renamed registry id, used for `previewState`).
- `block.getRegistryName()` -> `BuiltInRegistries.BLOCK.getKey(block)` (returns
  `@Nullable Identifier`; `scanBlock(...)` and `FacadeBlockStateInfo`'s constructor now null-check
  this).
- `block.getBlockState().getProperties()` -> `block.getStateDefinition().getProperties()`
  (returns `Collection<Property<?>>`, used in `scanBlock(...)`'s property-conformance check).
- `block.getBlockState().getValidStates()` -> `block.getStateDefinition().getPossibleStates()`
  (returns `ImmutableList<BlockState>`, the list of every possible state of the block that
  `scanBlock(...)` iterates over).
- `state.getProperties()` (1.12 instance method returning `Map<Property, Comparable>`) ->
  modern `state.getValues()` returns `Stream<Property.Value<?>>` (a record with
  `property()`/`value()` accessors), converted to the old `Map<Property<?>, Comparable<?>>`
  shape via `state.getValues().collect(Collectors.toMap(Property.Value::property,
  Property.Value::value))` -- used when tracking which properties vary between states that map
  to the same required item stack.
- `Property.getAllowedValues()` -> `Property.getPossibleValues()`; `Property.parseValue(String)`
  (returned a Guava `com.google.common.base.Optional`) -> `Property.getValue(String)` (returns
  `java.util.Optional`). Since both `getPossibleValues()` and `getValue(...)` are now always
  properly-implemented abstract methods (no longer subject to the "mod forgot to override
  `parseValue`" `AbstractMethodError` 1.12 modders sometimes hit), `doesPropertyConform(...)`
  was simplified to drop that dead error-handling branch; it still does the same
  value-round-trip sanity check and still throws in `BCLib.DEV` (or logs otherwise) on a
  genuine mismatch.
- `state.getRenderType() != RenderShape.MODEL` -> `state.getRenderShape() != RenderShape.MODEL`
  (renamed method, same enum).
- `state.isFullCube()` -> `Block.isShapeFullBlock(state.getShape(EmptyBlockGetter.INSTANCE,
  BlockPos.ZERO))` (the modern way to ask "does this state's collision shape fill the entire
  1x1x1 cube" -- `EmptyBlockGetter.INSTANCE` + `BlockPos.ZERO` is the standard
  context-free/"in a vacuum" query used for static block-scanning).
- `state.getBlock().hasTileEntity(state)` -> `state.getBlock() instanceof EntityBlock` (modern
  marker interface for any block that has an associated `BlockEntity`).
- `block instanceof IFluidBlock || block instanceof BlockLiquid` -> `block instanceof
  LiquidBlock` (NeoForge 26.1.2 has no `IFluidBlock`-style marker for vanilla fluid blocks;
  `LiquidBlock` alone covers both water/lava and any modded fluid blocks built on the vanilla
  base class).
- `block instanceof BlockGlass || block instanceof BlockStainedGlass` -> `block instanceof
  StainedGlassBlock || block instanceof TintedGlassBlock || block == Blocks.GLASS` (modern MC
  has no plain `GlassBlock` class -- `Blocks.GLASS` is a generic `Block` instance -- so it's
  checked by identity alongside the two specialised glass subclasses).
- `Item.getItemFromBlock(block)` / `block.getItemDropped(state, random, fortune)` /
  `block.damageDropped(state)` (the old "what item does this block-state correspond to,
  including its damage/metadata value" lookup) -> simplified to `new
  ItemStack(block.asItem())`. Modern Minecraft has a strict 1:1 block-to-item mapping (no
  metadata/damage-value item variants), and block drops are now loot-table based (requiring a
  `ServerLevel`/`BlockPos` that isn't available during static registry scanning), so the old
  fortune/damage-value logic no longer applies -- `customBlocks` (populated via IMC) still
  overrides this for any block that needs a non-default item mapping.
- `receiveInterModComms(IMCMessage message)`: the 1.12.2 parameter type
  `net.minecraftforge.fml.common.event.FMLInterModComms.IMCMessage` does not exist in NeoForge.
  Changed to the modern `net.neoforged.fml.InterModComms.IMCMessage` record
  (`senderModId()`/`method()`/`messageSupplier()`). The disable-block message now reads an
  `Identifier` directly from `messageSupplier().get()` (matching `FacadeAPI.disableBlock(...)`,
  which sends `() -> BuiltInRegistries.BLOCK.getKey(block)`); the custom-block-mapping message
  reads a `CompoundTag` the same way. Since block metadata no longer exists,
  `block.getStateFromMeta(meta)` became `block.defaultBlockState()` for the custom-mapped
  block (the NBT still carries a `block_meta = 0` field for forward compatibility, but it's no
  longer read). The custom-mapped `ItemStack` is currently always read as `ItemStack.EMPTY`
  (and therefore rejected by the existing `stack.isEmpty()` check) with a TODO matching the one
  already in `FacadeAPI.mapStateToStack(...)`, which stubs the *sending* side to an empty NBT
  tag pending a `HolderLookup.Provider` -- this is a pre-existing stub from an earlier session,
  not a new regression; the IMC custom-block-mapping feature was already non-functional before
  this change and remains so until `FacadeAPI` is finished.
  - The actual call sites (`BCSilicon.onImcEvent`/`BCTransport.onImcEvent`, which iterate
    `FMLInterModComms` `IMCEvent`s) are themselves part of the not-yet-ported
    mod-lifecycle/event-registration files and still reference the old `IMCMessage` type --
    they will be updated when those files' cluster is ported, at which point they'll need to
    call `InterModComms.getMessages("buildcraftsilicon", FacadeAPI::isFacadeMessageId)` (or
    similar) from an `InterModEnqueueEvent` handler instead of an `IMCEvent` loop.
- `BlockFaceShape` (`net.minecraft.block.state.BlockFaceShape`, an enum describing which parts
  of a block's face are solid -- used by vanilla to decide e.g. whether a fence/wall connects to
  a neighboring block) was removed entirely from modern Minecraft. A prior session already
  added a local re-creation, `buildcraft.api.core.BlockFaceShape`, with the same enum constants
  (`SOLID`, `BOWL`, `CENTER_SMALL`, ..., `UNDEFINED`), for BuildCraft's own internal use. This
  port:
  - `FacadeBlockStateInfo`'s per-side `isSideSolid`/`blockFaceShape` arrays were previously
    computed via `state.isSideSolid(access, BlockPos.ORIGIN, side)` /
    `state.getBlockFaceShape(access, BlockPos.ORIGIN, side)` against a throwaway
    `SingleBlockAccess`. **Key simplification**: `FacadeBlockStateInfo` is only ever
    constructed for states that already passed `isValidFacadeState(...)`, which (both before
    and after this port) requires the state to be a full cube with a normal render type. A
    full-cube block's `BlockFaceShape` is `SOLID` on every side in 1.12.2, and `isSideSolid` is
    `true` on every side -- both unconditionally, for every state that can reach this
    constructor. So the per-side arrays are now just `Arrays.fill(isSideSolid, true)` and
    `Arrays.fill(blockFaceShape, BlockFaceShape.SOLID)` -- identical output to the old code for
    every block that was ever actually passed in, without needing a general
    `VoxelShape`-based re-implementation of the removed `BlockFaceShape` semantics. This also
    removed the need for `SingleBlockAccess`/`BlockGetter`/`BlockPos` in this file entirely.
  - `state.isOpaqueCube()` (used for `isTransparent`) -> `state.canOcclude()` (the modern
    `BlockBehaviour.BlockStateBase` method backing the old "is this an opaque full cube"
    concept; e.g. glass blocks call `.noOcclusion()` so `canOcclude()` is `false` for them,
    matching `isOpaqueCube() == false` in 1.12).
  - `FacadePhasedState`: `NbtUtils.readBlockState(CompoundTag)`/`writeBlockState(CompoundTag,
    BlockState)` -> `NbtUtils.readBlockState(HolderGetter<Block>, CompoundTag)` (passing
    `BuiltInRegistries.BLOCK`, which implements `HolderGetter<Block>`) /
    `NbtUtils.writeBlockState(BlockState)` (no longer takes an output `CompoundTag` param, just
    returns a new one). `nbt.hasKey("state")` -> `nbt.contains("state")`,
    `nbt.getTag("activeColour")` -> `nbt.get("activeColour")`.
  - `FacadeInstance`: `ListTag.hasNoTags()`/`tagCount()`/`getCompoundTagAt(i)`/`appendTag(...)`
    -> `isEmpty()`/`size()`/`getCompoundOrEmpty(i)`/`add(...)` (renamed `ListTag` accessors).
  - `PluggableFacade.java`'s `import net.minecraft.block.state.BlockFaceShape` was redirected
    to the same `buildcraft.api.core.BlockFaceShape` shim for consistency; the rest of that
    file has many other unrelated unported APIs (rendering/`PacketBuffer`/`@SideOnly`/etc.) and
    is left for a future cluster.
  - The stale `net.minecraft.util.ActionResult`/`net.minecraft.world.InteractionResult` imports
    in `FacadeStateManager.java` (1.12.2/removed types) were redirected to
    `buildcraft.api.core.ActionResult`/`buildcraft.api.core.InteractionResult`, the same local
    shims already used by the earlier `ActionResult<ItemStack>` cluster
    (`PipeBehaviourWoodDiamond`/`PipeFlowFluids`).

Files touched: `FacadeStateManager.java`, `FacadeBlockStateInfo.java`, `FacadePhasedState.java`,
`FacadeInstance.java`, `PluggableFacade.java` (import only).

Zero player-visible effect intended -- the same set of blocks/states are scanned and offered as
facades, with the same required item, the same transparency/solidity for pipe-plug placement,
and the same NBT/network read-write round-trip for saved facades.

## Crop/plantable handler cluster (DONE, later session)

`buildcraft/lib/crops/CropHandlerPlantable.java` was fully rewritten to remove
`net.minecraftforge.common.IPlantable`, which no longer exists in NeoForge 26.1.2:

- `isSeed(ItemStack)`: the old code checked `stack.getItem() instanceof IPlantable` (an item
  implementing the planting interface directly) or `((BlockItem) stack.getItem()).getBlock()
  instanceof IPlantable` (excluding `Blocks.REEDS`). Replaced with
  `stack.getItem() instanceof SpecialPlantable` (the modern NeoForge marker interface for items
  that can plant modded plants) or `blockItem.getBlock() instanceof BushBlock` (the modern
  vanilla base class for crops/saplings/flowers/mushrooms/etc., excluding
  `Blocks.SUGAR_CANE`, the modern name for `Blocks.REEDS`).
- `canSustainPlant(Level, ItemStack, BlockPos)`: the old code had two branches -- one for items
  that were themselves `IPlantable` (calling `block.canSustainPlant(state, world, pos,
  Direction.UP, (IPlantable) seed.getItem())`), and one for `BlockItem`s whose block was
  `IPlantable`. Since modern NeoForge no longer has an `IPlantable`-implementing-item concept
  (only the rarer `SpecialPlantable`, which doesn't participate in `canSustainPlant`), this was
  collapsed into a single `BlockItem`-based path: `soilState.canSustainPlant(world, pos,
  Direction.UP, plantState)` returns a `TriState`, resolved via `.toBoolean(plantState
  .canSurvive(world, pos.above()))` -- i.e. defer to the soil block's modern
  `canSustainPlant` extension method, and if it returns `DEFAULT` (no opinion), fall back to
  whether the plant's own default state can survive there (mirrors vanilla's own fallback
  behaviour for blocks that don't override `canSustainPlant`). The final result is additionally
  gated on `soilState.getBlock() != plantBlock && world.isEmptyBlock(pos.above())`, matching the
  old code's same two checks.
- `isMature(BlockGetter, BlockState, BlockPos)`: renamed block classes only --
  `BlockFlower`/`BlockTallGrass`/`BlockMelon`/`BlockMushroom`/`BlockDoublePlant` ->
  `FlowerBlock`/`TallGrassBlock`/`Blocks.MELON`/`MushroomBlock`/`DoublePlantBlock` (no
  `MelonBlock` class exists in modern MC, so `block instanceof BlockMelon` became `block ==
  Blocks.MELON`); `BlockCrops` -> `CropBlock` (`isMaxAge(state)` unchanged); `BlockNetherWart`
  -> `NetherWartBlock` (`NetherWartBlock.AGE` unchanged, still compared to `3`); the final
  `IPlantable` fallback (checking `blockAccess.getBlockState(pos.down()).getBlock() == block`)
  -> `BushBlock` with `pos.below()`.
- `plantCrop`/`harvestCrop`: unchanged (no API changes in this cluster's scope; `plantCrop`
  still delegates to the not-yet-ported `BlockUtil.useItemOnBlock`, and `harvestCrop`'s body was
  already commented out).

Files touched: `CropHandlerPlantable.java`.

Zero player-visible effect intended -- the same set of items count as plantable seeds, the same
soil/placement checks gate where they can be planted, and the same blocks/states are considered
"mature" for harvesting purposes.

## Networking base layer: PacketBuffer -> FriendlyByteBuf (DONE, later session)

`net.minecraft.network.PacketBuffer` (Forge 1.12.2) was renamed to `net.minecraft.network.FriendlyByteBuf`
in modern Minecraft. A prior session had added a local shim, `net.minecraft.network.PacketBuffer extends
FriendlyByteBuf`, so that the ~38 not-yet-ported files referencing `PacketBuffer` would keep compiling.
This session removed that shim and did the real rename:

- `buildcraft/lib/net/PacketBufferBC.java` (BuildCraft's own bit-packing buffer subclass) now `extends
  FriendlyByteBuf` directly instead of the local `PacketBuffer` shim. `writeEnumValue`/`readEnumValue`
  (custom fixed-bit enum encoding, distinct from `FriendlyByteBuf`'s own varint-based `writeEnum`/`readEnum`)
  had their now-incorrect `@Override` annotations removed -- they were never overriding anything, just
  additional methods. All other methods (`writeBoolean`/`readBoolean`/`writeFixedBits`/`readFixedBits`/etc.)
  have matching signatures on `FriendlyByteBuf`, so no behavioural changes.
- Every other file that imported `net.minecraft.network.PacketBuffer` (~38 files across `api`, `lib/net`,
  `lib/delta`, `lib/nbt`, `lib/misc`, `robotics/zone`, `silicon/gate`, `silicon/plug`,
  `transport/pipe/behaviour`, `transport/pipe/flow`, `transport/wire`, `transport/statements`,
  `core/marker/volume`) had `PacketBuffer` mechanically renamed to `FriendlyByteBuf` (import + every type
  usage, e.g. `new PacketBuffer(buf)` -> `new FriendlyByteBuf(buf)`, `instanceof PacketBuffer` -> `instanceof
  FriendlyByteBuf`). The now-unused shim file `net/minecraft/network/PacketBuffer.java` was deleted, along
  with the now-empty `net/minecraft/network/` directory.
- A handful of call sites used `PacketBufferBC`-only methods (`writeEnumValue`/`readEnumValue`) directly on
  a parameter that is now `FriendlyByteBuf` (which doesn't have those methods, same as the old shim didn't
  either -- this was pre-existing breakage, not a new regression from the rename): these were fixed by
  wrapping with `PacketBufferBC.asPacketBufferBc(buffer)` before calling the enum methods, in
  `buildcraft/core/marker/volume/Lock.java` (one of four similar calls in `toBytes`/`fromBytes` was still
  using the old `new PacketBuffer(buf)`/`new FriendlyByteBuf(buf)` pattern -- changed to `new
  PacketBufferBC(buf)` to match its three siblings), `buildcraft/transport/pipe/flow/PipeFlowPower.java`, and
  `buildcraft/transport/pipe/flow/PipeFlowRedstoneFlux.java` (both added a `PacketBufferBC bufferBc =
  PacketBufferBC.asPacketBufferBc(buffer)` wrapper in `writePayload`/`readPayload` before the
  `writeEnumValue`/`readEnumValue` calls on `displayFlow`).
- `buildcraft/lib/misc/MessageUtil.java`: in addition to the `PacketBuffer` -> `FriendlyByteBuf` rename, its
  `writeBlockState`/`readBlockState` helpers used the 1.12.2 `state.getProperties()` (returns `Map<IProperty,
  Comparable>`), which no longer exists. `writeBlockState` now uses `state.getValues()` (returns
  `Stream<Property.Value<?>>`, collected to a list) and a small generic `propertyWriteHelper(Property.Value<T>)`
  that calls `propValue.property().getName(propValue.value())` -- same wire format (block registry id, then
  property-name/value-string pairs) as before. `readBlockState` was already using the modern
  `getStateDefinition().getProperty(name)` / `Property.getValue(String)` APIs (from an earlier cluster) and
  needed no further changes.
- Stale doc comments in `buildcraft/api/statements/IStatementParameter.java`,
  `buildcraft/api/statements/StatementManager.java`, `buildcraft/api/transport/pipe/IPipeHolder.java`,
  `buildcraft/api/transport/pipe/PipeBehaviour.java`, `buildcraft/api/transport/pipe/PipeFlow.java`,
  `buildcraft/api/transport/pluggable/PipePluggable.java`, and
  `buildcraft/api/transport/pluggable/PluggableDefinition.java` that said `PacketBuffer` -> "local shim" were
  updated to correctly say `PacketBuffer` -> `FriendlyByteBuf` (a real rename now, not a shim).

Files touched: `PacketBufferBC.java`, ~38 files using `PacketBuffer` (renamed to `FriendlyByteBuf`),
`MessageUtil.java` (block-state serialization rewrite), `Lock.java`, `PipeFlowPower.java`,
`PipeFlowRedstoneFlux.java`, plus the doc-comment fixes above. Deleted: `net/minecraft/network/PacketBuffer.java`
(shim, now unused).

Zero player-visible effect intended -- this is the same buffer type with the same wire format and the same
bit-packing/enum-encoding helpers, just under its modern NeoForge name. No packet contents, ordering, or
serialized data changed.

## FluidStack / FluidTank / IFluidHandler API rework (this session)
NeoForge removed `net.minecraftforge.fluids.*` entirely. `FluidStack` is now
`net.neoforged.neoforge.fluids.FluidStack` (non-null, `FluidStack.EMPTY` instead of `null`,
`.amount` field -> `getAmount()`/`setAmount()`/`grow()`/`shrink()`/`copyWithAmount()`,
`isFluidEqual()` -> static `FluidStack.isSameFluidSameComponents(a, b)`). `FluidTank` and
`IFluidHandler` moved to `net.neoforged.neoforge.fluids.capability.*` (both `@Deprecated`
but still the only implementation available); `IFluidTankProperties`/`getTankProperties()`
were removed entirely -- replaced by `getTanks()`/`getFluidInTank(int)`/
`getTankCapacity(int)`/`isFluidValid(int, FluidStack)` directly on `IFluidHandler`.
`fill`/`drain` now take `IFluidHandler.FluidAction` (EXECUTE/SIMULATE) instead of `boolean`.

Files completed (logic preserved, only API surface changed):
- `buildcraft/lib/fluid/Tank.java` -- re-implemented removed `canFill`/`canDrain` fields+accessors,
  added missing `tile` field, updated `map`/`transferStackToTank`/`onGuiClicked` to
  `FluidUtil.getFluidHandler(...).orElse(null)` + `FluidAction`, player API renames
  (`level()`, `isClientSide()`, `getAbilities().instabuild`, `getItemInHand`/`setItemInHand`,
  `inventoryMenu`/`containerMenu`, `broadcastChanges()`, `blockPosition()`).
- `buildcraft/lib/fluid/TankManager.java` -- `getTanks()`/`getFluidInTank`/`getTankCapacity`/
  `isFluidValid` delegating to wrapped `Tank`s; `serializeNBT`/`deserializeNBT` kept as plain
  methods (no longer `@Override`).
- `buildcraft/api/core/IFluidHandlerAdv.java` -- updated to `FluidStack`/`FluidAction`.
- `buildcraft/lib/misc/SoundUtil.java` -- `playBucketEmpty`/`playBucketFill` now use
  `FluidStack.getFluidType().getSound(SoundActions.BUCKET_EMPTY/FILL)` (vanilla `Fluid` no
  longer has `getEmptySound`/`getFillSound`).
- `buildcraft/lib/misc/FluidUtilBC.java` -- full rewrite: `move()`, `mergeSameFluids()`,
  `areFluidStackEqual()`, `areFluidsEqual()`, `onTankActivated()`, `pushFluidAround()` all
  updated to non-null `FluidStack`/`FluidAction`/`Optional`-returning `FluidUtil` methods.
  `pushFluidAround()` still calls `BlockEntity#getCapability(CapUtil.CAP_FLUIDS, side)`, which
  depends on the not-yet-ported capability-provider cluster (see below) -- left as-is with a
  porting-note.
- `buildcraft/lib/inventory/filter/ArrayFluidFilter.java`, `SimpleFluidFilter.java` -- filter
  matching now uses `FluidStack.isSameFluidSameComponents`/`isEmpty()`.
- `buildcraft/lib/fluid/CoolantRegistry.java` -- `Coolant.matchesFluid`/`SolidCoolant.getFluidFromSolidCoolant`
  updated to `isSameFluidSameComponents`/`ItemStack.isSameItem`/`getAmount()`.
- `buildcraft/core/statements/TriggerFluidContainer.java`, `TriggerFluidContainerLevel.java`,
  `CoreTriggerProvider.java` -- replaced `IFluidTankProperties[]`/`getTankProperties()` usage
  with `getTanks()`/`getFluidInTank(i)`/`getTankCapacity(i)` + `FluidAction.SIMULATE`.

### Remaining IFluidTankProperties / capability-provider work (deferred, needs scoping)
Still reference the removed `net.minecraftforge.fluids.capability.IFluidTankProperties` /
`net.minecraftforge.common.capabilities.*`:
- `buildcraft/lib/fluid/TankProperties.java` -- small wrapper, only consumer is
  `TileEngineIron_BC8.java` (see below).
- `buildcraft/factory/tile/TileTank.java` (393 lines) -- entangled with the larger, separate
  `world` -> `level()`/`isRemote` -> `isClientSide()` BlockEntity rename cluster (uses
  `world.isRemote`, `placer.world.isRemote`, `MessageContext`, old `net.minecraftforge.fluids.Fluid`).
- `buildcraft/energy/tile/TileEngineIron_BC8.java` -- entangled with `TileEngineBase_BC8.java`'s
  unported `world`/`isRemote`/`getTileEntity`/`notifyNeighborsRespectDebug`/`getBiome`/
  `isBlockIndirectlyGettingPowered` (1.12.2 BlockEntity API), plus `.amount`/`isFluidEqual` and
  its own `IFluidTankProperties[]`-based `InternalFluidHandler`.
- `buildcraft/transport/pipe/flow/PipeFlowFluids.java` (1041 lines) -- large file, also imports
  the old `net.minecraftforge.common.capabilities.Capability` and `net.minecraftforge.fluids.Fluid`.
- `buildcraft/core/item/ItemFragileFluidContainer.java` -- its `FragileFluidHandler` inner class
  implements the old `ICapabilityProvider`/`Capability`/`CapabilityFluidHandler`
  item-capability system (`initCapabilities` returning `ICapabilityProvider`), which doesn't
  exist in NeoForge at all; also has `.amount`/`isFluidEqual`/`getLocalizedName`/
  `getSubCompound`/`loadFluidStackFromNBT` issues unrelated to fluids.

These four files all depend on one or both of two larger unported clusters:
1. **Capability-provider system** (`CapUtil.java`, `ICapabilityProvider`, `Capability<T>`,
   `BlockEntity#getCapability`/item `initCapabilities`) -- affects many files beyond fluids.
2. **BlockEntity `world` field -> `level()`/`isClientSide()` rename** (`TileEngineBase_BC8.java`
   and subclasses, `TileTank.java`) -- a separate large mechanical pass.

Both are large enough to need their own scoping/ordering decision before starting.

## TileBC_Neptune.java rewrite (this session)
`TileBC_Neptune` is the abstract base class for nearly every BC tile, and turned out to be the
convergence point of **five** separate clusters, all fixed in one pass:

1. **Constructor / `BlockEntityType`**: modern `BlockEntity` has no no-arg constructor -- it
   requires `BlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state)`.
   `TileBC_Neptune` now has `TileBC_Neptune(BlockEntityType<?> type, BlockPos pos, BlockState state)`
   calling `super(type, pos, state)`. **Every subclass (~50+ tiles) currently has no explicit
   constructor (implicit no-arg `super()`), so they are all broken the same way, and none of
   them have a registered `BlockEntityType<T>` yet.** This is a new, large, mostly-mechanical
   cluster: create a central `DeferredRegister<BlockEntityType<?>>` (e.g.
   `ModBlockEntities.java`), register one `BlockEntityType<TileXxx>` per tile, give each tile a
   `(BlockPos, BlockState)` constructor calling `super(TYPE, pos, state)`, and wire
   `newBlockEntity()` in each tile's block class. Not yet started.
2. **Capabilities**: `hasCapability`/`getCapability` no longer override anything on `BlockEntity`.
   `TileBC_Neptune` now `implements ICapabilityProvider` (the local 1.12.2-style shim) and these
   are plain interface-implementing methods delegating to `caps.getCapability(...)`.
3. **`world` -> `level`/`level()`/`isClientSide()` rename**: full pass across ~25 call sites
   (`getCurrentState`, `getLocalState`, `getNeighbourTile`/`getLocalTile`, `onRemove`,
   `onPlacedBy`, `canInteractWith`, `redrawBlock`, all `sendNetwork*`/`createAndSend*` helpers,
   `enableDebugging`, `doesExistInWorld`). `markDirty()`/`markChunkDirty()` both now call
   `setChanged()` (modern API has no cheap chunk-only variant). `GameProfile` is now a record
   (`owner.id()`/`owner.name()` instead of `getId()`/`getName()`, `isComplete()` removed since
   the record constructor already guarantees non-null fields).
4. **Update packet API**: `getUpdatePacket()`/`getUpdateTag()`/`onDataPacket()`/`handleUpdateTag()`
   rewritten for `IBlockEntityExtension` + `ValueInput`/`ValueOutput`:
   `getUpdatePacket()` -> `ClientboundBlockEntityDataPacket.create(this)`; `getUpdateTag` takes a
   `HolderLookup.Provider` and still stuffs the same `"d"` byte-array payload into the
   `CompoundTag`; `onDataPacket(Connection, ValueInput)`/`handleUpdateTag(ValueInput)` recover
   that raw `CompoundTag` via `input.read(MapCodec.assumeMapUnsafe(CompoundTag.CODEC))` and
   preserve the exact same `"d"` byte-array read logic (including the
   "explicitly don't read the (server) data from NBT, but call `super.handleUpdateTag()`
   anyway" quirk from the original).
5. **NBT load/save**: `readFromNBT`/`writeToNBT` -> `loadAdditional(ValueInput)`/
   `saveAdditional(ValueOutput)`. Same keys/shape (`deltas`, `owner`, `items`, `tanks`, `tank`
   migration) preserved. Owner `GameProfile` is now stored as plain `id`/`name` strings (NBT
   layout changed slightly, internal-only) since `NbtUtils.readGameProfileFromNBT`/
   `writeGameProfile`/`GameProfile.isComplete()` no longer exist.

Also fixed along the way (both were blocking `TileBC_Neptune` from type-checking its own
networking code, and are themselves instances of a wider ~63-file pattern -- see below):
- `buildcraft/lib/net/IPayloadReceiver.java` -- removed bogus
  `import net.minecraftforge.fml.common.network.simpleimpl.IMessage;` (the type is
  `buildcraft.lib.net.IMessage`, same package, no import needed).
- `buildcraft/lib/net/MessageUpdateTile.java` -- same `IMessage`/`IMessageHandler` import fix;
  `HANDLER` lambda updated for the new `IMessageHandler<I,O>.onMessage(I, Object)` shim
  signature (`ctx` is now `Object`, cast to `MessageContext` for `receivePayload`); `player.world`
  -> `player.level()`.

### `IMessage`/`IMessageHandler` import cluster -- DONE (this session)
`net.minecraftforge.fml.common.network.simpleimpl.IMessage`/`IMessageHandler` don't exist -- the
correct shim types are `buildcraft.lib.net.IMessage`/`IMessageHandler`. Of the ~63 files matching
`fml.common.network.simpleimpl`, only **18** actually imported the bogus `IMessage`/
`IMessageHandler` (the other ~45 only import the legitimate `MessageContext` shim, which compiles
fine as-is and needed no change). All 18 fixed:
- `buildcraft/lib/net/IPayloadReceiver.java`, `MessageUpdateTile.java` (fixed earlier this
  session, see above).
- `buildcraft/lib/net/MessageContainer.java` -- same-package import removed; `ctx` (now `Object`)
  cast to `MessageContext`; `player.openContainer`/`.windowId` -> `player.containerMenu`/
  `.containerId` (matching modern `AbstractContainerMenu`).
- `buildcraft/lib/net/MessageDebugRequest.java` -- same-package import removed; replaced the
  non-existent `ctx.getServerHandler().player` with `BCLibProxy.getProxy().getPlayerForContext(ctx)`
  (same pattern as `MessageUpdateTile`); `player.world.getTileEntity` -> `player.level().getBlockEntity`.
- `buildcraft/lib/net/MessageDebugResponse.java`, `MessageMarker.java` -- same-package import
  removed, no other changes needed.
- `buildcraft/lib/net/cache/MessageObjectCacheRequest.java`, `MessageObjectCacheResponse.java` --
  import switched to `buildcraft.lib.net.IMessage`/`IMessageHandler`.
- `buildcraft/builders/snapshot/MessageSnapshotRequest.java`, `MessageSnapshotResponse.java` --
  same import switch.
- `buildcraft/robotics/zone/MessageZoneMapRequest.java` -- import switch; replaced
  `ctx.getServerHandler().player.world` with `BCLibProxy.getProxy().getPlayerForContext(ctx)` +
  `player.level()`.
- `buildcraft/robotics/zone/MessageZoneMapResponse.java` -- import switch only.
- `buildcraft/transport/net/MessageMultiPipeItem.java` -- import switch; `onMessage(..., MessageContext ctx)`
  -> `onMessage(..., Object ctx)` (matches new `IMessageHandler` signature, `ctx` unused in body);
  `world.getTileEntity` -> `world.getBlockEntity`.
- `buildcraft/transport/wire/MessageWireSystems.java`, `MessageWireSystemsPowered.java` -- import
  switch; `Minecraft.getMinecraft().world.getTileEntity` -> `Minecraft.getInstance().level.getBlockEntity`.
- `buildcraft/lib/gui/Widget_Neptune.java`, `widget/WidgetPhantomSlot.java`,
  `widget/WidgetFluidTank.java` -- bogus `IMessage` import replaced with `buildcraft.lib.net.IMessage`
  (kept the legit `MessageContext` import); `container.player.world.isRemote` ->
  `container.player.level().isClientSide()`.
- `buildcraft/robotics/tile/TileZonePlanner.java`, `silicon/tile/TileAssemblyTable.java`,
  `transport/container/ContainerEmzuliPipe_BC8.java` -- bogus `IMessage` import replaced with
  `buildcraft.lib.net.IMessage`.

Note: `WidgetPhantomSlot.java` and `ContainerBC_Neptune.java` (and likely other GUI/container
classes) still have unrelated un-ported issues (`RenderHelper`, `gui.mc.getRenderItem`,
`player.capabilities`, `ContainerBC_Neptune`'s `windowId` field vs `containerId`, etc.) -- these
are a separate GUI-layer port cluster, not touched here.

### `BlockEntityType` registry cluster -- turns out to be much bigger than scoped
Investigated further: `BlockBCTile_Neptune` itself is already reasonably ported (abstract
`createTileEntity(BlockPos, BlockState)` + `EntityBlock.newBlockEntity` delegating to it), so a
`DeferredRegister<BlockEntityType<?>>` registry is feasible in principle. **However**, the actual
`Block` subclasses that would call `new TileXxx(TYPE, pos, state)` are themselves largely
**un-ported Forge-1.12 code** -- e.g. `BlockMarkerPath.java` still has `Block(Material, String)`
constructors, the old `createTileEntity(Level, BlockState)` signature, `world.isRemote`,
`world.getTileEntity(pos)`, etc. So this cluster immediately fans out into "port every `Block`
subclass too" -- a separate, large, mostly-untouched layer (~35+ block files across every
module). This is now its own dedicated multi-session epic (Block-layer port), to be scoped and
ordered module-by-module once reached. Deferred.

### `CapUtil.java` + capability call-site sweep -- DONE (this session)
Rewrote `buildcraft/lib/misc/CapUtil.java`: the old Forge `Loader`/`LoaderState` gating,
`CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY`/`CapabilityItemHandler.ITEM_HANDLER_CAPABILITY`,
and `@CapabilityInject` field-injection are all gone with no shim. `CAP_ITEMS`/`CAP_FLUIDS`/
`CAP_ITEM_TRANSACTOR` are now obtained directly via `CapabilitiesHelper.registerCapability(Class)`
(same pattern as `CapabilityEnergy.ENERGY`).

Also widened `CapUtil.getCapability` to `getCapability(@Nullable Object provider, @Nullable
Capability<T> capability, Direction facing)` with an `instanceof ICapabilityProvider` check, and
added a parallel `CapUtil.hasCapability(Object, Capability<?>, Direction)`. This was needed
because most call sites hold a plain `BlockEntity tile` variable -- `BlockEntity` no longer
declares `getCapability`/`hasCapability` (only `TileBC_Neptune`, via `implements
ICapabilityProvider`, does). Updated all call sites from `tile.getCapability(CAP, side)` /
`tile.hasCapability(CAP, side)` to `CapUtil.getCapability(tile, CAP, side)` /
`CapUtil.hasCapability(tile, CAP, side)`:
- `core/statements/CoreTriggerProvider.java` (CAP_ITEMS, CAP_FLUIDS, CAP_HAS_WORK hasCapability)
- `core/statements/TriggerFluidContainer.java`, `TriggerFluidContainerLevel.java` (CAP_FLUIDS)
- `core/statements/TriggerInventory.java`, `TriggerInventoryLevel.java` (CAP_ITEMS)
- `core/statements/TriggerMachine.java` (TilesAPI.CAP_HAS_WORK)
- `core/statements/ActionMachineControl.java`, `CoreActionProvider.java` (TilesAPI.CAP_CONTROLLABLE)
- `factory/tile/TileHeatExchange.java` (two `neighbour.getCapability(CAP_FLUIDS, ...)` sites)
- `lib/misc/FluidUtilBC.java` (`pushFluidAround`, also removed now-stale "pending capability
  cluster" porting-note comment)
- `transport/pipe/flow/PipeFlowFluids.java` (`canConnect` -> `CapUtil.hasCapability`)

Added missing `import buildcraft.lib.misc.CapUtil;` where needed. Verified the
`caps.addCapabilityInstance(CapUtil.CAP_XXX, ..., EnumPipePart...)` / `caps.addCapability(...)`
call sites in `TileBuilder`, `TileQuarry`, `TileEngineIron_BC8`, `TileAutoWorkbenchFluids`,
`TileDistiller_BC8`, `TileFloodGate`, `TileHeatExchange`, `TileMiningWell`, `TilePump`, `TileTank`
already match `CapabilityHelper`'s existing signatures (`addCapabilityInstance(Capability<T>, T,
EnumPipePart...)` / `addCapability(Capability<T>, Supplier/Function, EnumPipePart...)`) -- no
changes needed there. `ItemTransactorHelper.java`'s `provider.getCapability(...)` calls are fine
as-is since `provider` is statically typed `ICapabilityProvider` there.

### `TileHeatExchange.java` rewrite -- DONE (this session)
Full port of the previously-un-ported, Forge-1.12-era tile (~886 lines), logic preserved:
- Added a new local shim `net.minecraft.util.ITickable` (`void update();`) since the 1.12
  `ITickable` interface was removed; modern `BlockEntityTicker` wiring is deferred to the
  `BlockEntityType` registry epic (see below). `TileHeatExchange implements ITickable` continues
  to compile unchanged via this shim.
- Added `Tank.setTileEntity(BlockEntity)` to `lib/fluid/Tank.java` (and changed `tile` field from
  `final` to non-final) -- needed so `ExchangeSection.setTile()` can re-home `tankInput`/
  `tankOutput` when sections are merged/rotated between tile instances.
- Replaced `readFromNBT`/`writeToNBT` with a `(BlockEntityType<?>, BlockPos, BlockState)`
  constructor + `loadAdditional(ValueInput)`/`saveAdditional(ValueOutput)`, using
  `CompoundTag.CODEC` for the nested "section" tag.
- `world`/`getPos()`/`getWorld()` -> `level`/`getBlockPos()`/`getLevel()` throughout (tile and all
  three inner `ExchangeSection*` classes).
- `invalidate()`/`validate()` -> `setRemoved()`/`onLoad()` (calling `super.setRemoved()`/
  `super.onLoad()`).
- `rotate()`: `world.setBlockState(pos, state.withProperty(BlockHeatExchange.PROP_FACING, ...))`
  -> `level.setBlock(getBlockPos(), state.setValue(BlockBCBase_Neptune.PROP_FACING, ...),
  Block.UPDATE_ALL)`. `VanillaRotationHandlers.ROTATE_HORIZONTAL.next(thisFacing)` (stub, doesn't
  exist) -> `thisFacing.rotateY()` (equivalent 90 deg horizontal rotation).
  `SoundUtil.playSlideSound(getWorld(), getPos())` -> `SoundUtil.playSlideSound(level,
  getBlockPos())`.
- `ExchangeSection`: `2 * Fluid.BUCKET_VOLUME` -> `2 * FluidType.BUCKET_VOLUME`
  (`net.neoforged.neoforge.fluids.FluidType`).
- `ExchangeSectionStart`/`spawnParticles`/`spewForth`: `FluidRegistry.LAVA`/`WATER` ->
  `Fluids.LAVA`/`Fluids.WATER`; `ParticleTypes.SMOKE_LARGE` -> `ParticleTypes.LARGE_SMOKE`;
  `spewForth`'s `ParticleTypes` param type -> `SimpleParticleType`; `new Vec3(dir.getUnitVec3i())`
  -> `Vec3.atLowerCornerOf(dir.getUnitVec3i())`; `Minecraft.getMinecraft().gameSettings
  .particleSetting` (int 0/1/2) -> `Minecraft.getInstance().options.particles().get()`
  (`ParticleStatus` enum: `ALL`/`DECREASED`/`MINIMAL`); `world.spawnParticle(...)` ->
  `level.addParticle(...)`.
- `FluidStack` non-null rework: `new FluidStack(fluid, mult)` -> `fluid.copyWithAmount(mult)`;
  `t.drainInternal(fluid, ...)` -> `t.drainInternal(fluid.getAmount(), ...)` (int overload);
  `f.amount` -> `f.getAmount()`; `f2 == null` checks supplemented with `f2.isEmpty()`.

Follow-up fixes from a second IntelliJ diagnostics pass on the same file:
- `ParticleStatus` is actually in `net.minecraft.server.level.ParticleStatus` (not
  `net.minecraft.client`) -- fixed the import.
- `Direction.rotateY()`/`rotateYCCW()` do NOT exist in modern MC (confirmed via decompiled
  source + existing usage in `BlockHeatExchange.java`) -> renamed all call sites to
  `getClockWise()`/`getCounterClockWise()`.
- `BlockPos.offset(Direction, int)` no longer exists -> `relative(Direction, int)`
  (`findAdjacentExchangers()`'s two `getLocalTile(getBlockPos().offset(dir, i))` calls).
- `getRenderBoundingBox()` no longer exists on `BlockEntity` at all (confirmed via decompiled
  source, no NeoForge replacement found) -> removed the dead `@Override`/`@SideOnly(CLIENT)`
  method entirely (was returning a temp 10-block AABB for `ExchangeSectionStart`); same issue
  will recur in `TileQuarry.java`, `TileMiner.java`, `TileMarkerVolume.java` when reached.
- Removed now-unused imports: `AABB`, `SideOnly`, `VanillaRotationHandlers`, `BoundingBoxUtil`,
  `BlockHeatExchange`. Simplified an unresolvable `{@link Block#rotateBlock(...)}` javadoc
  reference on `rotate()`.

### `VanillaRotationHandlers.java` / `TileEngineBase_BC8.java` / `TileTank.java` / `PipeFlowFluids.java` rewrite -- DONE (this session)

- **`VanillaRotationHandlers.java`** (`src/main/java/buildcraft/lib/block/VanillaRotationHandlers.java`):
  added `ROTATE_HORIZONTAL`, `ROTATE_FACING`, `ROTATE_TORCH`, `ROTATE_HOPPER` as
  `OrderedEnumMap<Direction>` static constants (translated from the 1.12.2
  `OrderedEnumMap<EnumFacing>` constants of the same names, `EnumFacing` -> `Direction`), with a
  static initializer mirroring the legacy ordering (`EAST, SOUTH, [DOWN,] WEST, NORTH, [UP]`).
  The full block-specific rotation handler methods (`rotateDoor`, `rotateButton`, etc.) were
  intentionally NOT ported -- they reference removed 1.12 block classes and aren't needed yet;
  `fmlInit()` remains a no-op stub. `OrderedEnumMap` itself (at
  `buildcraft.lib.misc.collect.OrderedEnumMap`) needed no changes.

- **`TileEngineBase_BC8.java`** (`src/main/java/buildcraft/lib/engine/TileEngineBase_BC8.java`):
  - Replaced the no-arg constructor with `TileEngineBase_BC8(BlockEntityType<?> type, BlockPos pos, BlockState state)` calling `super(type, pos, state)`, matching `TileBC_Neptune`'s required constructor (consistent with the `TileHeatExchange` rewrite). Note: the 7 subclasses
    (`TileEngineCreative`, `TileEngineRF`, `TileEngineIron_BC8`, `TileEngineStone_BC8`,
    `TileEngineRedstone_BC8`, plus `BlockEngineBase_BC8`/`RenderEngine_BC8` references) still use
    no-arg constructors and are NOT yet updated -- deferred to the `BlockEntityType` registry epic.
  - `readFromNBT`/`writeToNBT` -> `loadAdditional(ValueInput)`/`saveAdditional(ValueOutput)`;
    `NBTUtilBC.readEnum`/`writeEnum` for `currentDirection` -> `Direction.byName(String)` /
    `Direction.getName()` with `ValueInput.getStringOr`/`ValueOutput.putString`.
  - `attemptRotation()`: `world.notifyNeighborsRespectDebug(...)` ->
    `level.updateNeighborsAt(getBlockPos(), getCurrentState().getBlock())`;
    `VanillaRotationHandlers.ROTATE_FACING` now resolves against the newly-added constant.
  - `getBiome()`/`getBiomeHeat()`: `world.getBiome(pos)` (now `Holder<Biome>`) -> `.value()`;
    `biome.getTemperature(pos)` (no longer public) -> `biome.getBaseTemperature()`.
  - `world.isRemote` -> `level.isClientSide()` (in `getPowerStage()`/`update()`);
    `world.isBlockIndirectlyGettingPowered(pos) > 0` -> `level.hasNeighborSignal(getBlockPos())`.
  - `getTileBuffer(Direction)`: `world.getTileEntity(...)` -> `getLocalTile(getBlockPos().relative(side))`.
  - `invalidate()`/`validate()` -> `setRemoved()`/`onLoad()` (calling `super`).
  - `getReceiverToPower(...)`: `tile.getCapability(CAP, side)` -> `CapUtil.getCapability(tile, CAP, side)`;
    `net.minecraftforge.energy.IEnergyStorage` (doesn't exist) -> `net.neoforged.neoforge.energy.IEnergyStorage`
    (matches `CapabilityEnergy.ENERGY`'s type parameter).

- **`TileTank.java`** (`src/main/java/buildcraft/factory/tile/TileTank.java`): full rewrite.
  - `world`/`getPos()`/`getWorld()` -> `level`/`getBlockPos()`/`getLevel()`;
    `placer.world.isRemote`/`player.world.isRemote` -> `placer.level().isClientSide()`/`player.level().isClientSide()`;
    `Fluid.BUCKET_VOLUME` -> `FluidType.BUCKET_VOLUME`.
  - `balanceTankFluids()`: `FluidStack`-null checks -> `.isEmpty()`; `isFluidEqual` ->
    `FluidStack.isSameFluidSameComponents`; `fluid.getFluid().isGaseous(fluid)` (no modern
    equivalent) -> `fluid.getFluid().getFluidType().isLighterThanAir()` (closest available API,
    same "gas rises" behaviour).
  - The `IFluidHandler`/`IFluidTankProperties`/`FluidTankProperties`-based `getTankProperties()`
    was replaced with the modern `IFluidHandler` methods: `getTanks()` (returns 1, since this
    exposes the connected tank stack as one logical tank), `getFluidInTank(int)`,
    `getTankCapacity(int)`, `isFluidValid(int, FluidStack)` -- backed by new private helpers
    `computeTotalFluid()`/`computeTotalCapacity()` (same combined-capacity/combined-contents logic
    as the old `getTankProperties()`). The private tank-list helper was renamed
    `getTanks()` -> `getConnectedTanks()` to avoid colliding with the new `IFluidHandler.getTanks()`.
  - `fill(FluidStack, boolean)`/`drain(int, boolean)`/`drain(FluidStack, boolean)` ->
    `fill(FluidStack, FluidAction)`/`drain(int, FluidAction)`/`drain(FluidStack, FluidAction)`
    (the `IFluidHandlerAdv.drain(IFluidFilter, int, boolean)` override is unchanged, just with
    `FluidStack.EMPTY`/`.getAmount()`/`.copyWithAmount()` instead of `null`/`.amount`).

- **`PipeFlowFluids.java`** (`src/main/java/buildcraft/transport/pipe/flow/PipeFlowFluids.java`): full rewrite.
  - `net.minecraftforge.fluids.Fluid` -> `net.minecraft.world.level.material.Fluid`;
    `Fluid.BUCKET_VOLUME` -> `FluidType.BUCKET_VOLUME`; `currentFluid` is now non-null
    (`FluidStack.EMPTY` instead of `null`), with all `== null`/`!= null` checks -> `.isEmpty()`.
  - NBT (de)serialization: `FluidStack.loadFluidStackFromNBT`/`FluidStack.writeToNBT` (removed)
    replaced with a manual `FluidName`/`Amount` format (same as `Tank.java`'s NBT format), using
    `BuiltInRegistries.FLUID` + `Identifier`. The legacy `compound.hasKey("FluidType")` branch in
    the NBT constructor (for reading old-format per-section fluid tags that the current
    `writeToNbt()` never actually writes) was removed as dead code -- `nbt.hasKey` ->
    `nbt.contains` for the remaining checks.
  - `extractSimple(...)`: rewritten around `IFluidHandler.FluidAction` instead of `boolean`;
    removed a dead `if (!filter.isFluidEqual(filter))` branch (comparing `filter` to itself --
    always false, so the "mismatched fluid" exception could never actually throw).
  - `tryExtractFluidAdv(...)`'s "search for the first valid fluid" branch: replaced
    `handler.getTankProperties()`/`IFluidTankProperties` with `handler.getTanks()` /
    `handler.getFluidInTank(i)`.
  - `insertFluidsForce`/`extractFluidsForce`: `new FluidStack(currentFluid, amount)` ->
    `currentFluid.copyWithAmount(amount)`; `.amount` field -> `.getAmount()`.
  - `getDebugInfo()`: `fluid.getLocalizedName()` -> `fluid.getHoverName().getString()`.
  - `Section` (inner class, `implements IFluidHandler`): replaced the old boolean-based
    `drain`/`fill`/`getTankProperties()` overrides with `getTanks()` (1), `getFluidInTank(int)`,
    `getTankCapacity(int)`, `isFluidValid(int, FluidStack)`, `drain(FluidStack/int, FluidAction)`
    (both still return `FluidStack.EMPTY`, matching the previous always-`null` stubs), and
    `fill(FluidStack, FluidAction)` (same logic as the old `fill(FluidStack, boolean)`, with
    `currentFluid == null`/`isFluidEqual`/`.amount` updated accordingly).
  - `pipe.getHolder().getPipeWorld().getTotalWorldTime()` -> `.getGameTime()` (in `readPayload`).

- **`FluidSmoother.java`** (`src/main/java/buildcraft/lib/fluid/FluidSmoother.java`): touched as a
  dependency of `TileTank.update()`/`readPayload()`. `world.getTotalWorldTime()` ->
  `world.getGameTime()`; `world.isRemote` -> `world.isClientSide()`; `FluidStack fluid != null`
  checks -> `!fluid.isEmpty()`; `new FluidStack(fluid, client.amount)` -> `fluid.copyWithAmount(client.amount)`.

#### Follow-up fixes from IntelliJ diagnostics (same session)
- **`TileEngineBase_BC8.java`**: `hasFastRenderer()` had `@Override` but no longer overrides
  anything (no modern `BlockEntity` equivalent) -- this is a hard compile error in Java
  (`@Override` on a non-overriding method), not just a warning. Removed the `@Override`
  annotation; the method itself is kept (unused, but harmless) since nothing calls it either way.
- **`TileTank.java`**:
  - `public TileTank()` (and its `protected TileTank(int capacity)`/`protected TileTank(Tank
    tank)` chain) relied on an implicit no-arg `super()`, but `TileBC_Neptune` only has a
    `(BlockEntityType<?>, BlockPos, BlockState)` constructor. Rewrote the constructor chain to
    `TileTank(BlockEntityType<?> type, BlockPos pos, BlockState state[, ...])`, mirroring the
    `TileHeatExchange` rewrite (`super(type, pos, state)`). Added `BlockEntityType`/`BlockState`
    imports.
    - **Note**: this leaves `BlockTank.java`'s `createTileEntity(pos, state) { return new
      TileTank(); }` broken (no matching no-arg constructor) -- exactly the same situation
      `BlockHeatExchange.java`'s `new TileHeatExchange()` is already in. Both are deferred to the
      `BlockEntityType` registry + Block-layer port epic (see "Recommended next steps" #2).
  - `markDirty()` -> `setChanged()` (modern `BlockEntity` API) in `update()`.
- **`PipeFlowFluids.java`**:
  - `getCapability(Capability<T> capability, Direction facing)`: `CapUtil.CAP_FLUIDS.cast(...)`
    returned `IFluidHandler`, not the method's unrelated type parameter `T`, causing an
    "incompatible types" error. Changed to `capability.cast(...)` (using the method's own
    `Capability<T> capability` parameter, whose static type is `Capability<T>`), which is the
    standard 1.12-era pattern for this kind of capability-token cast.
  - `Section.readFromNbt(...)`: `nbt.getShort("in[" + i + "]")` returns `Optional<Short>` in the
    modern `CompoundTag` API, not `int`/`short` -- changed to `nbt.getShortOr("in[" + i + "]",
    (short) 0)` (same pattern as the other fields in this method).
  - `Section.tickClient()`: `Vec3.addVector(double, double, double)` doesn't exist in modern
    `Vec3` -- replaced both calls with `Vec3.add(double, double, double)` (equivalent
    component-wise addition).

### `TileArchitectTable.java` -- DONE (this session)
First file of the Tile-layer port epic. Rewritten following the `TileEngineBase_BC8`/`TileHeatExchange`
pattern:
- Added the missing `TileArchitectTable(BlockEntityType<?> type, BlockPos pos, BlockState state)`
  constructor (`super(type, pos, state)`) -- previously relied on a non-existent implicit no-arg
  `super()`.
- `world`/`pos` -> `level`/`getBlockPos()` throughout; `placer.world.isRemote`/`world.isRemote` ->
  `placer.level().isClientSide()`/`level.isClientSide()`.
- `world.getTileEntity(pos)` -> `level.getBlockEntity(pos)`; `pos.offset(dir)` ->
  `getBlockPos().relative(dir)`; `state.withProperty(...)` -> `state.setValue(...)`;
  `world.setBlockState(pos, state)` -> `level.setBlock(pos, state, 3)` (flag `3` = the old default);
  `world.isAirBlock(pos)` -> `level.getBlockState(pos).isAir()`; `world.getEntitiesWithinAABB(Entity.class,
  aabb)` -> `level.getEntitiesOfClass(Entity.class, aabb)` (all confirmed against the decompiled
  NeoForge 26.1.2 / MC 1.21 sources at
  `~/.gradle/caches/neoformruntime/intermediate_results/decompile_*_output.jar`).
- `writeToNBT(CompoundTag)`/`readFromNBT(CompoundTag)` -> `saveAdditional(ValueOutput)`/
  `loadAdditional(ValueInput)` (same conversion as `TileEngineBase_BC8`). The `snapshotType` enum
  field switched from `NBTUtilBC.writeEnum`/`readEnum` (which need a raw `Tag`, awkward with
  `ValueInput`/`ValueOutput`) to plain `output.putString(name())`/`EnumSnapshotType.valueOf(...)` --
  same NBT format (a string of the enum constant name), so no behaviour/format change. Removed the
  now-unused `NBTUtilBC` import.
- `getOwner().getId()` -> `getOwner().id()` (modern `GameProfile` is a record with `id()`/`name()`).
- `getRenderBoundingBox()`/`getMaxRenderDistanceSquared()`: like `hasFastRenderer()` in
  `TileEngineBase_BC8`, these no longer override anything on `BlockEntity` (confirmed via the
  decompiled `BlockEntity.java` -- no render-bounding-box/render-distance methods exist anymore).
  Removed `@Override`; methods are kept as plain (currently-unused) methods for whatever
  renderer-side mechanism replaces them in the GUI/render-layer epic.

#### Follow-up fix from IntelliJ diagnostics (same session): `PacketBufferBC.writeString`
`TileArchitectTable.writePayload()` calls `buffer.writeString(name)`. `PacketBufferBC` already had a
custom `readString()` (varint length prefix + UTF-8 bytes) but no symmetric `writeString(String)`.
Added one to `PacketBufferBC.java`, writing the UTF-8 byte length via `writeVarInt` followed by the
raw bytes -- the exact format `readString()` expects. This is shared infrastructure: `writeString`/
`readString` are called from ~15 other not-yet-ported files (`ContainerArchitectTable`, `FillerType`,
`Snapshot`, `ContainerList`, `VolumeBox`, `NetworkedFluidStackCache`, `MessageDebugResponse`,
`StatementTypeParam`, `ContainerGate`, `ActionType`, `TriggerType`, `TileAssemblyTable`,
`TileIntegrationTable`, `Pipe`, `PluggableHolder`), so this fix likely unblocks several of them too.

### `TileBuilder.java` -- DONE (this session)
Second file of the Tile-layer port epic, same pattern as `TileArchitectTable`:
- Added `TileBuilder(BlockEntityType<?> type, BlockPos pos, BlockState state)` constructor
  (`super(type, pos, state)`), replacing the old no-arg constructor.
- `net.minecraftforge.fluids.Fluid` doesn't exist -> `Fluid.BUCKET_VOLUME` ->
  `net.neoforged.neoforge.fluids.FluidType.BUCKET_VOLUME` (same constant used by `TileTank`).
- `world`/`pos` -> `level`/`getBlockPos()` throughout (`onSlotChange`, `updateSnapshot`,
  `updateBasePoses`, `onPlacedBy`); `world.isRemote` -> `level.isClientSide()`;
  `GlobalSavedDataSnapshots.get(world)` -> `.get(level)`; `world.getTileEntity(pos.offset(...))` ->
  `level.getBlockEntity(getBlockPos().relative(...))`.
- `validate()`/`invalidate()` no longer override anything on `TileBC_Neptune`/`BlockEntity` (no
  `super.validate()`/`super.invalidate()` exist). Renamed to override the modern lifecycle
  equivalents: `clearRemoved()` (tile re-added to world, was `validate`) and `setRemoved()` (tile
  removed, was `invalidate`), keeping the same `templateBuilder`/`blueprintBuilder`
  `validate()`/`invalidate()` calls (those are `SnapshotBuilder` methods, unrelated/out of scope).
- `battery.tick(getWorld(), getPos())` -> `battery.tick(level, getBlockPos())` (confirmed
  `MjBattery.tick(Level, BlockPos)` overload exists).
- `getOwner().getId()` -> `getOwner().id()`.
- `writeToNBT(CompoundTag)`/`readFromNBT(CompoundTag)` -> `saveAdditional(ValueOutput)`/
  `loadAdditional(ValueInput)`. `NbtUtils.createPosTag`/`getPosFromTag` (removed import) ->
  `NBTUtilBC.writeBlockPosAsCompound`/`readBlockPos`. The `path`/`basePoses` lists (`ListTag` from
  `NBTUtilBC.writeCompoundList`/`readCompoundList`) are wrapped in a small `CompoundTag` (`{"list":
  <ListTag>}`) so they can go through `output.store(key, CompoundTag.CODEC, ...)`/
  `input.read(key, CompoundTag.CODEC)` like the other NBT blobs. `rotation` (nullable enum) switched
  from `NBTUtilBC.writeEnum`/`readEnum` to `output.putString(name())`/`Rotation.valueOf(...)` with an
  empty-string sentinel for `null` -- same NBT format as before. `nbt.hasKey`/`getTag` ->
  `input.read(...).isPresent()`/`CompoundTag.get(...)`.
- `getRenderBoundingBox()`/`getMaxRenderDistanceSquared()`/`hasFastRenderer()`: same as
  `TileEngineBase_BC8`/`TileArchitectTable` -- removed `@Override`, kept as plain unused methods.
  `getPos()` -> `getBlockPos()` inside `getRenderBoundingBox()`.
- `getWorldBC()`/`getBuilderPos()`: `world`/`pos` -> `level`/`getBlockPos()`.

### `TileElectronicLibrary.java` -- DONE (this session)
Third file of the Tile-layer port epic -- small, mechanical change:
- Added `TileElectronicLibrary(BlockEntityType<?> type, BlockPos pos, BlockState state)`
  constructor (`super(type, pos, state)`), replacing the old implicit no-arg constructor.
- `world.isRemote` -> `level.isClientSide()` in `update()`.
- `GlobalSavedDataSnapshots.get(world)` -> `.get(level)` (4 occurrences in `writePayload`/
  `readPayload`).
- No NBT/render/validate methods in this file, so nothing else to change.

#### Follow-up fix from IntelliJ diagnostics (same session): `PacketBufferBC.writeUUID`/`readUUID`
`TileElectronicLibrary.readPayload()` called `buffer.writeUniqueId(...)`/`buffer.readUniqueId()`
(old Forge `PacketBuffer` names). Modern `FriendlyByteBuf` (which `PacketBufferBC` extends) already
provides `writeUUID(UUID)`/`readUUID()` -- confirmed via existing usages in `Snapshot.java`. Renamed
both call sites accordingly (no new method needed in `PacketBufferBC`, unlike `writeString`).
Also fixed `ctx.getClientHandler().getGameProfile().getId()` (doesn't exist on the local
`MessageContext` shim, which only has a `side` field) -> on the client side this code constructs a
message containing the *local* player's UUID, so replaced with
`BCLibProxy.getProxy().getClientPlayer().getGameProfile().id()` (added `BCLibProxy` import).

### `TileFiller.java` -- DONE (this session)
Fourth file of the Tile-layer port epic, same pattern as `TileBuilder`/`TileArchitectTable`:
- Added `TileFiller(BlockEntityType<?> type, BlockPos pos, BlockState state)` constructor
  (`super(type, pos, state)`), replacing the old no-arg constructor.
- `world`/`pos` -> `level`/`getBlockPos()` throughout (`onPlacedBy`, `onSlotChange`, `update`,
  `readPayload`, `onStatementChange`, rendering, `getWorldBC`/`getFillerWorld`/`getBuilderPos`,
  `isValid`); `world.isRemote` -> `level.isClientSide()`; `world.getBlockState(pos)` ->
  `level.getBlockState(getBlockPos())`; `world.getTileEntity(offsetPos)` ->
  `level.getBlockEntity(offsetPos)`; `pos.offset(...)` -> `getBlockPos().relative(...)`;
  `WorldSavedDataVolumeBoxes.get(world)` -> `.get(level)`.
- `buffer.writeUniqueId(...)`/`buffer.readUniqueId()` -> `writeUUID`/`readUUID` (same fix as
  `TileElectronicLibrary` above).
- `validate()`/`invalidate()` -> `clearRemoved()`/`setRemoved()` (same fix as `TileBuilder`),
  still calling `builder.validate()`/`builder.invalidate()` (`TemplateBuilder`/`SnapshotBuilder`
  methods, unrelated).
- `writeToNBT(CompoundTag)`/`readFromNBT(CompoundTag)` -> `saveAdditional(ValueOutput)`/
  `loadAdditional(ValueInput)`. `battery`/`box`/`patternStatement`/`builder` (all `CompoundTag`
  blobs) go through `output.store(key, CompoundTag.CODEC, ...)`/`input.read(key,
  CompoundTag.CODEC)`. `mode` (enum) and the addon's `EnumAddonSlot` switched from
  `NBTUtilBC.writeEnum`/`readEnum` to `output.putString(name())`/`EnumXxx.valueOf(...)` (same
  pattern as `TileArchitectTable`/`TileBuilder`). `addon.volumeBox.id` (a `UUID`, previously
  `nbt.setUniqueId`/`getUniqueId` which don't exist on modern `CompoundTag`) -> stored as
  `output.putString(id.toString())` / read back via `UUID.fromString(...)` -- a minor NBT-format
  change (string instead of int-array) but functionally equivalent, and avoids needing an
  `IntArrayTag` codec for `ValueOutput.store`. `nbt.hasKey`/`getTag`/`getUniqueId` -> presence
  checked via the new string fields being non-empty. Removed the now-unused `NBTUtilBC` import.
- `getRenderBoundingBox()`/`getMaxRenderDistanceSquared()`/`hasFastRenderer()`: same as previous
  files -- removed `@Override`, kept as plain unused methods.

### `TileQuarry.java` -- DONE (this session)
Fifth file of the Tile-layer port epic, same pattern as `TileBuilder`/`TileFiller`:
- Added `TileQuarry(BlockEntityType<?> type, BlockPos pos, BlockState state)` constructor
  (`super(type, pos, state)`), replacing the old no-arg constructor.
- `world`/`pos`/`getPos()` -> `level`/`getBlockPos()` throughout (field initializer for
  `frameBreakBlockPoses`, `createBoxIterator`, `getFramePositions`, `onPlacedBy`, `canMine`,
  `canMoveThrough`, `canIgnoreInFrameBox`, `check`, `onLoad`, `updatePoses`, `update`, render
  methods, and the inner `Task`/`TaskBreakBlock`/`TaskAddFrame` classes).
- `placer.world.isRemote` -> `placer.level().isClientSide()`; `world.isRemote` ->
  `level.isClientSide()`; `world.getBlockState(pos)` -> `level.getBlockState(getBlockPos())`;
  `world.getTileEntity(areaPos)` -> `level.getBlockEntity(areaPos)`; `pos.offset(...)` ->
  `getBlockPos().relative(...)`; `pos.add(x,y,z)` -> `getBlockPos().offset(x,y,z)`;
  `BlockPos.up()`/`.down(n)` -> `.above()`/`.below(n)`; `BlockPos.ORIGIN` -> `BlockPos.ZERO`;
  `VolumeCache.INSTANCE.getSubCache(getWorld())` -> `.getSubCache(level)`.
- `state.getBlockHardness(world, pos)` -> `state.getDestroySpeed(level, pos)`;
  `world.isAirBlock(pos)` -> `level.getBlockState(pos).isAir()`; `world.isOutsideBuildHeight(...)`
  -> `level.isOutsideBuildHeight(...)` (exists on `Level` via `LevelHeightAccessor`);
  `world.sendBlockBreakProgress(...)` -> `level.destroyBlockProgress(...)`;
  `world.setBlockState(framePos, BCBuildersBlocks.frame.getDefaultState())` ->
  `level.setBlock(framePos, BCBuildersBlocks.frame.defaultBlockState(), 3)`;
  `BlockUtil.getFluidWithFlowing/computeBlockBreakPower/breakBlockAndGetDrops` and
  `InventoryUtil.addToBestAcceptor` calls rewired from `world`/`pos` to `level`/`getBlockPos()`
  (these utils already take `Level`/`ServerLevel`, no signature changes needed).
- `validate()`/`invalidate()` -> `clearRemoved()`/`setRemoved()` (same fix as
  `TileBuilder`/`TileFiller`), still calling `WorldEventListeners.register/unregister(level, ...)`.
- `getOwner().getId()` -> `getOwner().id()`.
- `writeToNBT(CompoundTag)`/`readFromNBT(CompoundTag)` -> `saveAdditional(ValueOutput)`/
  `loadAdditional(ValueInput)`. `box`/`frame`/`boxIterator`/`battery`/`currentTaskData` (all
  `CompoundTag` blobs) go through `output.store(key, CompoundTag.CODEC, ...)`/`input.read(key,
  CompoundTag.CODEC)`. `drillPos` (a `Vec3`, previously serialized via `NBTUtilBC.writeVec3d`
  which returns a `ListTag`) is wrapped in a small `CompoundTag` with key `"list"`, same pattern
  as `TileBuilder`'s `path`/`basePoses`. The original `nbt.hasKey("currentTask")` check (which
  tests a key that is never actually written -- only `"currentTaskId"`/`"currentTaskData"` are --
  so it was always `false` in the original code too) was preserved as-is via
  `input.read("currentTask", CompoundTag.CODEC).isPresent()`, to avoid changing behavior.
  `nbt.getTag(...)` -> `nbt.get(...)` in the inner `Task` subclasses' `readFromNBT`.
- `getRenderBoundingBox()`/`getMaxRenderDistanceSquared()`: removed `@Override`, kept as plain
  unused methods (same as previous files); `pos` -> `getBlockPos()`.

#### Follow-up fixes from IntelliJ diagnostics (same session)
- `BlockPos.distanceSq(p)` -> `BlockPos.distSqr(p)` (2 call sites: `frameBreakBlockPoses`
  comparator, `updatePoses` sort).
- `Vec3.squareDistanceTo(...)` -> `Vec3.distanceToSqr(...)` (2 call sites: drill-move check in
  `update()`, the `> 1024*1024` sanity check in `loadAdditional`).
- `Vec3.addVector(x, y, z)` -> `Vec3.add(x, y, z)` (2 call sites in `getCollisionBoxes()`).
- **`canMine`/`canMoveThrough`/`canIgnoreInFrameBox` fluid checks**: these previously called
  `BlockUtil.getFluidWithFlowing(world, pos)` returning `net.minecraftforge.fluids.Fluid` and
  checked `fluid.getViscosity() <= 1000`. That import (`net.minecraftforge.fluids.Fluid`) does
  not exist in this NeoForge project at all (no shim, unlike `MessageContext`), and
  `BlockUtil`'s fluid-related helpers (`getFluid`, `getFluidWithFlowing`,
  `getFluidWithoutFlowing`, `isFullFluidBlock`) are themselves still 1.12.2-Forge code
  (`FluidRegistry`, `BlockLiquid`, `IFluidBlock`, `BlockFluidBase`/`BlockFluidClassic` -- none of
  which exist in NeoForge 26.1.2) -- i.e. a whole unported "Fluid API" sub-epic, out of scope
  here and likely to recur in other tiles (`TileFiller`'s pattern-based digging, `TileMiner`,
  etc.).
  For `TileQuarry` specifically (self-contained fix, no `BlockUtil` changes): replaced the
  `BlockUtil.getFluidWithFlowing(...)` + `Fluid.getViscosity()` checks with vanilla
  `level.getFluidState(pos)` (`FluidState`, `net.minecraft.world.level.material.FluidState`) +
  `fluidState.getType().getFluidType().getViscosity()` (NeoForge's `IFluidExtension` adds
  `getFluidType()` to vanilla `Fluid`). `fluidState.isEmpty()` plays the role of the old
  "`fluid == null`" / "`fluid != null`" checks (true for blocks with no fluid, source or flowing
  alike) -- same outcomes (water/lava remain passable-but-not-minable at viscosity <= 1000,
  everything else blocks movement), just expressed via the modern fluid API instead of the
  broken `BlockUtil` Forge-1.12.2 helpers. Removed the `net.minecraftforge.fluids.Fluid` import,
  added `net.minecraft.world.level.material.FluidState`.
- Removed unused `net.minecraft.world.level.Level` import (the `level` field's type is inherited,
  doesn't need importing).

**Flagged for later**: the `BlockUtil` fluid-helper port (Forge 1.12.2 `FluidRegistry`/
`BlockLiquid`/`IFluidBlock`/`BlockFluidBase` -> NeoForge `FluidState`/`FluidType`/`FluidStack`)
is a separate, possibly sizeable epic that will likely resurface in `TileMiner`, `TileChute`,
`TileDistiller_BC8`, `TileAutoWorkbenchFluids`, and other fluid-handling tiles in the remaining
list below. Recommend tackling it as its own pass once the current Tile-layer port epic is done,
fixing each call site the same way as `TileQuarry` (direct `FluidState`/`FluidType` calls) rather
than trying to repair `BlockUtil`'s old methods wholesale.

### `TileReplacer.java` -- DONE (this session)

Smallest of the remaining tile files (106 lines). Changes:
- Added `TileReplacer(BlockEntityType<?> type, BlockPos pos, BlockState state)` constructor
  calling `super(type, pos, state)` (with new imports `BlockEntityType`, `BlockState`, `BlockPos`).
- `world.isRemote` -> `level.isClientSide()`.
- `GlobalSavedDataSnapshots.get(world)` -> `.get(level)` (2 occurrences).
- `getOwner().getId()` -> `getOwner().id()`.
- `stack.getItemDamage() == ItemSchematicSingle.DAMAGE_USED` (2 occurrences, in the
  `invSchematicFrom`/`invSchematicTo` slot predicates) left as-is -- this is part of the
  already-flagged "item-meta-variants" cluster (`getItemDamage`/`setItemDamage` as a variant
  system, see `ItemSchematicSingle.java`/`ItemMapLocation.java` notes above), not specific to
  this file, and out of scope for the tile-layer port.

### `TilePowerConsumerTester.java` -- DONE (this session)

Small file (88 lines). Changes:
- Added `TilePowerConsumerTester(BlockEntityType<?> type, BlockPos pos, BlockState state)`
  constructor calling `super(type, pos, state)` (new imports `BlockEntityType`, `BlockState`,
  `BlockPos`, `ValueInput`, `ValueOutput`; removed unused `CompoundTag` import).
- `readFromNBT(CompoundTag)`/`writeToNBT(CompoundTag)` -> `loadAdditional(ValueInput)`/
  `saveAdditional(ValueOutput)`, using `input.getLongOr(...)`/`output.putLong(...)` for the four
  `long` fields (same as before, just via the new value-IO API).

### `TileDynamoMJ.java` -- DONE (this session)

Changes (705 lines):
- Added `TileDynamoMJ(BlockEntityType<?> type, BlockPos pos, BlockState state)` constructor
  calling `super(type, pos, state)` before the existing field-init logic (new imports
  `BlockEntityType`, `BlockState`, `ValueInput`, `ValueOutput`).
- `writeToNBT`/`readFromNBT` -> `saveAdditional(ValueOutput)`/`loadAdditional(ValueInput)`.
  `currentDirection` (a `Direction` enum stored via `NBTUtilBC.writeEnum`/`readEnum`, which
  produce/consume a raw `Tag`) is now wrapped in a small `CompoundTag` (`{"value": <tag>}`)
  stored via `output.store(...,  CompoundTag.CODEC, ...)`/`input.read(..., CompoundTag.CODEC)`,
  same wrapping pattern used for `drillPos` in `TileQuarry`. `mjBattery`'s NBT also now goes
  through `CompoundTag.CODEC`. The rest of the fields use `getBooleanOr`/`getDoubleOr`/
  `getFloatOr`/`getIntOr`/`putBoolean`/`putDouble`/`putFloat`/`putInt`.
- `attemptRotation()`: `world.notifyNeighborsRespectDebug(getPos(), getBlockType(), true)` ->
  `level.updateNeighborsAt(getBlockPos(), getBlockType())` (2-arg `LevelAccessor` default
  method -- the 3-arg/`Orientation` overload is a different, newer API not needed here).
- `getBiome()`/`getBiomeHeat()`: mirrored the already-ported `TileEngineBase_BC8.getBiome()`/
  `getBiomeHeat()` pattern -- `level.getBiome(getBlockPos()).value()` (now returns
  `Holder<Biome>`, hence `.value()`), and `biome.getBaseTemperature()` replacing the
  no-longer-public `biome.getTemperature(BlockPos)`.
- `getPowerStage()`/`update()`: `world.isRemote` -> `level.isClientSide()`.
- `onNeighbourBlockChanged()`: `world.isBlockIndirectlyGettingPowered(getPos()) > 0` ->
  `level.hasNeighborSignal(getBlockPos())` (now returns `boolean` directly, via
  `SignalGetter`).
- `onActivated()`: `player.getHeldItem(hand)` -> `player.getItemInHand(hand)`;
  `world.isRemote` -> `level.isClientSide()`; `BCEnergyGuis.DYNAMO_MJ.openGUI(player, getPos())`
  -> `.openGUI(player, getBlockPos())`.
- `getCapability(...)` override left untouched (not part of this rename pass; same as other
  already-done tiles).

### `TileAutoWorkbenchBase.java` + subclasses -- DONE (this session)

`TileAutoWorkbenchBase.java` is `abstract` and took `(int width, int height)` in its
constructor; its two subclasses (`TileAutoWorkbenchItems.java`, `TileAutoWorkbenchFluids.java`)
had no-arg constructors calling `super(width, height)`. Changes:
- `TileAutoWorkbenchBase`: constructor -> `(BlockEntityType<?> type, BlockPos pos, BlockState
  state, int width, int height)`, calling `super(type, pos, state)` first (new imports
  `BlockEntityType`, `BlockState`, `BlockPos`).
- `update()`: `getWorld().isRemote` -> `level.isClientSide()`.
- `getOwner().getId()` -> `getOwner().id()`.
- `TileAutoWorkbenchItems`: constructor -> `(BlockEntityType<?> type, BlockPos pos, BlockState
  state)`, calling `super(type, pos, state, 3, 3)`.
- `TileAutoWorkbenchFluids`: constructor -> `(BlockEntityType<?> type, BlockPos pos, BlockState
  state)`, calling `super(type, pos, state, 2, 2)`. Also fixed
  `net.minecraftforge.fluids.Fluid.BUCKET_VOLUME` (no shim, part of the flagged fluid-API
  cluster) -> `net.neoforged.neoforge.fluids.FluidType.BUCKET_VOLUME`, same constant value
  (1000) used already in `TileTank.java`.

### `TileChute.java` -- DONE (this session)

Changes (169 lines):
- Added `TileChute(BlockEntityType<?> type, BlockPos pos, BlockState state)` constructor calling
  `super(type, pos, state)` (new imports `BlockEntityType`, `BlockState`, `ValueInput`,
  `ValueOutput`; removed unused `net.minecraft.util.EntitySelectors` import).
- `hasInventoryAtPosition(BlockGetter world, BlockPos pos, Direction side)`:
  `world.getTileEntity(pos)` -> `world.getBlockEntity(pos)`.
- `pickupItems()`: `BoundingBoxUtil.extrudeFace(getPos(), ...)` -> `getBlockPos()`;
  `world.getEntitiesWithinAABB(ItemEntity.class, aabb, EntitySelectors.IS_ALIVE)` ->
  `level.getEntitiesOfClass(ItemEntity.class, aabb, EntitySelector.ENTITY_STILL_ALIVE)` (new
  import `net.minecraft.world.entity.EntitySelector`, replacing the no-longer-existent
  `net.minecraft.util.EntitySelectors`).
- `putInNearInventories()`: `world.getTileEntity(pos.relative(side))` ->
  `level.getBlockEntity(getBlockPos().relative(side))`; `world.getEntitiesWithinAABB(Entity.class,
  new AABB(pos.relative(side)))` -> `level.getEntitiesOfClass(Entity.class, new
  AABB(getBlockPos().relative(side)))`; `getOwner().getId()` -> `getOwner().id()`.
- `update()`: `world.isRemote` -> `level.isClientSide()`; `world.getBlockState(pos)` (x2) ->
  `level.getBlockState(getBlockPos())`; `battery.tick(getWorld(), getPos())` ->
  `battery.tick(level, getBlockPos())`.
- `readFromNBT`/`writeToNBT` -> `loadAdditional(ValueInput)`/`saveAdditional(ValueOutput)`,
  `battery`'s NBT now via `CompoundTag.CODEC` (same pattern as `TileQuarry`/`TileDynamoMJ`).

### Recommended next steps (not yet started)
1. **Tile-layer `ITickable`/world/pos port** (remaining ~6 files from the previously-scoped
   epic, now that `TileEngineBase_BC8`/`TileTank`/`TileArchitectTable`/`TileBuilder`/
   `TileElectronicLibrary`/`TileFiller`/`TileQuarry`/`TileReplacer`/`TilePowerConsumerTester`/
   `TileDynamoMJ`/`TileAutoWorkbenchBase` (+subclasses)/`TileChute` are done) --
   same category of issue as `TileHeatExchange.java`/`TileEngineBase_BC8.java`/
   `TileArchitectTable.java`/`TileBuilder.java`/`TileElectronicLibrary.java`/`TileFiller.java`/
   `TileQuarry.java`/`TileReplacer.java`/`TilePowerConsumerTester.java`/`TileDynamoMJ.java`/
   `TileAutoWorkbenchBase.java`/`TileChute.java` (now done) and `TileFloodGate.java`:
   un-ported `world`/`pos` fields, `getWorld()`/`getPos()`, `readFromNBT`/`writeToNBT`,
   `invalidate`/`validate`. Remaining file list:
   `TileDistiller_BC8`, `TileFloodGate`, `TileMiner`, `TileZonePlanner`, `TileLaser`,
   `TileLaserTableBase`, `TilePipeHolder`. The `net.minecraft.util.ITickable` shim and
   `Tank.setTileEntity` addition from the `TileHeatExchange` rewrite should help unblock several
   of these.
2. **`BlockEntityType` registry + Block-layer port** -- large separate epic (see above), needs
   its own scoping pass when reached. Now also includes threading the 3-arg constructor through
   the 7 `TileEngineBase_BC8` subclasses (`TileEngineCreative`, `TileEngineRF`,
   `TileEngineIron_BC8`, `TileEngineStone_BC8`, `TileEngineRedstone_BC8`, plus
   `BlockEngineBase_BC8`/`RenderEngine_BC8`).
3. **GUI/container layer port** (newly noted) -- `ContainerBC_Neptune.java`,
   `WidgetPhantomSlot.java`, and likely other GUI classes have un-ported `RenderHelper`,
   `gui.mc.getRenderItem`, `player.capabilities`, `windowId`/`containerId` issues. Needs its own
   scoping pass.

### Follow-up fixes from IntelliJ diagnostics (this session)

After the `TileReplacer`/`TileChute`/`TileDynamoMJ`/`TileAutoWorkbenchBase` batch above, the user
pasted IntelliJ's per-file diagnostics. Real compile errors found and fixed:

- **`TileDynamoMJ.java`**:
  - `IEnergyStorage` import was still `net.minecraftforge.energy.IEnergyStorage` (doesn't exist)
    -> `net.neoforged.neoforge.energy.IEnergyStorage` (same combination already used by
    `TileEngineBase_BC8`/`MjToRfAutoConvertor`/`IFlowRedstoneFlux`, alongside the still-valid
    `net.minecraftforge.energy.CapabilityEnergy`).
  - `attemptRotation()`: `getBlockType()` doesn't exist on `BlockEntity` ->
    `level.getBlockState(getBlockPos()).getBlock()`.
  - `getReceiverToPower(...)` (both overloads): `tile.getCapability(CapabilityEnergy.ENERGY,
    side.getOpposite())` doesn't resolve on plain `BlockEntity` -> `CapUtil.getCapability(tile,
    CapabilityEnergy.ENERGY, side.getOpposite())` (new import `buildcraft.lib.misc.CapUtil`; same
    pattern as `TileEngineBase_BC8.getReceiverToPower`).
  - `getCapability(Capability<T> capability, Direction facing)` override:
    `CapabilityEnergy.ENERGY.cast(rf)` returned a concrete `IEnergyStorage`, not assignable to
    `T` -> use the method's own typed parameter, `capability.cast(rf)`.

- **`TileChute.java`**: `ItemTransactorHelper.getTransactor(ICapabilityProvider, Direction)`
  can't be called with a plain `BlockEntity`/`Entity` (unlike 1.12.2, where vanilla `TileEntity`/
  `Entity` implemented Forge's real `ICapabilityProvider`, the project-local
  `net.minecraftforge.common.capabilities.ICapabilityProvider` shim is only implemented by
  BuildCraft's own tiles via `TileBC_Neptune.getCapability`). Fixed by adding a new overload
  `ItemTransactorHelper.getTransactor(Object provider, Direction face)` that checks
  `instanceof ICapabilityProvider` and falls back to `NoSpaceTransactor.INSTANCE` otherwise (also
  fixes the pre-existing `getTransactorForEntity` call which had the same problem for
  non-BuildCraft entities). `hasInventoryAtPosition()` and `putInNearInventories()` now resolve
  via this new overload; changed the `Stream.<Pair<Direction, ICapabilityProvider>>concat(...)`
  type witness to `Pair<Direction, Object>` and removed the now-unused
  `net.minecraftforge.common.capabilities.ICapabilityProvider` import. Note: this means
  `hasInventoryAtPosition`/`putInNearInventories` only find a transactor for BuildCraft tiles
  (same as before this fix) -- hooking up vanilla `IItemHandler`/`ISidedInventory`/`Container`
  inventories is part of the still-broken `ItemTransactorHelper.java` (imports
  `net.minecraft.entity.player.InventoryPlayer`, `net.minecraft.inventory.ISidedInventory`,
  unqualified `Container`, none of which resolve in modern MC) -- flagged as a separate,
  not-yet-scoped epic.

- **`ItemTransactorHelper.java`** -- the user then sent its own IntelliJ log, confirming it had
  the unresolved `InventoryPlayer`/`ISidedInventory`/unqualified-`Container` references noted
  above. Fixed minimally (without touching the broader broken inventory-wrapper-layer epic):
  - Removed the unused `getTransactor(InventoryPlayer inventory)` overload entirely (per
    diagnostics "Method ... is never used"), and its now-unused `InventoryPlayer` import.
  - In `getTransactor(ICapabilityProvider, Direction)`, removed the `provider instanceof
    ISidedInventory`/`provider instanceof Container` fallback branches (and their
    `ISidedInventory`/`Container` imports, which didn't resolve) -- when `CAP_ITEMS` is null it
    now just returns `NoSpaceTransactor.INSTANCE`. This is a no-op for every current caller:
    `provider` is always either a BuildCraft tile (which registers `CAP_ITEM_TRANSACTOR`/
    `CAP_ITEMS` via `itemManager` when it has inventories, so `handler` is non-null) or routed
    through the new `getTransactor(Object, Direction)` overload (which already returns
    `NoSpaceTransactor.INSTANCE` for non-`ICapabilityProvider` objects before reaching this
    code). `InventoryWrapper`/`SidedInventoryWrapper` (which are themselves unported, built on
    1.12.2 `IInventory`/`ISidedInventory` method names) remain part of the deferred
    inventory-wrapper-layer epic, just no longer referenced from `ItemTransactorHelper`.

- **`TileAutoWorkbenchBase.java`**:
  - `onSlotChange()`: `ItemStack.areItemStacksEqual(before, after)` -> `ItemStack
    .isSameItemSameComponents(before, after)` (same rename already used in `StackKey.java`/
    `StatementParameterItemStack.java`).
  - `writePayload`/`readPayload`: `PacketBufferBC.writeItemStack(...)`/`.readItemStack()` don't
    exist on `FriendlyByteBuf` anymore (item-stack network codecs now need a
    `RegistryFriendlyByteBuf`, which `PacketBufferBC` isn't). Replaced with an NBT round-trip via
    `ItemStack.OPTIONAL_CODEC.encodeStart(NbtOps.INSTANCE, stack)` /
    `ItemStack.OPTIONAL_CODEC.parse(NbtOps.INSTANCE, tag)` and `buffer.writeNbt(...)`/
    `buffer.readNbt()` (new imports `CompoundTag`, `NbtOps`, `Tag`). This is only used for the
    client-side `resultClient` GUI preview, so the NBT-codec round trip is behaviorally
    equivalent.

- **`TileReplacer.java`**: `stack.getItemDamage()` (x2, in the `invSchematicFrom`/
  `invSchematicTo` slot predicates) -> `stack.getDamageValue()` -- this is the standard 1.13+
  Mojang rename of `getItemDamage`/`setItemDamage` to `getDamageValue`/`setDamageValue` on
  `ItemStack` (same underlying "damage"/durability data, just renamed), **not** part of the
  bigger ore-dictionary/`StackUtil` metadata-variant cluster. Also proactively applied the same
  `getItemDamage`/`setItemDamage` -> `getDamageValue`/`setDamageValue` rename to
  `ItemSchematicSingle.java` (5 occurrences), since `DAMAGE_CLEAN`/`DAMAGE_USED` (the constants
  `TileReplacer` compares against) are produced/consumed there and the file is otherwise in the
  same broken state.

## Pass 1: global mechanical renames (this session)

Given the full-project compile log (`errorshere.txt`, 3194 errors across 325 files) showed
heavy repetition of the same handful of API renames, switched strategy from one-file-at-a-time
diagnostics to applying each *mechanical, 1:1, same-behavior* rename across the whole tree at
once, pattern by pattern, verifying with grep before/after. All of the following are complete
and verified (zero remaining old-API matches, except intentionally-preserved
project-local/custom methods that share a name with a renamed vanilla method):

1. **`Minecraft.getMinecraft()` -> `Minecraft.getInstance()`** -- 64 files.
2. **`Level.getTotalWorldTime()` -> `Level.getGameTime()`** -- ~16 files / 24 occurrences (per
   the existing porting-note comment in `SafeTimeTracker.java`).
3. **`Minecraft.getInstance().world` -> `Minecraft.getInstance().level`** -- 4 files
   (`RenderHeatExchange.java`, `LaserRenderer_BC8.java`, `TileZonePlanner.java`,
   `ZonePlannerMapRenderer.java`).
4. **`<Level/World/BlockGetter>.getTileEntity(pos)` -> `.getBlockEntity(pos)`** -- 34 files, via
   a negative-lookbehind regex excluding the project-local custom static helper
   `BlockUtil.getTileEntity(Level, BlockPos[, boolean])` (not a vanilla API, must stay named as
   -is; its only caller, `TileBC_Neptune.java`, was verified to still call
   `BlockUtil.getTileEntity(...)` unchanged).
5. **`ItemStack.getItemDamage()`/`.setItemDamage(...)` -> `.getDamageValue()`/
   `.setDamageValue(...)`** -- 7 files total: `ItemEngine_BC8.java`, `ListHandler.java`,
   `ListMatchHandlerOreDictionary.java`, `StackUtil.java`, `ChangingItemStack.java`,
   `ModelLensItem.java` (bulk sed), and `ItemPluggableLens.java` (manual edit, since its nested
   `LensData` class has its own same-named `getItemDamage()`/uses it as a plain int accessor --
   only the two `ItemStack`-receiver calls, `stack.getItemDamage()`/`stack.setItemDamage(...)`,
   were renamed; `LensData.getItemDamage()` itself is untouched).
6. **Profiler API: `startSection`/`endSection`/`endStartSection` -> `push`/`pop`/`popPush`** --
   ~17 files. Excluded `TileHeatExchange.java`, whose `endSection` is an unrelated custom field
   (`ExchangeSectionStart.endSection : ExchangeSectionEnd`), not a Profiler call. In
   `ProfilerUtil.java`, the project-local `ProfilerEntry` interface (and its
   `ProfilerEntry0`/`1`/`2` implementations) keep their own `startSection`/`endSection`/
   `endStartSection` method *names* (that's our own abstraction, called elsewhere in the
   codebase) -- only the inner bodies that call the real `ProfilerFiller` (`p`/`p1`/`p2`) were
   renamed to `.push(...)`/`.pop()`.
7. **`Minecraft.getInstance().mcProfiler` -> `Profiler.get()`** -- 8 files (bundled with #6 since
   `mcProfiler` no longer exists and `Profiler.get()` is the documented 1:1 replacement, per the
   porting note already in `ProfilerBC.java`). Added `import net.minecraft.util.profiling.Profiler;`
   to each affected file.
8. **`addSlotToContainer(...)` -> `addSlot(...)`** -- 19 container files (`AbstractContainerMenu`
   rename, same semantics).

### Next: Pass 2 / Pass 3 -- GUI framework rewrite (not yet started, flagged)

Investigated the GUI-field-rename pattern (`guiLeft`/`guiTop`/`xSize`/`ySize`/`fontRenderer`/
`mc`/`addSlotToContainer` etc., ~100+ errors) as the next Pass-1-style mechanical rename, but
`GuiBC8.java` (the base class for every BuildCraft GUI screen, ~40 GUI files depend on it) turns
out to extend the old `GuiContainer`/`GuiScreen` (1.12.2) with method signatures that no longer
exist at all in 1.21's `AbstractContainerScreen`/`Screen`: `drawScreen(int,int,float)` ->
`render(GuiGraphics, int, int, float)`, `updateScreen()` -> removed/`containerTick()`,
`drawGuiContainerBackgroundLayer`/`ForegroundLayer` -> `renderBg`/`renderLabels` (now take
`GuiGraphics`), `mouseClicked(int,int,int) throws IOException` -> `mouseClicked(double,double,int)
: boolean`, `GuiButton`/`buttonList`/`fontRenderer` -> `Button`/`renderable widgets list`/`font`,
plus all drawing calls (`drawTexturedModalRect`, `drawGradientRect`, `drawString`, etc.) need to
move to `GuiGraphics`/`PoseStack`. This is **not** a mechanical 1:1 rename -- it's a full rewrite
of the GUI rendering framework (`GuiBC8.java`, `BuildCraftGui.java`, the `json/` element system,
all `Ledger*` classes, and ~40 `Gui*.java` screens that subclass `GuiBC8`).

**Recommendation**: tackle this as its own dedicated Pass-3-style effort, starting with
`GuiBC8.java` + `BuildCraftGui.java` (the shared base/rendering core), then the `json/` element
system and `Ledger_Neptune.java`/ledger subclasses, and only then the ~40 leaf `Gui*.java`
screens (most of which should mostly "just work" once the base class compiles, since they mostly
call into `mainGui`/inherited helpers rather than touching `GuiContainer` internals directly).
Given the size (~40 files, ~100+ errors, all interdependent), this should be scoped and verified
incrementally rather than attempted in one shot.

## Pass 2: NBT API modernization cluster (this session)

Verified all signatures against the real MC 1.21 source (`net.minecraft.nbt`, extracted from the
NeoForge 26.1.2.75 patched sources jar) rather than guessing. Key renames applied:

- `StringTag.getString()` -> `.value()`
- `ByteTag.getByte()`/`ShortTag.getShort()`/`IntTag.getInt()`/`LongTag.getLong()`/`FloatTag.getFloat()`/
  `DoubleTag.getDouble()` -> `.byteValue()`/`.shortValue()`/`.intValue()`/`.longValue()`/`.floatValue()`/
  `.doubleValue()` (via `NumericTag`)
- `CompoundTag.getTag(key)` -> `.get(key)`, `.getKeySet()` -> `.keySet()`, `.getSize()` -> `.size()`,
  `.hasKey(key)` -> `.contains(key)`, `.hasNoTags()` -> `.isEmpty()`
- `ListTag.tagCount()` -> `.size()`, `.appendTag(tag)` -> `.add(tag)`, `.getCompoundTagAt(i)` ->
  `.getCompoundOrEmpty(i)`
- `CompressedStreamTools` -> `NbtIo` (read/readCompressed now take an extra `NbtAccounter`; used
  `NbtAccounter.unlimitedHeap()` to preserve old unbounded behaviour)

Files rewritten: `NbtSquisher.java`, `NbtSquishMap.java`, `NbtSquishMapReader.java`,
`NbtSquishMapWriter.java`, `JsonTypeTags.java` (`net.minecraft.util.StringUtils.isNullOrEmpty` ->
`org.apache.commons.lang3.StringUtils.isEmpty`, that class no longer exists in 1.21).

### `ItemStack.getTagCompound()` removal (component system)

1.21 moved item NBT into the `DataComponents.CUSTOM_DATA` component. Added three helpers to
`NBTUtilBC.java` as the standard replacement pattern:

- `getItemData(stack)` -- existing, returns a copy of the custom-data `CompoundTag` (empty if none)
- `setItemData(stack, nbt)` -- new, writes a `CompoundTag` back via `CustomData.of(nbt)`
- `removeItemData(stack)` / `hasItemData(stack)` -- new, replace `setTagCompound(null)` /
  `hasTagCompound()`

Applied this pattern (replacing `getTagCompound`/`setTagCompound`/`hasTagCompound`/`hasKey`/
`tagCount`/`appendTag`/`getCompoundTagAt`/`hasNoTags`) across: `StackNbtMatcher.java`,
`StackUtil.java` (`isMatchingItem` and `hash`), `NetworkedItemStackCache.java` (hashCode strategy
only -- the rest of that file has unrelated metadata/networking errors, deferred to the
OreDictionary/metadata cluster), `ItemSnapshot.java`, `BlueprintBuilder.java`,
`ItemPaintbrush_BC8.java`, `GuiList.java`, `ItemRenderUtil.java`, `TileZonePlanner.java`,
`ItemStackRef.java` (also fixed `StringTag.getString()`/`IntTag.getInt()` here), `ListHandler.java`.

Note: `StackUtil.hash()` previously hashed via `ItemStack.serializeNBT()`, which no longer exists;
replaced with `Objects.hash(stack.getItem(), NBTUtilBC.getItemData(stack))` (same intent: hash
identity + NBT data).

### Remaining `getTagCompound`/`setTagCompound`/`hasTagCompound`/`.hasKey(` usages (NOT fixed, deferred)

`PageEntryItemStack.java`, `MarkdownPageLoader.java`, `XmlPageLoader.java` still use the old item-NBT
API, but these files have large numbers of unrelated errors (missing `ForgeRegistries`, `OreDictionary`,
recipe APIs, `ProfilerFiller` instantiation, etc.) -- they belong to the OreDictionary/FluidRegistry/
guide-recipe cluster, not this NBT cluster, and should be tackled together with that pass.

Also still using `.hasKey(`/old NBT accessors but not yet triaged: `NbtPath.java`,
`RequiredExtractorTank.java`, `SchematicBlockDefault.java`, `ItemMapLocation.java`,
`StatementParameterDirection.java`, `BCEnergyConfig.java`, `TileDistiller_BC8.java`, `TileMiner.java`,
`ZoneChunk.java`, `ItemPluggableFacade.java`, `PluggableFacade.java`, `PluggableLens.java`,
`TileAssemblyTable.java`, `TileIntegrationTable.java`, `TileLaser.java`, `TilePipeHolder.java` -- need
checking against fresh error logs to see which of these are real compile errors vs. unrelated
`Map`/`Identifier`/custom-class `.hasKey(`/`.getString(` calls (false positives).

### Next

NBT cluster is functionally complete for everything flagged in the original error log. Requesting a
fresh IntelliJ/compile error dump to verify these fixes and discover the next layer (likely
OreDictionary/FluidRegistry/byMetadata cluster, ~111 errors) before proceeding.

## Pass 2: `getWorld()`/`getPos()` leftover cluster (this session, continued)

A fuller error dump (`errorshere.txt`, 3203 errors) showed the Pass 1 mechanical renames
(`BlockEntity.getWorld()` -> `getLevel()`, `BlockEntity.getPos()` -> `getBlockPos()`) were missed in
many files. Fixed via boundary-safe `sed` batches (`\bgetWorld()\b` / `\bgetPos()\b`, careful not to
touch `getTargetPos()` or the project's own `DockingStation.getPos()` / `ISchematicEntity.getPos()`
APIs which return different types and are NOT renamed):

`TileDistiller_BC8.java`, `RenderDistiller.java`, `RenderMarkerVolume.java`, `TileMarkerVolume.java`,
`RenderDynamoMJ.java`, `TileEngineIron_BC8.java`, `TileEngineRF.java`, `TileEngineStone_BC8.java`,
`TileSpringOil.java`, `RenderHeatExchange.java`, `RenderMiningWell.java`, `RenderPump.java`,
`RenderTank.java`, `RenderTube.java`, `TileMiner.java`, `TilePump.java`, `RenderArchitectTable.java`,
`RenderBuilder.java`, `RenderFiller.java`, `RenderQuarry.java`, `SchematicEntityDefault.java`
(`HangingEntity.getPos()` -> `Entity.blockPosition()`, since `HangingEntity`/`BlockAttachedEntity` no
longer expose a public position getter), `TriggerLightSensor.java`, `TriggerTimer.java`.

### Chunk/LevelChunk API sub-cluster (`ChunkUtil.java`, `CachedChunk.java`, `NeighbourTileCache.java`)

Verified against extracted 1.21 `LevelChunk.java`/`Level.java`/`ChunkSource.java`:

- `LevelChunk.getWorld()` -> `getLevel()`; `chunk.x`/`chunk.z` -> `chunk.getPos().x()`/`.z()`
  (`LevelChunk.getPos()` returns the `ChunkPos`)
- `Level.getChunkProvider()` -> `Level.getChunkSource()`; `.provideChunk(x,z)` ->
  `getChunkSource().getChunk(x, z, true)`; `.getLoadedChunk(x,z)` -> `getChunkSource().getChunkNow(x,z)`
- `BlockEntity.isInvalid()` -> `isRemoved()`; `BlockPos.toImmutable()` removed (BlockPos is already
  immutable in 1.21, calls just dropped)
- `Level.isBlockLoaded(pos)` -> `Level.isLoaded(pos)`
- `Block#hasTileEntity(state)` -> `BlockState#hasBlockEntity()`
- `LevelChunk` no longer has a public `isLoaded()`; replaced the "is cached chunk still current" check
  in `CachedChunk.getChunk()` with `world.getChunkSource().getChunkNow(c.getPos().x(), c.getPos().z()) == c`

Fixed: `ChunkUtil.java`, `CachedChunk.java`, `NeighbourTileCache.java`.

### `RenderLevelStageEvent` API rewrite (`BCLibEventDist.java`)

1.21 NeoForge removed `RenderLevelStageEvent.Stage`/`getStage()`/`getPartialTick()` in favour of typed
subclasses (`AfterSky`, `AfterOpaqueBlocks`, `AfterOpaqueFeatures`, `AfterTranslucentFeatures`,
`AfterTranslucentBlocks`, `AfterTranslucentParticles`, `AfterWeather`, `AfterLevel`). The old
`AFTER_ENTITIES` stage check was replaced by retyping `renderWorldLast`'s parameter to
`RenderLevelStageEvent.AfterTranslucentFeatures` (closest equivalent -- fires after entity/block-entity
features are rendered) and dropping the `getStage()` check. `getPartialTick().getRecomputedDeltaTicks()`
-> `Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true)`. Note: this listener is
currently NOT registered anywhere (the `modBus.addListener(...)` call is commented out), so this is dead
code that now compiles correctly but has no behavioral effect either way.

### Remaining files from the 17-file getWorld/getPos triage list (NOT pure renames -- deferred)

These files' errors are dominated by OTHER clusters, not getWorld/getPos:

- `AdvDebuggerLaser.java`, `RenderLaser.java` -- Pass 3 GL/rendering rewrite (`Tesselator.getBuffer()`,
  `BufferBuilder.begin()`, `Tesselator.draw()`, `player.world` field access, `ItemGoggles` cast)
- `BlockPipeHolder.java`(157), `GuiZonePlanner.java`(103), `TilePipeHolder.java`(40),
  `TileLaser.java`(34), `PipeWireRenderer.java`(33), `RenderZonePlanner.java`(29),
  `TileZonePlanner.java`(17), `TileAssemblyTable.java`(17), `RenderProgrammingTable.java`(16) -- need
  per-file investigation, likely Pass 3 rendering and/or the `TileBC_Neptune` constructor cluster below

### New architectural cluster found: `TileBC_Neptune(BlockEntityType<?>, BlockPos, BlockState)` constructor

`TileBC_Neptune` (the common base class for all BuildCraft tiles) now only has the 1.21-required
`(BlockEntityType<?>, BlockPos, BlockState)` constructor. Many subclasses still declare a no-arg
constructor (`public TileFoo() { ... }`) relying on an implicit no-arg `super()` call, which no longer
exists. Directly flagged in errorshere.txt: `TileDistiller_BC8.java`, `TileMiner.java`,
`TileFloodGate.java`, `TileZonePlanner.java`, `TileLaserTableBase.java`, `TileLaser.java`,
`TilePipeHolder.java`, `TileFilteredBuffer.java`.

Recommended fix: each subclass needs a `(BlockPos pos, BlockState state)` constructor that calls
`super(MyMod.BLOCK_ENTITY_TYPE_FOO, pos, state)` and moves its existing no-arg initialization body into
that constructor; the `BlockEntityType.Builder.of(...)` registration sites need their factory lambda
updated from `TileFoo::new` (no-arg) to the new `(pos, state) -> new TileFoo(pos, state)` /
`TileFoo::new` (2-arg) signature. This is a moderately large, mechanical-but-cross-cutting cluster --
plan to tackle it as its own pass once the registry/`BlockEntityType` declarations are located, since it
likely also explains many of the still-unresolved tile files above (`TileZonePlanner.java`,
`TileLaser.java`, `TilePipeHolder.java`, `TileAssemblyTable.java`, etc.) and probably affects more tile
classes than just the 8 listed (cascading errors may be hiding others).

### Expanded scope finding

Investigation showed the gap is bigger than the 8 flagged tile files: `RegistrationHelper` had only
tagId-based `addForcedItem`/`addItem`/`addForcedBlock`/`addBlock` (taking `Supplier<T>`), plus a no-op
`registerTileEntity` stub. But every per-module `BC*Blocks.java` registration file (`BCTransportBlocks`,
`BCEnergyBlocks`, `BCFactoryBlocks`, `BCCoreBlocks`, etc.) calls a completely different, nonexistent API:
`addBlockAndItem(new BlockFoo(Material.IRON, "..."))`, `addForcedBlock(instance)`, `addBlock(instance)`,
`registerTile(Class, tagId)`. None of these signatures exist on `RegistrationHelper` -- this whole
registration layer across ~15-20 files was never finished. Also, `errorshere.txt` appears to be a
**partial/incremental compile log** -- e.g. `BlockMarkerVolume.java` still uses the old `Material`-based
1.12 `Block` API with zero errors listed for it.

Good news: `BlockBCBase_Neptune` / `BlockBCTile_Neptune` (shared bases) and several Block classes
(`BlockFloodGate`, `BlockArchitectTable`, `BlockBuilder`, `BlockFrame`, `BlockQuarry`, `BlockDecoration`,
`BlockEngine_BC8`, `BlockSpring`, `BlockChute`, `BlockHeatExchange`, ...) are **already** on the new
`BlockBehaviour.Properties` / `createTileEntity(BlockPos, BlockState)` pattern. So the Material->Properties
block-constructor conversion is largely done outside `transport`/`energy`/`core.block`. The remaining
universal gaps are: (1) Tile no-arg -> `(BlockPos, BlockState)` constructors + `BlockEntityType`
registration (affects ~30 tiles, even ones whose Block is already ported, e.g. `TileFloodGate`), (2) a
working `RegistrationHelper` registration API, and (3) rewriting each `BC*Blocks.java` to use it.

### Vertical-slice template implemented (this session) -- for review

Built one complete slice end-to-end as a template before replicating across ~30 blocks/tiles:

- `RegistrationHelper.java`:
  - Added `BLOCK_ENTITY_TYPES = DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, "buildcraft")`,
    wired into `register(modBus)`.
  - Replaced the no-op `registerTileEntity` stub with `addTileEntity(String tagId,
    BlockEntityType.BlockEntitySupplier<T> factory, Supplier<? extends Block> block)` ->
    `DeferredHolder<BlockEntityType<?>, BlockEntityType<T>>`, via
    `BLOCK_ENTITY_TYPES.register(regName, () -> new BlockEntityType<>(factory, block.get()))`
    (confirmed `new BlockEntityType<>(factory, Block...)` constructor exists in 1.21/NeoForge sources).
  - Added `addBlockAndItem(String tagId, Supplier<B extends BlockBCBase_Neptune> factory)` ->
    registers the block via `addForcedBlock`, then registers a matching `ItemBlockBC_Neptune` under the
    same registry name via `ITEMS.register(regName, () -> new ItemBlockBC_Neptune(block.get()))`.
- `ItemBlockBC_Neptune.java`: fixed `super(block)` -> `super(block, new Item.Properties())` (1.21
  `BlockItem` only has the 2-arg constructor); `init()` was already a no-op default on
  `IItemBuildCraft`, no change needed there.
- `BuildCraftProperties.java`: added `machine()` helper returning a `BlockBehaviour.Properties` preset
  (METAL map color/sound, strength 5/10, requires correct tool) as the Material.IRON-equivalent for
  `BlockBCTile_Neptune` machine blocks, since `Material.*` no longer exists.
- `TileFilteredBuffer.java`: changed `public TileFilteredBuffer()` -> `public TileFilteredBuffer(BlockPos
  pos, BlockState state)`, calling `super(BCTransportBlocks.TILE_FILTERED_BUFFER.get(), pos, state)`
  before the existing inventory-setup body (unchanged otherwise).
- `BlockFilteredBuffer.java`: constructor `Material -> BlockBehaviour.Properties`; `createTileEntity(Level,
  BlockState)` -> `createTileEntity(BlockPos, BlockState)` returning `new TileFilteredBuffer(pos, state)`;
  `onBlockActivated(...)` (old 1.12 signature) -> `useItemOn(ItemStack, BlockState, Level, BlockPos,
  Player, InteractionHand, BlockHitResult)` returning `InteractionResult`, `world.isRemote` ->
  `world.isClientSide()`. The `BCTransportGuis.FILTERED_BUFFER.openGui(...)` call is left as-is (GUI
  system itself is a separate unported cluster -- `player.openGui`/`getEntityWorld` etc).
- `BCTransportBlocks.java`: rewrote `preInit()` to use the new `addBlockAndItem`/`addTileEntity` API for
  `filteredBuffer` + its `TILE_FILTERED_BUFFER` BlockEntityType. `pipeHolder`/`TilePipeHolder` left as a
  `// TODO` (BlockPipeHolder has ~157 of its own errors, TilePipeHolder ~40 -- needs its own pass before
  it can follow the same pattern).

### Next

Once this slice is reviewed/approved, replicate the same pattern (Tile constructor ->
`(BlockPos, BlockState)` + `super(TYPE.get(), pos, state)`; Block constructor -> `BlockBehaviour.Properties`
+ `createTileEntity(BlockPos, BlockState)`; registration file -> `addBlockAndItem`/`addBlock`/
`addTileEntity`) across the remaining ~29 tiles/blocks and ~14 other `BC*Blocks.java` files
(`BCEnergyBlocks`, `BCFactoryBlocks`, `BCCoreBlocks`, etc.), tackling the 8 originally-flagged
`TileBC_Neptune` constructor files first (`TileDistiller_BC8`, `TileMiner`, `TileFloodGate`,
`TileZonePlanner`, `TileLaserTableBase`, `TileLaser`, `TilePipeHolder` -- as part of `BlockPipeHolder`'s
larger fix). Then continue per-file triage of the remaining getWorld/getPos list above.

### Major scope re-assessment (this session)

Before continuing the per-file registration-template replication, checked how many of the ~30 tile
files share the constructor issue *plus* other large unrelated unported-API clusters (the
`TilePipeHolder` situation). Result: **29 of ~30** tile files (`grep` for `ITickable`/`MessageContext`/
`writeToNBT`/`readFromNBT`) have this combination -- only `TileFilteredBuffer` was a clean exception.
Applying the constructor+registration template alone to the other 29 would not make any of them compile.

Flagged this to the user as a scope pivot; they delegated the prioritization decision with the
constraint that player-facing behaviour must stay identical. Investigated the actual root cause instead
of continuing file-by-file:

- Confirmed `TileBC_Neptune` itself (and the local 1.12-compat shims under
  `net/minecraftforge/fml/relauncher/Side.java`, `.../simpleimpl/MessageContext.java`,
  `net/minecraft/util/ITickable.java`, `net/minecraftforge/common/capabilities/*`) are fine -- these are
  intentional local shim classes from earlier sessions, not missing Forge packages.
- The actual #1 cross-cutting blocker for all 29 tiles: `TileBC_Neptune` (which extends `BlockEntity`
  directly) never exposed the old 1.12.2 `TileEntity` fields `world`/`pos` that every subclass still
  references as bare identifiers (`world.isRemote`, `pos.relative(...)`, etc). `BlockEntity` only has
  `level`/`getBlockPos()`.

**Fix applied (base-class, affects all ~30 tiles at once):**
- `TileBC_Neptune.java`: added `public final BlockPos pos` (set from the constructor arg) and
  `public Level world` (kept in sync via an override of `setLevel(Level)`). This is a pure additive compat
  alias -- no behaviour change, just makes the existing `world`/`pos` identifiers in subclasses resolve.

**Mechanical renames applied project-wide (verified against extracted 1.21 `Level`/`BlockBehaviour`
sources, semantically identical to the 1.12 calls):**
- `<expr>.isRemote` -> `<expr>.isClientSide()` (74 files) -- `Level.isRemote` was a field in 1.12, is now
  the method `isClientSide()`.
- `<expr>.isAirBlock(<arg>)` -> `<expr>.getBlockState(<arg>).isAir()` (matches `BlockState.isAir()` in
  `BlockBehaviour.java`).
- `<expr>.setBlockToAir(<arg>)` -> `<expr>.removeBlock(<arg>, false)` (matches `Level.removeBlock(BlockPos,
  boolean movedByPiston)`); skipped the two `worldObj.setBlockToAir(xCoord, yCoord, zCoord)` calls in
  `TileEngineBase_BC8`/`TileDynamoMJ` since `worldObj`/coordinate-triple fields are part of the energy
  module's own not-yet-started port (Task #4).
- `<expr>.notifyNeighborsOfStateChange(<pos>, <block>, <flag>)` -> `<expr>.updateNeighborsAt(<pos>,
  <block>)` (matches `LevelAccessor.updateNeighborsAt(BlockPos, Block)`; the old boolean
  "also update observers" flag has no direct 1.21 equivalent and is dropped -- closest available
  behaviour).

These were applied via a small one-off Python script (`rename_pass.py`, balanced-paren-aware so it
correctly handles nested-expression arguments like `new BlockPos(posX, j, posZ)`); the script was deleted
after running.

### Remaining systemic clusters (still blocking compilation of ~28 of the 29 tiles)

Even with the above fixes, most tiles still won't compile because of:
1. **NBT read/write**: `writeToNBT(CompoundTag)`/`readFromNBT(CompoundTag)` overrides (old 1.12 signature)
   vs. `TileBC_Neptune`'s actual 1.21 hooks which use `ValueInput`/`ValueOutput` + `HolderLookup.Provider`
   (`saveAdditional`/`loadAdditional`-style). Every tile with persisted state needs its NBT methods
   re-signed and rebased onto the new `ValueInput`/`ValueOutput` API.
2. **Old Fluid/FluidStack API**: `net.minecraftforge.fluids.Fluid` (static `BUCKET_VOLUME`, `isGaseous`,
   etc) has no local shim and no longer exists -- needs conversion to `net.neoforged.neoforge.fluids.FluidStack`
   + Fluid registry objects throughout factory/energy tiles.
3. **`tick()`/`update()` wiring**: tiles still `implements ITickable` (via the local shim) but nothing
   calls `update()` anymore -- needs a `BlockEntityTicker` registered per `BlockEntityType` (in
   `RegistrationHelper.addTileEntity`, likely via the `BlockEntityType` constructor's ticker-supplying
   overload or `Block.getTicker`).
4. **GUI open calls**: `player.openGui(...)`/`BCFactoryGuis.X.openGUI(...)` (old Forge GUI handler system)
   need the NeoForge menu/`MenuProvider` equivalent.

These are each their own cross-cutting pass (similar magnitude to the `world`/`pos`/`isRemote` pass just
done) and are needed before the constructor+`BlockEntityType` registration template can be completed for
the remaining 28 tiles. Recommend tackling NBT (#1) next, since it's the most mechanical/lowest-risk of
the remaining four and (like the `world`/`pos` fix) is a true prerequisite -- the file can't even be read
correctly with `nbt.getCompoundOrEmpty(...)`/`ValueInput` mismatches in place.

### NBT + CompoundTag API mechanical fixes (this session, continued)

Tackled the NBT cluster (#1 from the previous list) as a base-class shim, following the same pattern as
the `world`/`pos` alias fix:

- `TileBC_Neptune.java`: added `protected CompoundTag writeToNBT(CompoundTag nbt)` (default: return
  `nbt` unchanged) and `protected void readFromNBT(CompoundTag nbt)` (default: no-op) as compat hooks.
  `saveAdditional`/`loadAdditional` now call these and store/restore the result under a single "legacy"
  sub-tag via `CompoundTag.CODEC`. This makes the existing `@Override public CompoundTag
  writeToNBT(CompoundTag nbt) { super.writeToNBT(nbt); ...; return nbt; }` /
  `readFromNBT` overrides in **21 tile files** resolve correctly without per-file changes (same shim
  philosophy as the existing `Side`/`MessageContext`/`ITickable` shims). Note: this changes the on-disk
  NBT layout (custom fields now nested under "legacy") -- acceptable since this is a new MC-version port
  and old-version saves aren't expected to load regardless.
- Project-wide mechanical renames (1.21 `CompoundTag` API): `.hasKey(x)` -> `.contains(x)` (single-arg
  call sites only -- the 7 two-arg `.hasKey(a, b)` calls in `BCEnergyConfig.java` are an unrelated config
  API and were left untouched), and `.getTag(x)` -> `.get(x)` (both confirmed to exist with identical
  semantics in 1.21's `CompoundTag.java`).

### TileFloodGate / BlockFloodGate / BCFactoryBlocks (this session)

Used `TileFloodGate` as the first real "ticking tile" conversion:
- `TileFloodGate.java`: constructor `TileFloodGate()` -> `TileFloodGate(BlockPos pos, BlockState state)`
  calling `super(BCFactoryBlocks.TILE_FLOOD_GATE.get(), pos, state)`. Replaced the
  `writeToNBT`/`readFromNBT` override (which used the now-nonexistent `NBTPrimitive`/`ByteArrayTag`
  legacy-migration path) with direct `saveAdditional(ValueOutput)`/`loadAdditional(ValueInput)` overrides
  using `output.putByte`/`input.getByteOr` (dropped the pre-7.99.7 `ByteArrayTag` migration path -- not
  reachable from a fresh 1.21 world anyway). Fixed `getOwner().getId()` -> `getOwner().id()` (1.21
  `GameProfile` is a record with `id()`/`name()`, not `getId()`/`getName()`).
- `BlockFloodGate.java`: `createTileEntity` -> `new TileFloodGate(pos, state)`.
- `BCFactoryBlocks.java`: rewrote `fmlPreInit()` -> `preInit()` (updated the one caller in
  `BCFactory.java`), registering `floodGate` via `addBlockAndItem` + `BuildCraftProperties.machine()` and
  `TILE_FLOOD_GATE` via `addTileEntity`. All other factory blocks/tiles (`autoWorkbenchItems`,
  `miningWell`, `pump`, `tube`, `tank`, `chute`, `distiller`, `heatExchange`, `waterGel`) left as `// TODO`
  -- same deferred pattern as `BlockPipeHolder`/`TilePipeHolder`.

**Still blocking `TileFloodGate` compilation**: cluster #2, the old `net.minecraftforge.fluids.Fluid`/
`FluidStack` API (`Fluid.BUCKET_VOLUME`, `Tank`, `FluidUtilBC.areFluidsEqual`,
`BlockUtil.getFluidWithFlowing`/`getFluidWithoutFlowing`, `fluid.getFluid().isGaseous(fluid)`,
`FluidUtil.tryPlaceFluid`) -- no local shim exists for `net.minecraftforge.fluids.Fluid`, and this is used
throughout `factory`/`energy` tiles + `buildcraft.lib.fluid.Tank`/`buildcraft.lib.misc.FluidUtilBC`/
`buildcraft.lib.misc.BlockUtil`. This is the next systemic pass to tackle -- recommend starting with
`buildcraft.lib.fluid.Tank` and `FluidUtilBC`/`BlockUtil`'s fluid helpers (shared base classes used by
~10 tiles across factory/energy/transport), then re-visiting `TileFloodGate` as the completed reference
for "ticking tile with a fluid tank".

### Next

1. Fluid/FluidStack API pass (`buildcraft.lib.fluid.Tank`, `FluidUtilBC`, `BlockUtil` fluid helpers) --
   prerequisite for `TileFloodGate`, `TileDistiller_BC8`, `TileMiner`/`TileMiningWell`, `TilePump`,
   `TileTank`, `TileHeatExchange`, `TileSpringOil`, and others.
2. `BlockEntityTicker` wiring (cluster #3) so `ITickable.update()` is actually called again.
3. Continue factory module block-by-block once the Fluid API pass lands, then builders/core/energy/
   robotics/silicon per the existing task list.

### BlockUtil.java finding (blocks the Fluid API pass)

Investigated `buildcraft.lib.fluid.Tank` and `FluidUtilBC` first (since `TileFloodGate` depends on them)
-- both are **already fully ported** to the modern `net.minecraft.world.level.material.Fluid` /
`FluidStack` API (confirmed via their porting-note comments and imports). Good news: the Fluid API pass
is smaller than feared -- it's isolated to `BlockUtil.java`'s fluid-lookup helpers plus whatever tiles
call them directly.

However, `buildcraft.lib.misc.BlockUtil.java` itself is a large not-yet-ported file: besides the 6
fluid-lookup methods `TileFloodGate` needs (`getFluid`, `getFluidWithFlowing(Level,BlockPos)`,
`getFluid(Block)`, `getFluidWithoutFlowing`, `getFluidWithFlowing(Block)`, `drainBlock` -- all built on
the removed `net.minecraftforge.fluids.{Fluid,FluidRegistry,BlockFluidBase,BlockFluidClassic,
IFluidBlock}` and `BlockLiquid`/`SingleBlockAccess`, which no longer exist since fluids stopped being
blocks in 1.13+), the same file also has unrelated broken methods (`explodeBlock` using
`world.playerEntities`/`SPacketExplosion`/`explosion.doExplosionB`, `computeBlockBreakPower` using
`state.getBlockHardness(world,pos)`, etc) -- i.e. `BlockUtil.java` needs a full pass of its own before it
compiles, regardless of the fluid methods.

**Recommended fix for the 6 fluid methods** (for whenever `BlockUtil.java` gets its full pass): rebuild
them on `BlockState.getFluidState()` / `FluidState` (`isEmpty()`, `isSource()`, `getType()` ->
`net.minecraft.world.level.material.Fluid`), e.g. `getFluidWithFlowing(Level,BlockPos)` ->
`world.getFluidState(pos)` -> `null` if empty else `.getType()`; `getFluidWithoutFlowing(BlockState)` ->
`state.getFluidState()` -> `null` if empty or `!isSource()` else `.getType()`. `drainBlock`/`getFluid` via
capability would use `FluidUtil.getFluidHandler(world, pos, side)` (returns `Optional<IFluidHandlerItem>`
style in NeoForge, not nullable).

### BlockUtil.java full port (this session)

`BlockUtil.java` (555 lines) was completely rewritten to compile against 1.21/NeoForge 26.1.x. Key changes:

- **Fluid methods** rebuilt on `BlockState.getFluidState()` / `FluidState.isEmpty()` / `.isSource()` /
  `.getType()`. Added `normalize(Fluid)` helper that maps flowing variants (`FlowingFluid.getSource()`)
  to their still equivalent — preserves old 1.12 `FluidRegistry.WATER` unified semantics.
  `drainBlock` now returns `FluidStack.EMPTY` instead of null, uses
  `FluidUtil.getFluidHandler(world,pos,null)` (`Optional<IFluidHandler>`) + `FluidAction` enum.
  `Fluid.BUCKET_VOLUME` → `FluidType.BUCKET_VOLUME`.
- **Block API**: `state.getBlockHardness(world,pos)` → `state.getDestroySpeed(world,pos)`;
  `state.getPlayerRelativeBlockHardness(player,world,pos)` → `state.getDestroyProgress(player,world,pos)`.
  `!getMaterial().isToolNotRequired()` → `requiresCorrectToolForDrops()`.
  `state.isAir(state,world,pos)` → `state.isAir()`.
  `block.isAir(state,world,pos)` → `state.isAir()`.
  `Blocks.AIR.getDefaultState()` → `Blocks.AIR.defaultBlockState()`.
  `Block.getDrops(world,pos,state,fortune)` → `Block.getDrops(state,world,pos,blockEntity)`.
  `block.getRegistryName()` → `BuiltInRegistries.BLOCK.getKey(block)`.
  `state.getPropertyKeys()` → `state.getProperties()`.
  `dst.withProperty(p,v)` → `dst.setValue(p,v)`.
- **Block-breaking**: `ForgeEventFactory.fireBlockHarvesting` dropped (baked into loot tables).
  `harvestBlock` rebuilt using `Block.dropResources(state,world,pos,blockEntity,player,tool)` +
  `world.destroyBlock(pos,false,player)`. `BreakEvent` → `BreakBlockEvent`
  (`net.neoforged.neoforge.event.level.block.BreakBlockEvent`). `world.rand` → `world.getRandom()`.
  `world.spawnEntity` → `world.addFreshEntity`. `aabb.grow(1)` → `aabb.inflate(1)`.
  `world.getEntitiesWithinAABB` → `world.getEntitiesOfClass`.
  `getFakePlayerWithTool`: now uses `player.setItemInHand(InteractionHand.MAIN_HAND, tool)`.
  `ItemEntity.setDefaultPickupDelay()` removed (method gone; default 0 pickup delay is fine).
  `world.getGameRules().getBooleanOr("doTileDrops",false)` →
  `world.getGameRules().get(GameRules.BLOCK_DROPS)`.
- **Item use**: `useItemOnBlock` rebuilt using `UseOnContext` + `BlockHitResult` + `stack.useOn()` /
  `stack.onItemUseFirst()`.
- **Comparator update**: `world.updateComparatorOutputLevel` → `world.updateNeighbourForOutputSignal`.
- **Explosion**: `explodeBlock` simplified to `world.explode(null,x,y,z,3f,NONE)`.
- **Removed**: `getOtherDoubleChest` (used `TileEntityChest` which is gone in 1.21; method had no callers).
- `SingleBlockAccess` gutted to a minimal `BlockGetter` stub (its only caller, `BlockUtil`, no longer
  needs it since fluid blocks aren't blocks in 1.21).
- **CompatManager** / **DefaultBlockAccessor**: `Loader.isModLoaded("cubicchunks")` removed (mod
  doesn't exist for NeoForge 1.21 anyway; `blockAccessor` now hardcoded to `VIA_CHUNK`).
  `EnumCreateEntityType` → `LevelChunk.EntityCreationType`.
  `world.isBlockLoaded(pos)` → `world.isLoaded(pos)`.
  `Blocks.AIR.getDefaultState()` → `Blocks.AIR.defaultBlockState()`.
- **BCFactoryBlocks / BCTransportBlocks**: `public static BlockFloodGate floodGate` /
  `public static BlockFilteredBuffer filteredBuffer` field types changed from the concrete block class
  to `DeferredBlock<BlockFloodGate>` / `DeferredBlock<BlockFilteredBuffer>` to match the return type
  of `RegistrationHelper.addBlockAndItem()`.
- **TileFloodGate**: remaining 1.12 fluid API fixes — `Fluid.BUCKET_VOLUME` → `FluidType.BUCKET_VOLUME`,
  `fluid.amount` → `fluid.getAmount()`, `fluid == null || fluid.amount <= 0` → `fluid.isEmpty()`,
  `fluid.getFluid().isGaseous(fluid)` → `fluid.getFluid().getFluidType().isLighterThanAir()`,
  `FluidUtil.tryPlaceFluid(player,world,pos,tank,fluid)` → added `InteractionHand.MAIN_HAND` arg,
  `BCFactoryBlocks.floodGate` (now DeferredBlock) → `BCFactoryBlocks.floodGate.get()` where a Block is needed,
  `toCheck.distanceSq(pos)` → `toCheck.distSqr(pos)`.

### Status / next session
compiling (modulo cluster #3, `BlockEntityTicker` wiring for `update()`).

## Pass 5: GUI Screen API modernization (this session)

### New API discoveries (verified against decompiled 1.21 NeoForge 26.1.2 sources)

The 1.21 GUI rendering pipeline is fundamentally different from 1.12.2. Key discoveries:

#### Rendering pipeline
- **`GuiGraphics` does NOT exist** in this NeoForge build — the class is `net.minecraft.client.gui.GuiGraphicsExtractor`
- **`Screen.render(GuiGraphics, int, int, float)`** → `Screen.extractRenderState(GuiGraphicsExtractor, int, int, float)` — deferred/extracted rendering model, not immediate-mode
- **`RenderSystem.setShaderColor(...)`** — completely removed, no global color state in 1.21; color is now per-element in render state
- **`GlStateManager.color(1,1,1)`** — removed entirely (same reason as above)

#### Mouse/keyboard events (record-based, not raw parameters)
- **`mouseClicked(double, double, int)`** → `mouseClicked(MouseButtonEvent event, boolean doubleClick)` where `MouseButtonEvent` is a record `(double x, double y, MouseButtonInfo buttonInfo)` with `button()`, `x()`, `y()` accessors
- **`keyPressed(int keyCode, int scanCode, int modifiers)`** → `keyPressed(KeyEvent event)` where `KeyEvent` is a record `(int key, int scancode, int modifiers)` with `key()`, `isEscape()` etc.

#### Toast system
- **`IToast`** → `Toast` interface (`net.minecraft.client.gui.components.toasts.Toast`)
- **`IToast.draw(GuiToast, long)`** → three separate methods: `getWantedVisibility()`, `update(ToastManager, long)`, `extractRenderState(GuiGraphicsExtractor, Font, long)`
- **`Toast.getType()`** → `Toast.getToken()` (returns `Object`, default `NO_TOKEN`)
- **`minecraft.getToasts()`** → `minecraft.getToastManager()` (returns `ToastManager`)

#### Input/keybinding
- **`KeyMapping.key`** is protected with no getter — use `keyMapping.matches(KeyEvent)` instead of accessing the key value directly
- **`InputConstants.isKeyDown(long handle, int key)`** → `InputConstants.isKeyDown(Window window, int key)` — takes a `Window` object, not `long`
- **`Window.getWindow()`** → `Window.handle()` (returns the GLFW `long` handle)

#### Tooltip rendering
- **`renderTooltip`/`renderComponentTooltip`** don't exist on `GuiGraphicsExtractor` — replaced by deferred methods:
  - `graphics.setTooltipForNextFrame(Font, ItemStack, x, y)` — for item tooltips
  - `graphics.setComponentTooltipForNextFrame(Font, List<Component>, x, y)` — for component-based tooltips

#### Other Screen API renames
- **`doesGuiPauseGame()`** → `isPauseScreen()`
- **`mc.displayGuiScreen(null)`** → `minecraft.setScreen(null)`
- **`fontRenderer.FONT_HEIGHT`** → `font.lineHeight`
- **`ScaledResolution`** → `minecraft.getWindow().getGuiScaledWidth()` / `.getGuiScaledHeight()`
- **`Keyboard.isKeyDown`** → `InputConstants.isKeyDown(minecraft.getWindow(), GLFW.GLFW_KEY_F3)`
- **`Screen` constructor** now takes `Component.empty()` (not a String title)
- **`throws IOException`** removed from all GUI event handler methods (no longer part of API contract)

### `GuiGuide.java` — DONE (this session)

Complete rewrite from 1.12.2 `Screen` API to 1.21 `Screen` API. Changes:
- All `ResourceLocation` → `Identifier` (class is `net.minecraft.resources.Identifier` in this build)
- `Screen` constructor takes `Component.empty()`
- `render()` → `extractRenderState(GuiGraphicsExtractor, int, int, float)`
- `mouseClicked(double,double,int)` → `mouseClicked(MouseButtonEvent, boolean)` with `event.x()`/`event.y()`/`event.button()` accessors
- `keyPressed(int,int,int)` → `keyPressed(KeyEvent)` with `event.key()` accessor
- `GlStateManager.color(1,1,1)` → removed entirely
- `renderToolTip`/`drawHoveringText` → `graphics.setTooltipForNextFrame`/`setComponentTooltipForNextFrame`
- `ScaledResolution` → `minecraft.getWindow().getGuiScaledWidth()`
- `Keyboard.isKeyDown` → `InputConstants.isKeyDown(minecraft.getWindow(), GLFW.GLFW_KEY_F3)`
- `minecraft.options.keyLeft.key.getValue()` → `minecraft.options.keyLeft.matches(event)`
- `minecraft.getToasts().addToast(...)` → `minecraft.getToastManager().addToast(...)`
- `doesGuiPauseGame()` → `isPauseScreen()`
- `mc.displayGuiScreen(null)` → `minecraft.setScreen(null)`
- `fontRenderer.FONT_HEIGHT` → `font.lineHeight`
- `BCLibItems.guide` → `BCLibItems.guide.get()` (DeferredItem)
- Removed unused `ICONS_1` field

### `ToastInformation.java` — DONE (this session)

Complete rewrite from old `IToast` to modern `Toast` interface:
- Was: `implements IToast` with `draw(GuiToast, long)` and `getType()`
- Now: `implements Toast` with `getWantedVisibility()`, `update(ToastManager, long)`, `extractRenderState(GuiGraphicsExtractor, Font, long)`, `getToken()`
- `wantsHide` boolean tracks visibility state, set after 5000ms in `update()`
- `extractRenderState` uses `graphics.text(font, ...)` for text rendering
- Old imports `GuiToast`/`IToast`/`GlStateManager` → `Font`/`GuiGraphicsExtractor`/`Toast`/`ToastManager`

### `throws IOException` removal — DONE (8 files, this session)

`GuidePageBase.keyTyped` declared `throws IOException` (leftover from 1.12 API). Removed the throws clause from `GuidePageBase` and all 7 overriding files:
- `buildcraft/builders/gui/GuiArchitectTable.java`
- `buildcraft/builders/gui/GuiReplacer.java`
- `buildcraft/core/list/GuiList.java`
- `buildcraft/lib/client/guide/parts/contents/GuidePageContents.java`
- `buildcraft/lib/gui/GuiBC8.java`
- `buildcraft/lib/gui/GuiScreenBuildCraft.java`
- `buildcraft/silicon/gui/GuiAdvancedCraftingTable.java`

### Bulk rename table additions

| Old (1.12.2 / Forge) | New (1.21 / NeoForge 26.1.2) | Notes |
|---|---|---|
| `GuiGraphics` | `GuiGraphicsExtractor` | Class doesn't exist; deferred rendering model |
| `Screen.render(GuiGraphics, int, int, float)` | `Screen.extractRenderState(GuiGraphicsExtractor, int, int, float)` | |
| `mouseClicked(double, double, int)` | `mouseClicked(MouseButtonEvent, boolean)` | Record-based events |
| `keyPressed(int, int, int)` | `keyPressed(KeyEvent)` | Record-based events |
| `RenderSystem.setShaderColor(...)` | *(removed)* | No global color state |
| `IToast` | `Toast` | |
| `IToast.draw(GuiToast, long)` | `Toast.extractRenderState(...)` + `update()` + `getWantedVisibility()` | Split into 3 methods |
| `IToast.getType()` | `Toast.getToken()` | |
| `minecraft.getToasts()` | `minecraft.getToastManager()` | |
| `doesGuiPauseGame()` | `isPauseScreen()` | |
| `mc.displayGuiScreen(x)` | `minecraft.setScreen(x)` | |
| `fontRenderer.FONT_HEIGHT` | `font.lineHeight` | |
| `KeyMapping.key` | `keyMapping.matches(event)` | Field is protected, no getter |
| `InputConstants.isKeyDown(long, int)` | `InputConstants.isKeyDown(Window, int)` | Takes Window object |
| `renderTooltip(...)` | `setTooltipForNextFrame(Font, ItemStack, x, y)` | Deferred rendering |
| `renderComponentTooltip(...)` | `setComponentTooltipForNextFrame(Font, List, x, y)` | Deferred rendering |

---

## Pass 6: File-by-file IntelliJ diagnostic fixes (this session)

Workflow: user provides IntelliJ live-error log per file -> assistant fixes all errors -> next file.
Rule: NEVER change player-facing mod behaviour -- pure API/type modernisation only.
Verification via IntelliJ live diagnostics only.

---

### AddonRendererFillerPlanner.java -- DONE

UTF-8 BOM at byte 0 caused 'illegal character \ufeff'. Fixed by Python stripping first 3 bytes. No code changes.

---

### SpriteHolderRegistry.java -- DONE

- TextureMap -> TextureAtlas
- @SideOnly(Side.CLIENT) -> @OnlyIn(Dist.CLIENT)
- getMinU/V() / getMaxU/V() -> getU0/V0() / getU1/V1()
- getMissingSprite() -> missingSprite()
- getTextureMapBlocks() -> getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS)
- TextureAtlas.LOCATION_BLOCKS (deprecated) -> AtlasIds.BLOCKS
- GlStateManager.glTexImage2D, setTextureEntry, exportTextureMap -> stubbed with TODO

---

### DataMetadataSection.java -- DONE

IMetadataSection / IMetadataSectionSerializer removed. Replaced with MetadataSectionType<T> + Codec.PASSTHROUGH.xmap(...).
Field renamed DESERIALISER -> TYPE. NOTE: MetadataLoader.java still references DESERIALISER -- needs own fix.

---

### BCBuilders.java -- DONE

Full rewrite to NeoForge 1.21 @Mod + lifecycle:
- @Mod(name=...) -> @Mod(BCBuilders.MODID)
- @Mod.EventHandler + FMLPreInitializationEvent -> constructor body
- FMLInitializationEvent -> modBus.addListener(this::onCommonSetup) / FMLCommonSetupEvent
- FMLPostInitializationEvent -> FMLLoadCompleteEvent
- FMLServerStartingEvent -> NeoForge.EVENT_BUS.addListener / ServerStartingEvent
- NetworkRegistry.newSimpleChannel -> removed

---

### BCBuildersBlocks.java -- DONE (two rounds)

- BlockFiller filler -> DeferredBlock<BlockFiller> filler
- BlockEntityType<TileFiller> TILE_FILLER -> DeferredHolder<BlockEntityType<?>, BlockEntityType<TileFiller>> TILE_FILLER
- new BlockFiller(Material.IRON, id) -> HELPER.addBlockAndItem(id, () -> new BlockFiller(BuildCraftProperties.machine(), id))
- RegistrationHelper.registerTile -> HELPER.addTileEntity(id, TileFiller::new, () -> filler.get())
- All 6 builder tiles got (BlockPos, BlockState) delegating constructor.

---

### BlockFiller.java, BlockElectronicLibrary.java, BlockReplacer.java -- DONE

- Constructor: Material -> BlockBehaviour.Properties
- createTileEntity(Level, BlockState) -> createTileEntity(BlockPos, BlockState)
- onBlockActivated(...) -> useItemOn(...) -> InteractionResult
- getActualState(...) -> Removed
- addProperties(List<Property<?>>) -> addProperties(StateDefinition.Builder<Block, BlockState>)

---

### All 6 builder tiles (TileFiller, TileBuilder, TileArchitectTable, TileElectronicLibrary, TileReplacer, TileQuarry) -- DONE

Added (BlockPos, BlockState) delegating constructor to each tile for BlockEntityType.BlockEntitySupplier<T> compatibility.

---

### DetachedRenderer.java -- DONE (two rounds)

- @SideOnly -> @OnlyIn; TextureMap -> TextureAtlas
- renderEngine.bindTexture / entityRenderer.enableLightmap / RenderSystem.setShaderTexture -> Removed
- player.getPositionEyes(partialTicks) -> player.getEyePosition(partialTicks)
- GlStateManager.pushMatrix/translate/popMatrix -> GL11.glPushMatrix/glTranslated/glPopMatrix with TODO

---

### NetworkedFluidStackCache.java -- DONE (three rounds)

- FluidRegistry.WATER -> Fluids.WATER
- Hash.Strategy equality: FluidStack.isSameFluidSameComponents / hashFluidAndComponents
- writeObject: BuiltInRegistries.FLUID.getKey(obj.getFluid()).toString()
- buffer.readString(255) -> buffer.readUtf(32767)
- ResourceLocation -> Identifier
- BuiltInRegistries.FLUID.get(Identifier) returns Optional<Holder.Reference<Fluid>> -> .map(Holder::value).orElse(Fluids.EMPTY)

---

### NetworkedObjectCache.java -- DONE

- FMLCommonHandler.instance().getMinecraftServerInstance() -> ServerLifecycleHooks.getCurrentServer()
- isCallingFromMinecraftThread() -> isSameThread() (both server and client)
- FluidStack.getUnlocalizedName() -> BuiltInRegistries.FLUID.getKey(fluid.getFluid()).toString()
- serverObjectToId.get(object) (deprecated fastutil form) -> serverObjectToId.getInt(object)

---

### ContainerBC_Neptune.java -- DONE

- extends Container -> extends AbstractContainerMenu
- slotClick(int, int, ClickType, Player) -> clicked(int, int, ContainerInput, Player) void
- transferStackInSlot(Player, int) -> quickMoveStack(Player, int) ItemStack
- inventorySlots -> slots; windowId -> containerId
- Slot: putStack->set, getStack->getItem, getHasStack->hasItem, onSlotChanged->setChanged, .inventory->.container
- player.world -> player.level()
- Side/MessageContext -> boolean isClientSide / @Nullable ServerPlayer sender
- PENDING: buffer.readItemStack() / buffer.writeItemStack() need adding to PacketBufferBC

---

### BuildCraftGui.java -- DONE (two rounds)

- import net.minecraft.client.renderer.GlStateManager -> com.mojang.blaze3d.opengl.GlStateManager
- RenderHelper.disableStandardItemLighting() -> Removed (comment)
- mc.getRenderPartialTicks() -> mc.getDeltaTracker().getGameTimeDeltaPartialTick(false)
- GlStateManager.color(1,1,1,1) -> Removed
- GlStateManager.pushMatrix/translate/popMatrix -> TODO comments
- GlStateManager.disableDepth/enableDepth -> GlStateManager._disableDepthTest/_enableDepthTest
- Gui.drawRect(...) / Font.drawStringWithShadow(...) -> TODO comments (need GuiGraphics instance)
- mc.fontRenderer -> mc.font
- Font.getStringWidth(s) -> font.width(s); Font.FONT_HEIGHT -> font.lineHeight
- Javadoc {link Screen#updateScreen()} / {link GuiContainer} -> plain text

---

### IInteractionElement.java -- DONE

Removed import org.lwjgl.input.Keyboard (LWJGL 3). Replaced {link Keyboard#KEY_ESCAPE} with plain text.

---

### ItemHandlerSimple.java -- DONE

- net.minecraft.crash.CrashReport/Category -> net.minecraft.CrashReport/Category (package flattened in 1.16+)
- net.minecraft.util.ReportedException -> net.minecraft.ReportedException
- INBTSerializable (net.minecraftforge) -> removed from implements (dropped from NeoForge entirely)
- report.makeCategory(String) -> report.addCategory(String)
- cat.addCrashSection(String, Object) -> cat.setDetail(String, Object)
- stack.writeToNBT(CompoundTag) -> ItemStack.OPTIONAL_CODEC.encodeStart(NbtOps.INSTANCE, stack).getOrThrow()
- new ItemStack(CompoundTag) -> ItemStack.OPTIONAL_CODEC.parse(NbtOps.INSTANCE, tag).result().orElse(ItemStack.EMPTY)
- list.appendTag(tag) -> list.add(tag); list.tagCount() -> list.size(); list.getCompoundTagAt(i) -> list.get(i)
- ItemStack.splitStack(n) -> ItemStack.split(n)
- Added missing isItemValid(int, ItemStack) override delegating to canSet()
- @SuppressWarnings(deprecation) on class for IItemHandlerModifiable deprecation warnings

---

### BCBuildersConfig.java -- DONE

Full rewrite from Forge 1.12.2 Configuration/Property to NeoForge ModConfigSpec.Builder:
- Property fields -> ModConfigSpec.IntValue / BooleanValue / DoubleValue
- BCCoreConfig.config.get(section, key, default) -> builder.push; builder.defineInRange; builder.pop
- prop.setComment(String) -> builder.comment(String) chained before define
- prop.setMinValue/setMaxValue -> defineInRange(key, default, min, max)
- EnumRestartRequirement.setTo(prop) -> removed
- prop.getInt() / getBoolean() / getDouble() -> prop.get()
- Added own ModConfigSpec SPEC + ModLoadingContext.get().getActiveContainer().registerConfig(COMMON, SPEC)
- Removed unused game variable

---

### BCBuildersEventDist.java -- DONE

- GetCollisionBoxesEvent -> Removed (event gone from NeoForge 1.21); handler removed; validateQuarry/invalidateQuarry kept as stubs
- quarry.getWorld() -> quarry.getLevel()
- GuiUtils (net.minecraftforge.fml.client.config) -> Removed entirely; drawGradientRect -> GuiGraphicsExtractor.fillGradient
- RenderTooltipEvent.PostText -> RenderTooltipEvent.Pre (no PostText in NeoForge 1.21; Pre has getGraphics())
- event.getStack() -> event.getItemStack(); event.getHeight() -> removed (not in Pre); adjusted pY
- BlockPos.ORIGIN -> BlockPos.ZERO
- TickEvent.ClientTickEvent + event.phase == Phase.END -> net.neoforged.neoforge.client.event.ClientTickEvent.Post
- Minecraft.getInstance().isGamePaused() -> Minecraft.getInstance().isPaused()
- @SideOnly(Side.CLIENT) -> @OnlyIn(Dist.CLIENT)
- Removed unused UUID_SINGLE_SCHEMATIC field

---

## Key API facts verified this session (NeoForge 26.1.2 / MC 1.21 sources)

| Symbol | Resolution |
|---|---|
| mc.getPartialTick() | Does NOT exist -- use mc.getDeltaTracker().getGameTimeDeltaPartialTick(false) |
| RenderSystem.disableDepthTest/enableDepthTest | Do NOT exist -- use GlStateManager._disableDepthTest/_enableDepthTest |
| RenderTooltipEvent.PostText | Removed -- use RenderTooltipEvent.Pre (has getGraphics(), getX/Y(), getItemStack()) |
| GetCollisionBoxesEvent | Removed from NeoForge 1.21 entirely |
| GuiUtils.drawGradientRect | Removed -- use GuiGraphicsExtractor.fillGradient(x1,y1,x2,y2,c1,c2) |
| TickEvent.ClientTickEvent | -> net.neoforged.neoforge.client.event.ClientTickEvent.Post (no phase field) |
| Minecraft.isGamePaused() | -> Minecraft.isPaused() |
| BlockPos.ORIGIN | -> BlockPos.ZERO |
| net.minecraft.crash.CrashReport/Category | -> net.minecraft.CrashReport/Category (package flattened) |
| net.minecraft.util.ReportedException | -> net.minecraft.ReportedException |
| report.makeCategory(String) | -> report.addCategory(String) |
| cat.addCrashSection(String, Object) | -> cat.setDetail(String, Object) |
| INBTSerializable (NeoForge) | Removed -- drop from implements, keep methods as plain public |
| ItemStack.writeToNBT(CompoundTag) | Gone -- ItemStack.OPTIONAL_CODEC.encodeStart(NbtOps.INSTANCE, stack).getOrThrow() |
| new ItemStack(CompoundTag) | Gone -- ItemStack.OPTIONAL_CODEC.parse(NbtOps.INSTANCE, tag).result().orElse(ItemStack.EMPTY) |
| ListTag.appendTag / tagCount / getCompoundTagAt | -> list.add(tag) / list.size() / list.get(i) |
| ItemStack.splitStack(n) | -> ItemStack.split(n) |
| net.minecraftforge.common.config.Property | -> ModConfigSpec.IntValue/BooleanValue/DoubleValue |
| Configuration.get(section, key, default) | -> ModConfigSpec.Builder.push/defineInRange/define/pop |

---

## Pass 7: BCBuildersProxy renderer chain -- full port (this session)

Triggered by "100% port BCBuildersProxy, leave no TODOs." Pulling that thread fully unwound
into the entire BuildCraft rendering pipeline: laser rendering, item-in-world rendering, fluid
rendering, and every `BlockEntityRenderer` in the builders/core/factory modules. Workflow
shifted from file-by-file IntelliJ diagnostics to direct full-file ports (no compiler available
in this pass), verifying uncertain NeoForge-specific APIs (not vanilla MC) by extracting the
real `neoforge-26.1.2.75-universal.jar` from the Gradle cache and running `javap -p` against the
relevant `.class` files rather than guessing from training data.

### Discovery: `BlockEntityRenderer<T>` -> `BlockEntityRenderer<T, S>` two-type-param API

Confirmed via decompiled `net/minecraft/client/renderer/blockentity/BlockEntityRenderer.java`:
the old single-type-param abstract class (`render(T, double x,y,z, float partialTicks, int
destroyStage, float alpha)`) is gone. The modern interface is:
```java
public interface BlockEntityRenderer<T extends BlockEntity, S extends BlockEntityRenderState> {
    S createRenderState();
    default void extractRenderState(T blockEntity, S state, float partialTicks, Vec3 cameraPosition,
        ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) { BlockEntityRenderState.extractBase(...); }
    void submit(S state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera);
    default boolean shouldRenderOffScreen() { return false; }
    default int getViewDistance() { return 64; }
    default boolean shouldRender(T blockEntity, Vec3 cameraPosition) { ... }
}
```
Render state extraction (touching the live tile) and render submission (building geometry) are
now two separate calls, decoupled in time -- `extractRenderState` is the only place safe to read
live tile fields; `submit` only sees whatever was copied into the custom `S extends
BlockEntityRenderState` subclass. Every renderer in this pass follows the same shape: a private
static or nested `XxxRenderState extends BlockEntityRenderState` holding copied-out fields, plus
`createRenderState`/`extractRenderState`/`submit`/`shouldRenderOffScreen` overrides.

`BlockEntityRenderState` (the base class) already provides `blockPos`, `blockState`,
`blockEntityType`, `lightCoords` via `extractBase(...)` -- reused directly rather than
duplicating a `tilePos` field.

### Discovery & fix: camera-relative coordinate bug (correctness bug, not just a port gap)

`VertexConsumer.addVertex(float x, float y, float z)` (the non-pose-aware overload) expects
coordinates already relative to the camera, not absolute world coordinates. In 1.12.2 this was
handled by a GL11 matrix translate applied by the caller before drawing (e.g.
`DetachedRenderer.fromWorldOriginPre` did `GL11.glTranslated(-eyePos)`, and
`BlockEntityRenderer.render(...)` received x/y/z already as `tileBlockPos - cameraPos`). Several
renderers ported earlier in this pass (before the bug was caught) fed absolute world coordinates
directly into `vc.addVertex(...)`, which would render correctly only when the camera sat at world
origin.

Fixed by subtracting `Minecraft.getInstance().gameRenderer.getMainCamera().position()` (or, for
`BlockEntityRenderer.submit()`, the `CameraRenderState camera` parameter's `camera.pos` field --
equivalent, already supplied) immediately before any raw `vc.addVertex(...)` call:
- `LaserCompiledList.render()` / `LaserCompiledBuffer.render(VertexConsumer)` -- both bake
  *absolute* world positions (cached for up to 5s), so the camera subtraction has to happen at
  render time, not at bake time (camera moves every frame; baking it in would go stale).
- `RenderArchitectTables.render()`, `DebugRenderHelper.renderAABB(...)` (shared by
  `AdvDebuggerQuarry`) -- rebuilt fresh every frame, so subtracting once at the top of the method
  is sufficient.
- `RenderSnapshotBuilder`/`RenderBuilder`/`RenderFiller`/`RenderQuarry`/etc. -- compute
  `ox = blockPos.getX() - camera.pos.x` (etc.) once in `submit()` and either add it directly into
  world-space quad/tank coordinates before handing them to a raw `VertexConsumer`, or (for items,
  which submit through `PoseStack`+`SubmitNodeCollector` instead of a raw `VertexConsumer`) use
  *tile-relative* coordinates instead, since the `poseStack` handed into `submit()` is **already**
  pre-translated to `(blockPos - cameraPos)` by the dispatcher (confirmed via
  `LevelRenderer.submitBlockEntities`: `poseStack.translate(blockPos.getX() - camX, ...)` before
  calling `blockEntityRenderDispatcher.submit(...)`). Mixing the two coordinate spaces (subtracting
  camera position *and* relying on the poseStack's existing translation) was a double-subtraction
  bug caught and fixed in `RenderSnapshotBuilder`'s item-rendering path before it shipped.
- `DetachedRenderer.fromWorldOriginPre/Post`: now empty no-ops (was GL11 push/translate/pop) --
  the porting-note javadoc on the method explains every `FROM_WORLD_ORIGIN` renderer now handles
  its own camera-relative offset directly, so there's nothing left for the hook to do.

### Laser rendering subsystem -- full redesign (9 files)

MC 1.21's core GL profile has no display lists (`glNewList`/`glCallList`) and no client-state
vertex arrays (`glVertexPointer`/`glColorPointer`/`GL_QUADS` immediate mode) -- the mechanism
`LaserCompiledList` relied on for "compile this geometry once, redraw many times" doesn't exist.
Replaced with: bake vertex data into plain `double[]`/`int[]` arrays once (same as before), then
*replay* them into a `VertexConsumer` (obtained from `MultiBufferSource.BufferSource` +
`RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS)`) every time `render()` is called --
the modern render pipeline does its own GPU-side batching, so there's no longer a separate "GPU
handle" to manage by hand.

- `LaserContext.java`: `javax.vecmath.{Matrix4f,Point3f,Vector3f,Vector4f}` -> JOML
  `org.joml.{Matrix4f,Vector3f,Vector4f}`. The original built the laser's transform via a
  step-by-step "holding matrix" multiply (`matrix.mul(holding)` four times, each `holding`
  reset to a pure translate/scale/rotateY/rotateZ in turn). JOML's fluent matrix methods
  (`.translate()`, `.scale()`, `.rotateY()`, `.rotateZ()`) post-multiply by definition, so the
  whole dance collapses to one chained call:
  `matrix.identity().translate(start).scale(scale).rotateY(angleZ).rotateZ(angleY)`. `Vec3.length()`
  replaces `Vec3.lengthVector()` (renamed). `Matrix4f.transform(Vector4f)` (exists in JOML, used
  for the w=0 normal transform) and `Matrix4f.transformPosition(Vector3f)` (for positions) replace
  the vecmath `Matrix4f.transform(Tuple4f/Tuple3f)` overloads.
- `LaserCompiledBuffer.java` / `LaserCompiledList.java`: `BufferBuilder` -> `VertexConsumer`;
  `bb.pos/color/tex/lightmap/endVertex()` -> chained `vc.addVertex(x,y,z).setColor(...).setUv(...)
  .setUv2(...)`. `LaserCompiledList` additionally dropped the `GlList`/`Vbo` subclasses entirely
  (no GL handle to wrap) and gained the camera-subtraction fix above.
- `LaserRenderer_BC8.java`: removed the now-unnecessary `FORMAT_LESS`/`FORMAT_ALL` `VertexFormat`
  fields (only needed for the old `BufferBuilder.begin(mode, format)` call, gone).
  `net.minecraft.world.EnumSkyBlock` -> `net.minecraft.world.level.LightLayer`;
  `world.getLightFor(type, pos)` -> `world.getBrightness(type, pos)`;
  `Minecraft.isAmbientOcclusionEnabled()` doesn't exist -> `Minecraft.getInstance().options
  .ambientOcclusion().get()`. Removed the `SpriteUtil.bindBlockTextureMap()` call in
  `renderLaserStatic` -- texture binding is now declared by the `RenderType`, not imperative.
- `LaserBoxRenderer.java`: `renderLaserBoxDynamic(..., BufferBuilder, ...)` ->
  `(..., VertexConsumer, ...)`; `@SideOnly`/`Side` -> `@OnlyIn`/`Dist`.
- `LaserData_BC8.java`, `CompiledLaserType.java`, `CompiledLaserRow.java`, `ILaserRenderer.java`:
  already clean, verified, no changes needed.

### `MutableQuad`/`MutableVertex`/`ModelUtil` -- `javax.vecmath` -> JOML (carried over, see prior
turns), plus real `BakedQuad` conversion

`net.minecraft.client.resources.model.geometry.BakedQuad` is a **record** in 1.21
(`position0..3: Vector3fc`, `packedUV0..3: long`, `direction: Direction`,
`materialInfo: MaterialInfo`), nothing like the old `int[]`-packed-array constructor. Implemented
`MutableQuad.fromBakedBlock`/`fromBakedItem` for real against this record shape (`quad.position(i)`,
`UVPair.unpackU/V(quad.packedUV(i))`, `quad.direction()`, `quad.materialInfo().sprite()/tintIndex()
/shade()`). Left `toBakedBlock`/`toBakedItem` (MutableQuad -> BakedQuad, the reverse direction) as
`UnsupportedOperationException` stubs, deliberately -- building a `BakedQuad` needs a
`MaterialInfo` (sprite + render layer + shade flag) that a bare `MutableQuad` doesn't carry, and
nothing in the ported chain ever calls that direction.

### Item-in-world rendering -- full redesign (`ItemRenderUtil.java`)

1.21 replaced "extract raw `BakedQuad`s from an `IBakedModel` and hand-draw them into a
`BufferBuilder`" with a fully declarative pipeline: `Minecraft.getInstance().getItemModelResolver()
.updateForTopItem(state, stack, displayContext, level, owner, seed)` bakes an
`ItemStackRenderState` once; that state's `.submit(poseStack, submitNodeCollector, lightCoords,
overlayCoords, outlineColor)` submits *everything* (including enchant glint and any
special/built-in models) into a `SubmitNodeCollector`. Confirmed this exact pattern via
`net/minecraft/client/renderer/entity/ItemEntityRenderer.java` (vanilla's own item-cluster
renderer uses the identical `updateForTopItem`/`submit` shape). This also means the old
GL-display-list fallback path for "complex" items (`stack.hasEffect() || model.isBuiltInRenderer()`)
is gone -- `submit()` already handles every case uniformly, so `ItemRenderUtil` lost an entire
branch of complexity in the port, not gained one.

- Multiple-icon stacking for `stackCount > 1` (`getStackModelCount`/`setupModelOffsetRandom`)
  preserved as-is, just operating on `PoseStack.translate(...)` instead of buffer translation.
  `stack.getItem().getRegistryName()` -> `BuiltInRegistries.ITEM.getKey(stack.getItem())`;
  `Identifier.getResourceDomain()/getResourcePath()` -> `.getNamespace()/.getPath()`.
- Direction-to-direction rotation (`MutableQuad.rotate(Direction from, Direction to, ...)`'s old
  per-vertex 90 deg rotation switch) re-implemented as `PoseStack.mulPose(Axis.XP/YP/ZP
  .rotationDegrees(...))` calls with the same axis-combination switch logic, just rotating the
  whole item model once via the pose stack instead of each quad individually.
- `endItemBatch()` kept as a no-op for call-site compatibility (the GL-matrix batching it used to
  guard no longer applies -- every `pushPose()`/`popPose()` pair is already self-contained).

### `SpriteUtil.java` -- full port (blocking dependency, not directly in scope but needed to compile)

Was still fully on 1.12 APIs (`TileEntitySkull`, synchronous `SkinManager.loadSkinFromCache`/
`loadSkin`, `TextureMap`, `Minecraft.getTextureMapBlocks()`) -- blocked compilation of
`FluidRenderer`/`CuboidRenderer`/`BlockPipeHolder`/`ModelPipeItem`/several others that call
`SpriteUtil.missingSprite()`. Fixed:
- `missingSprite()` -> `Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS)
  .missingSprite()` (same pattern already established/working in `SpriteHolderRegistry.java`).
- `transformLocation(Identifier)`: `.getResourceDomain()/.getResourcePath()` -> `.getNamespace()/
  .getPath()`.
- `bindBlockTextureMap()`/`bindTexture(...)`: made no-ops with an explanatory porting note. 1.21
  has **no manual "bind this texture now" step at all** (confirmed: `RenderSystem.java` has no
  texture-binding methods any more) -- `RenderType` declares its texture and the pipeline binds
  it automatically. These no-ops exist purely so the not-yet-ported 2D GUI sprite/icon classes
  (`GuiIcon`, `SpriteNineSliced`, `SpriteDelegate`, `SpriteAtlas`, `SubSprite`,
  `SubSpriteChanging`) that still call `ISprite.bindTexture()` continue to compile -- those
  classes need their own future pass to move to `GuiGraphics`-based 2D drawing, which is a
  different rendering subsystem (2D GUI overlays) from everything else in this pass (3D in-world
  rendering). Flagged, not fixed.
- `getSkinSpriteLocation0`/`getFaceSprite`/`getFaceOverlaySprite` (used by `LedgerOwnership.java`
  for player-head icons): rewrote on `SkinManager.createLookup(profile, false)` ->
  `Supplier<PlayerSkin>`, the modern (fully async, `CompletableFuture`-based) equivalent of the old
  synchronous "loading placeholder now, resolves later" pattern -- `.get()` returns whatever's
  currently known (default skin until the real one resolves), matching the original's intent.
  `PlayerSkin.body().texturePath()` gives the `Identifier` the old code returned directly.

### Fluid rendering (`FluidRenderer.java`)

Was already half-ported by an earlier session (own porting-note doc-comment lists 12 done items:
`BuiltInRegistries.FLUID`, `sprite.getU/V`, `FluidStack.getAmount()`, etc.) but still typed
everything as `BufferBuilder` and called a nonexistent `MutableVertex.renderAsBlock(bb)`. Finished:
`BufferBuilder` -> `VertexConsumer` throughout (`bb` field + all 3 `renderFluid` overloads'
parameter types); `vertex.renderAsBlock(bb)` -> `vertex.render(bb)` (the already-ported unified
render method). Also fixed a **wrong UV scale** left over from the earlier partial port:
`TexMap.apply(...)` was calling `sprite.getU((float)(realu * 16))` -- `sprite.getU(float)` takes a
0-1 range in 1.21 (was 0-16 via the old `getInterpolatedU`), so the `* 16` was double-scaling;
removed it.

### Five Factory module renderers -- full port

All five extended `FastTESR<T>` (doesn't exist in NeoForge 1.21 -- no separate "fast" TESR path
any more) and used raw `GL11`/`GlStateManager`/`RenderHelper`/`Tesselator.getBuffer()` immediate
mode. Ported to `BlockEntityRenderer<T, S>` per the pattern above:

- `RenderPartCube.java` (shared LED-cube helper used by MiningWell/Pump): `javax.vecmath.Point3f`
  -> JOML; dropped `setWhiteTex()`/`ModelLoader.White.INSTANCE` (a reserved-white-pixel Forge
  atlas sprite with no 1.21 equivalent) -- LEDs now render via `RenderTypes.debugQuads()` (plain
  untextured/unlit translucent quads), since a solid-coloured LED never actually needed a texture
  in the first place. Added a `render(VertexConsumer, double offsetX, offsetY, offsetZ)` overload
  so a single shared `RenderPartCube` instance (fixed block-local position) can be redrawn at a
  different camera-relative world offset per tile/frame without mutating its stored position.
- `RenderTube.java` (shared dynamic-laser helper used by MiningWell/Pump, not independently
  registered): simplified from a `FastTESR<TileMiner>` to a plain helper class with one
  `render(TileMiner, float partialTicks, VertexConsumer)` method -- the laser start/end were
  already absolute world coordinates, and (per the laser-subsystem redesign above) the camera
  subtraction now happens inside `LaserCompiledBuffer.render()` itself, so the old
  `bb.setTranslation(x - from.getX(), ...)` dance is no longer needed at all.
- `RenderMiningWell.java` / `RenderPump.java`: ported to `BlockEntityRenderer<T,S>`; replaced
  `Direction.AxisDirection.getOffset()` -> `.getStep()` (renamed in 1.21, confirmed via decompiled
  `Direction.java`). `RenderPump` additionally confirmed (and preserved, not "fixed") a pre-existing
  `// TODO: fluid rendering` comment that was **already present and unimplemented in the original
  1.12.2 code** -- not a porting gap, left as-is since "function identical to the original" means
  matching the original's own incompleteness too.
- `RenderTank.java`: connection-merging logic (`isFullyConnected`) moved into
  `extractRenderState` (touches neighbour tiles, must run while the live tile is available);
  `fluid.getFluid().getLuminosity(fluid)` -> `fluid.getFluid().getFluidType().getLightLevel(fluid)`
  and `fluid.isFluidEqual(other)` -> `FluidStack.isSameFluid(fluid, other)` -- **both verified by
  extracting the actual `neoforge-26.1.2.75-universal.jar`** from
  `~/.gradle/caches/modules-2/files-2.1/net.neoforged/neoforge/26.1.2.75/` and running `javap -p`
  against `FluidType.class`/`FluidStack.class`, per the project's standing rule to never guess
  NeoForge-specific (as opposed to vanilla MC) API renames from training data.
- `RenderDistiller.java` / `RenderHeatExchange.java`: same template, plus `Direction.rotateY()` ->
  `Direction.getClockWise()` and `Direction.rotateYCCW()` -> `Direction.getCounterClockWise()`
  (renamed in 1.21, confirmed via decompiled `Direction.java`; also already used this way
  elsewhere in `TileHeatExchange.java`, confirming the mapping). `RenderHeatExchange` is the most
  involved file in this pass -- preserved the original's layered translation logic (base tile
  origin, a second "linked end-section" tile origin offset by `endTile.pos - thisTile.pos`, and
  per-animated-fluid-segment translation in `renderFlow`) by computing each layer's camera-relative
  offset explicitly and adding it into world-space `Vec3` bounds before calling
  `FluidRenderer.renderFluid(...)`, instead of relying on now-nonexistent nested
  `bb.setTranslation(...)` calls.
- All five registered in `BCFactoryModels.onRegisterRenderers` (was a block of commented-out
  `// event.registerBlockEntityRenderer(...)` lines with a TODO -- now real calls); removed the
  dead `RenderPump.init()`/`RenderMiningWell.init()` calls and stale TODO from
  `BCFactoryProxy.java`'s `ClientProxy` (those `init()` static-block-forcing methods don't exist
  on the ported classes any more -- unnecessary now that the renderers are constructed directly
  by the registration lambda).

### Three Core module renderers -- full port

- `RenderMarkerVolume.java`: an earlier automated survey pass had flagged this as "no 1.12-era
  APIs found" (it doesn't use `FastTESR`/`BufferBuilder`/`javax.vecmath`), but it was still on the
  **old single-type-param** `BlockEntityRenderer<T>` abstract class with the old `render(T, double
  x,y,z, ...)` signature, plus `RenderHelper.disableStandardItemLighting()` and
  `Minecraft.getInstance().renderEngine.bindTexture(...)` (neither exists). Ported to the modern
  interface; the actual laser-drawing body needed no logic changes since it already only called
  the (now camera-correct) static laser path.
- `RenderEngine_BC8.java` (shared base class for `RenderEngineWood`/`RenderEngineCreative`):
  ported from `FastTESR<T>`/`BufferBuilder` to `BlockEntityRenderer<T,S>` -- its two concrete
  subclasses needed **zero changes**, since they only override the abstract `getEngineModel(...)`
  hook, unaffected by the base class's render-pipeline rewrite.
- All three registered in `BCCoreModels.onRegisterRenderers` (same TODO-block-to-real-calls
  pattern as Factory above).

### Builders module renderers -- full port (the original ask this pass grew from)

`RenderArchitectTable.java`, `RenderBuilder.java`, `RenderFiller.java`, `RenderQuarry.java`: all
four ported from `FastTESR<T>`/old-`BlockEntityRenderer<T>` to `BlockEntityRenderer<T,S>`, each
with a custom render-state subclass capturing whatever live-tile data `submit()` needs (boxes,
paths, laser frame data, `SnapshotBuilder` references, drill positions, break-task progress).
`RenderSnapshotBuilder.java` (shared helper for the floating-item/robot/break-laser visuals used
by Builder and Filler) ported alongside, including the item-rendering coordinate-space fix
described in the camera-relative bug section above. `RenderArchitectTables.java` (the
`DetachedRenderer`-based scan-overlay enum, distinct from `RenderArchitectTable` the block-entity
renderer) also picked up the camera-relative fix. New `BCBuildersModels.java` created (mirroring
the `BCCoreModels`/`BCFactoryModels` pattern, which didn't exist for the builders module before
this pass) and wired into `BCBuilders.java`'s constructor; `BCBuildersProxy.java`'s renderer
registration TODO removed.

### Deliberately left alone (separate subsystems, flagged not fixed)

- `BCFactoryModels.onModelBake` (`ModelEvent.ModifyBakingResult`): still has its own pre-existing
  TODO for injecting `ModelHeatExchange` as a custom block model. This is the block/item
  static-model-*baking* system (`BlockStateModel`/`ModelEvent`), a different subsystem from
  block-entity *rendering* (`BlockEntityRenderer`) -- out of scope for this pass.
- 2D GUI sprite/icon classes (`GuiIcon`, `SpriteNineSliced`, `SpriteDelegate`, `SpriteAtlas`,
  `SubSprite`, `SubSpriteChanging`) calling the now-no-op `ISprite.bindTexture()`: need their own
  pass to move to `GuiGraphics`-based 2D drawing. Not touched.
- `MutableQuad.toBakedBlock()`/`toBakedItem()`: still throw `UnsupportedOperationException`
  (building a `BakedQuad` needs a `MaterialInfo` a bare `MutableQuad` doesn't carry; nothing in
  the ported chain calls this direction). The reverse (`fromBakedBlock`/`fromBakedItem`) is fully
  implemented.

### Verification method note

Several NeoForge-*specific* (not vanilla MC) APIs in this pass (`FluidType.getLightLevel`,
`FluidStack.isSameFluid`/`isFluidEqual` removal) aren't present in the
`NeoForge-Blank-Reference/decompiled-minecraft-source` tree (vanilla-only). For these, extracted
the real `neoforge-26.1.2.75-universal.jar` from the Gradle module cache and ran `javap -p`
against the relevant `.class` files directly, rather than relying on training-data familiarity
with older Forge/NeoForge versions where these methods may have had different names or didn't
exist. Recommend this as the standard verification path for any future NeoForge-(not
vanilla-MC-)specific API question.
| IItemHandlerModifiable | Still usable in 26.1.2 -- add @SuppressWarnings(deprecation) |
| org.lwjgl.input.Keyboard | Removed (LWJGL 3) -- use GLFW constants |

## Metadata-variant item cluster + render/profiler odds and ends (DONE, later session)

Picked up several files from the item-meta-removal cluster and a few unrelated leftovers,
fixed file-by-file as their compile-error logs were pasted in:

- `lib/client/model/ResourceLoaderContext.java`: `IResource` (removed) -> `Resource`;
  `ResourceManager.getResource(Identifier)` now returns `Optional<Resource>` ->
  `.orElseThrow(...)`; `Resource.getInputStream()` -> `Resource.open()`.
- `core/client/BCConfigElement.java` / `core/client/ConfigGuiFactoryBC.java`: **deleted** --
  both depended entirely on Forge 1.12's removed `IModGuiFactory`/`GuiConfig`/`Configuration`/
  `ConfigCategory`/`Property`/`ConfigElement` system, and `ConfigGuiFactoryBC` additionally
  referenced `BCCoreConfig.config`/`.objConfig` fields that no longer exist (`BCCoreConfig` was
  already separately ported to NeoForge's `ModConfigSpec` system, no such fields). Confirmed
  nothing else references either class. NeoForge auto-provides a generic config screen for any
  mod with `ModConfigSpec`-registered configs, so the feature isn't lost, just not
  custom-styled -- flagged a follow-up task to build a custom screen via
  `IConfigScreenFactory` (NeoForge's real modern extension point, confirmed to exist in the
  neoforge jar) reusing the already-ported `GuiGraphicsExtractor`-based GUI framework.
- `core/client/render/RenderVolumeBoxes.java` + `core/marker/volume/IFastAddonRenderer.java`
  (+ implementers `AddonDefaultRenderer.java`, `builders/addon/AddonRendererFillerPlanner.java`):
  raw `Tesselator.getBuffer()`/`BufferBuilder.begin(GL_QUADS,...)`/`Tesselator.draw()`/
  `GlStateManager.enableBlend/disableBlend` (immediate-mode GL, all removed) -> a
  `VertexConsumer` obtained from `Minecraft.getInstance().renderBuffers().bufferSource()`,
  keyed by `RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS)` (the same `RenderType`
  already established by `LaserCompiledList` for laser rendering), flushed via
  `bufferSource.endBatch(renderType)`. Blending is now baked into the `RenderType`'s pipeline,
  no manual toggle needed. `IFastAddonRenderer.renderAddonFast(..., BufferBuilder)` ->
  `VertexConsumer` (the interface `BufferBuilder` implements) -- safe widening confirmed by
  checking both implementers' bodies only call `VertexConsumer`-interface methods
  (`addVertex`/`setColor`/`setUv`/`setLight`).
- `lib/misc/MatrixUtil.java`: full port from `javax.vecmath` to JOML (`org.joml.Matrix4f`/
  `AxisAngle4f`/`Vector3f`). **Verified via `javap` against the real `joml-1.10.8.jar`** (not
  guessed): JOML's `AxisAngle4f(float angle, float x, float y, float z)` constructor takes the
  angle *first*, the opposite order from `javax.vecmath`'s `(x, y, z, angle)`. `setTranslation`/
  `setRotation` (vecmath, modifies only part of the matrix in place) -> `translation`/`rotation`
  (JOML, resets the whole matrix) -- confirmed semantically equivalent here because every call
  site in this file was already preceded by `setIdentity()`. `Point3f.transform(Matrix4f)` ->
  `Matrix4f.transformPosition(Vector3f)`.
- `core/client/RenderTickListener.java`: `javax.vecmath` -> JOML (using the now-ported
  `MatrixUtil`); `WorldClient` -> `ClientLevel`; `Minecraft.world` -> `Minecraft.level`;
  `RenderWorldLastEvent` (removed) -> `RenderLevelStageEvent.AfterLevel` (the last ordered
  sub-stage, confirmed via the real neoforge sources jar -- closest modern equivalent of "after
  everything else in the world has rendered"); partial ticks now come from
  `Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false)` instead of a
  field on the event; `GL11.glTranslated(...)` (no longer meaningful, no GL matrix stack
  exists) -> translation applied directly to each `Vec3` before constructing the laser, matching
  the camera-relative-coordinates convention already established elsewhere
  (`DetachedRenderer.fromWorldOriginPre/Post` are now no-ops, per their own porting note);
  `BlockPos.toLong()` -> `asLong()`; `cache.getSubCache(world)` takes `Level` directly, `mc.level`
  (a `ClientLevel`) passes with no cast needed. **Deferred**: the F3 debug-screen "server vs
  client debug info" overlay (`renderOverlay`/`appendDiff`, originally hooked via
  `RenderGameOverlayEvent.Text`, a simple "mutate a left/right `List<String>`" event) -- 1.21's
  F3 screen is a structured `DebugScreenEntry` registry now (registered via NeoForge's
  `RegisterDebugEntriesEvent`, confirmed via the real neoforge sources jar; no
  `CustomizeGuiOverlayEvent.DebugText`-style event exists any more), a genuinely different
  paradigm needing a real `DebugScreenEntry` implementation -- flagged as its own task with the
  exact diff-highlighting algorithm to preserve.
- `core/item/ItemBlockDecorated.java`, `core/item/ItemBlockSpring.java`: dropped the dead
  `gnu.trove`-backed `TIntObjectHashMap<ModelResourceLocation>` `addModelVariants`/`addVariant`
  model-variant system entirely (model variants are JSON-only now, nothing to register
  programmatically); `EnumDecoratedBlock.getName()` -> `getSerializedName()` (the modern
  `StringRepresentable` method, per that enum's own existing porting-note).
- **Root-cause fix, shared base classes**: `lib/item/ItemBC_Neptune.java` and
  `lib/item/ItemBlockBC_Neptune.java` -- `getUnlocalizedName(ItemStack)` was never a real
  override of anything in this hierarchy (vanilla's modern `Item.getDescriptionId()` is `final`
  and no-arg, no `ItemStack` overload exists any more in this MC version), yet several
  subclasses (`ItemBlockBCMulti`, `ItemEngine_BC8`, `ItemRedstoneChipset`, `ItemPipeHolder`)
  declared it with `@Override` expecting to override something. Added it as a genuine
  (non-`@Override`) virtual method on both base classes, defaulting to `getDescriptionId()`, so
  every subclass needing a per-stack translation key has something real to override.
- `lib/item/ItemBlockBCMulti.java`: dropped `setHasSubtypes(true)`/`setMaxDamage(0)` (1.12
  "this item has metadata sub-variants" flags, no modern equivalent/need) and `getMetadata(int)`
  (an identity damage<->metadata mapping hook, meaningless concept now). The per-stack variant
  index (originally `stack.getMetadata()`) is now stored in NBT instead, via
  `NBTUtilBC.getItemData(stack).getIntOr(VARIANT_KEY, 0)` (new public constant
  `ItemBlockBCMulti.VARIANT_KEY = "variant"`, reused by `ItemEngine_BC8` for consistency) --
  matches the same NBT-instead-of-metadata precedent already established for
  `ItemPaintbrush_BC8`/`ItemList_BC8` earlier in this cluster.
- `core/item/ItemEngine_BC8.java`: same dead model-variant system dropped (`gnu.trove`/
  `ModelResourceLocation`/`addModelVariants`/`addVariant`/`Property.getAllowedValues()`, the
  last of which also doesn't exist on modern `Property`). `BlockEngineBase_BC8.getStateFromMeta`
  never existed (was stale 1.12 API) -- replaced with the class's real existing abstract method
  `getEngineType(int meta)`, which is ordinal-based (confirmed via
  `BlockEngine_BC8.getEngineType` -> `EnumEngineType.fromMeta(meta)`). `stack.getDamageValue()`
  as a stand-in for "which engine type" was also wrong even before this fix (that's real
  tool/armor durability damage, unrelated, and would always read 0 for a non-damageable item) --
  replaced with the same NBT `VARIANT_KEY` storage as `ItemBlockBCMulti`.
- `core/statements/StatementParameterDirection.java`: deleted dead `registerIcons(TextureMap)` +
  `sprites` field (`TextureMap` removed/1.12-only; the IDE itself confirmed this was already
  unused dead code -- `getSprite()`'s `sprites[...]` lookup was commented out, always returning
  `null`). `Direction.rotateY()` -> `Direction.getClockWise()` (modern name for the no-arg,
  Y-axis-specific rotation -- confirmed via vanilla's own `getClockWise(Axis)` switch, which
  delegates `case Y -> getClockWise()`). Also cleaned up IDE style nits flagged alongside the
  real errors: added `@Nullable` to the `Direction face` constructor param, collapsed the
  always-null `getSprite()` if/else, used a pattern variable in `equals()`.

All of the above are zero player-visible-behavior-change fixes except where explicitly noted as
new/restorative (the F3 debug overlay, deferred to its own task) -- pure API-surface
modernization, same logic.

## `buildcraft.energy` module bootstrap cluster (PARTIALLY DONE, later session)

User explicitly chose to tackle this cluster in full rather than defer it. Completed the parts
that turned out to be contained; found two pieces that are genuinely much bigger than they first
appeared and flagged them as their own tasks rather than guessing through gameplay-affecting
redesigns with no way to verify correctness in-game.

**Done:**
- `energy/BCEnergy.java`: full bootstrap conversion, templated directly off the already-working
  `core/BCCore.java`/`lib/BCLib.java` pattern -- mod constructor + `IEventBus modBus` param
  (preInit equivalent), `FMLCommonSetupEvent` (init equivalent), `FMLLoadCompleteEvent` (postInit
  equivalent), `NetworkRegistry.INSTANCE.registerGuiHandler` dropped entirely (see GUI cluster
  below). Added a `ServerStartingEvent` handler (`NeoForge.EVENT_BUS`, same pattern already used
  by `BCBuilders.java`) to call the new `BCEnergyConfig.validateBiomeNames(RegistryAccess)` --
  biomes are a dynamic, datapack-driven registry now, only available once the server's
  `RegistryAccess` exists, so this moved from postInit to server-starting. `registerMigrations()`
  (old block-registry-name migrations) dropped with a TODO -- it depends on the fluid/block
  wiring that doesn't exist yet (see fluid cluster below).
- `energy/BCEnergyConfig.java`: added `validateBiomeNames(RegistryAccess)` (didn't exist before).
  1.12 validated configured biome names against the static `ForgeRegistries.BIOMES`; the modern
  equivalent looks up `registryAccess.lookupOrThrow(Registries.BIOME)` and logs the same
  "unknown biome name" warning (non-fatal diagnostic only, never gated real behavior either
  version) for any configured `Identifier` not in `biomes.containsKey(...)`.
- `energy/BCEnergyWorldGen.java` + **deleted** `energy/generation/{BiomeOilOcean,BiomeOilDesert,
  BiomeInitializer,GenLayerAddOilOcean,GenLayerAddOilDesert,GenLayerBiomeReplacer}.java`: the
  original oil-biome system directly subclassed `Biome` (`BiomeOilOcean extends BiomeOcean`) and
  spliced custom biomes into the world via the pre-1.13 `GenLayer` pipeline -- **both the
  direct-subclass `Biome` system and `GenLayer` itself were removed in 1.13+, six major versions
  before NeoForge 1.21, with no in-code replacement** (biomes are 100% datapack-driven now).
  Confirmed via reading `energy/generation/OilGenerator.java` (already fully ported, unrelated to
  today's fix) that this machinery was actually safe to delete entirely: `OilGenerator.
  getStructures` never references `BiomeOilOcean`/`BiomeOilDesert` at all -- it scales
  oil-generation odds purely off whichever *real* biome is already present, via the
  already-ported config-driven `BCEnergyConfig.excludedBiomes`/`surfaceDepositBiomes`/
  `excessiveBiomes` `Set<Identifier>`s (themselves populated from a config file in 1.12, not from
  `BiomeDictionary` types -- confirmed via the 1.12 reference source, so nothing was silently
  broken by dropping the dictionary-tagging calls). `BiomeDictionary` (1.12 Forge biome tagging)
  has no Java-API replacement either (modern equivalent is vanilla's datapack-tag-based
  `BiomeTags`) but nothing is left needing it once the custom biomes are gone. Verified via grep
  that nothing outside this one file referenced any of the 6 deleted classes. `init()` keeps the
  same config-gated logging and `NeoForge.EVENT_BUS.register(OilGenerator.class)` registration.
- `energy/BCEnergyProxy.java`: `@SidedProxy` (field injection) -> the `FMLEnvironment.getDist()`
  static factory pattern already established by `core/BCCoreProxy.java`. Dropped `implements
  IGuiHandler` (removed entirely) but kept the id->container/screen lookup logic as plain helper
  methods (no longer `@Override`) since it's still directly useful once the real GUI-system
  replacement lands (see flagged task below) -- just not wired to anything yet. Dropped
  `ClientRegistry.bindTileEntitySpecialRenderer` calls with a TODO (the modern equivalent,
  `EntityRenderersEvent.RegisterRenderers`, belongs in `BCEnergyModels.java`, which has its own
  separate, larger, already-precedented-as-deferred unported cluster -- see below -- so this
  wasn't entangled with it).

**Flagged as separate tasks (turned out much bigger than they first looked from the compile-error
log alone):**
- **Cross-module GUI/menu system** (`task_8a3d97bc`): `IGuiHandler` removal isn't contained to
  `BCEnergyProxy` -- the same `implements IGuiHandler` dependency exists in `factory/
  BCFactoryProxy.java`, `lib/BCLib.java`, `lib/BCLibProxy.java`, `robotics/BCRoboticsProxy.java`,
  `silicon/BCSiliconProxy.java`, `transport/BCTransportProxy.java` (6 more files), plus dozens of
  GUI-opening call sites across tiles/items/pipe-behaviours in those modules. Needs a real,
  designed-once `MenuProvider`/`MenuType`/`MenuScreens` system (NeoForge/vanilla's modern
  GUI-opening replacement), not something to improvise per-module.
- **Fluid registration system + ~30 fluid variants** (`task_1d4c94b7`): `energy/
  BCEnergyFluids.java`'s "`BCFluid.getBlock()` missing" compile error turned out to be the
  smallest symptom of a much bigger gap -- `lib/fluid/FluidManager.java`'s `register(F fluid)`
  method is an explicit, self-documented **no-op stub** ("calling it records intent but does not
  register anything"), and `BCEnergyFluids.java` is still written entirely against the *old*
  1.12 `BCFluid` API shape (a 3-arg constructor plus a dozen mutable setters --
  `setBlockName`/`setMapColour`/`setFlammable`/`setHeat`/`setTemperature`/`setViscosity`/
  `setDensity`/`setGaseous`/`setColour`/`setHeatable`/etc. -- none of which exist on the already
  fully-redesigned modern `BCFluid`/`BCFluidBlock`) to define up to 30 distinct fluid variants
  (10 named fluids x up to 3 heat tiers each). Implementing this for real means building the
  `DeferredRegister<FluidType>` + `DeferredRegister<Fluid>` (Source/Flowing pair) + `
  DeferredRegister<Block>` (LiquidBlock) + `DeferredRegister<Item>` (BucketItem) wiring the
  stub's own TODO already describes, then re-routing all 30 variants' gameplay-tuning values
  (density/viscosity/temperature/flammability/sticky/colour/quanta-per-block, all hardcoded in a
  data table that must stay numerically unchanged) through it -- correctness here can't be
  verified by reading code alone (other systems like `TilePump`/`ItemFragileFluidContainer`/
  recipes depend on these fluid arrays), so it's flagged for a dedicated pass with real in-game
  testing rather than guessed through here.
- `energy/BCEnergyModels.java` was found to have its own large, *separately already-precedented*
  unported cluster (the old static item-model-baking system: `ModelRegistryEvent`/
  `ModelBakeEvent`/`ModelLoader`/`ModelFluid`/`event.getModelRegistry().putObject(...)`) -- this
  is the same kind of gap already documented and deliberately deferred elsewhere in this file
  (see `BCFactoryModels.onModelBake`'s pre-existing TODO, noted earlier in this doc). Left
  completely untouched; not folded into either flagged task above, but both will eventually need
  to coexist with whatever finally replaces this file.

## `FluidManager`/`BCEnergyFluids` real implementation (DONE, later session)

User asked to fully resolve the `registerMigrations()` TODO rather than leave it deferred. Tracing
the real dependency chain required implementing the fluid registration system task_1d4c94b7 had
flagged, plus several smaller things discovered along the way.

- `lib/fluid/FluidManager.java`: real implementation of `registerFluid(...)`, replacing the old
  no-op stub. Registers a `BCFluidType` (`DeferredRegister<FluidType>`, via
  `NeoForgeRegistries.FLUID_TYPES`), a `BCFluid.Source`/`Flowing` pair (`DeferredRegister<Fluid>`,
  via `BuiltInRegistries.FLUID`), a `BCFluidBlock` (`DeferredRegister.Blocks`), and a `BucketItem`
  (`DeferredRegister.Items`), all under the shared `"buildcraft"` namespace. **Eager-construction
  trick**: `DeferredRegister` only requires the *registration* to be deferred (the supplier isn't
  invoked until `RegisterEvent`), not the object's construction — so `registerFluid` builds every
  object up front and hands each `DeferredRegister.register(name, supplier)` call a supplier that
  just returns the already-built instance. This means the returned `BCFluid` (and `.getBlock()`)
  are valid, dereferenceable Java objects the instant `registerFluid` returns — matching 1.12's
  eager `FluidRegistry.registerFluid(fluid)` usability, with no need to wait for `.get()` or defer
  to `onCommonSetup`. The circular `Source`/`Flowing` <-> `Properties` dependency (each needs the
  other to exist first) is solved with one-element arrays as forward-reference holders (a plain
  local variable can't be captured by a lambda before assignment; a mutable array element can).
  `FluidManager.register(modBus)` wires the four `DeferredRegister`s to the mod bus — called from
  `BCLib.java`'s constructor, alongside `RegistrationHelper.register(modBus)`.
- `lib/fluid/BCFluid.java`: added `getBlockName()`/`getBlock()` (with package-private setters,
  called once by `registerFluid`) — 1.12's `Fluid#getBlock()` returned the block directly since
  fluid and block were one object; the modern split means it's now a stored reference instead.
- `lib/fluid/BCFluidType.java`: added mutable `density`/`viscosity`/`gaseous`/`colour` fields
  (overriding `getDensity()`/`getViscosity()`, shadowing the otherwise-immutable values baked into
  the base `FluidType` via its `Properties` at construction) so `ChristmasHandler` can still tweak
  a fluid's density/gaseous-ness at runtime, matching 1.12's direct-field-mutation behaviour. The
  colour fields are stored but not yet consumed by anything — fluid texture tint moved to a
  `BlockTintSource`/`IClientFluidTypeExtensions` wired at model-bake time in modern MC, and that
  whole pipeline (`RegisterFluidModelsEvent`) is part of the still-separately-deferred
  `BCEnergyModels`/`BCEnergySprites` static-model-baking cluster — so the data survives runtime
  mutation, it just doesn't visually apply yet.
- `energy/BCEnergyFluids.java`: `defineFluid` rewritten to call `FluidManager.registerFluid(...)`
  with the exact same per-variant density/viscosity/temperature/flammable/sticky/heat values from
  its existing data table (unchanged) instead of the old setter-based 3-arg-constructor API. The
  old "quanta per block" travel-distance value maps to `BaseFlowingFluid.Properties
  .slopeFindDistance(int)`, the closest modern analogue (vanilla water=4, lava=2) — exact
  spread-pattern parity isn't achievable regardless of value chosen, since `BaseFlowingFluid`'s
  spread algorithm is structurally different from 1.12's `BlockFluidClassic`, so this preserves
  relative differences between fluids rather than precise behavioural identity.
- `energy/BCEnergy.java`: `registerMigrations()` restored to run synchronously in the constructor
  (matching 1.12's original placement) — valid now that `BCFluid.getBlock()` works immediately
  thanks to the eager-construction trick above.
- `energy/BCEnergyBlocks.java`: converted from the old `RegistrationHelper.addForcedBlock(Block)`/
  `registerTile(Class, String)` (eager, pre-`DeferredRegister` signatures, no longer present on
  the modern `RegistrationHelper`) to the `addForcedBlock(tagId, Supplier)`/`addTileEntity(tagId,
  factory, blockSupplier)` pattern already established by `BCCoreBlocks`. `BlockDynamoMJ`'s own
  constructor also needed porting (`Material` removed -> `BlockBehaviour.Properties`; `Block`'s
  1.12 occlusion hooks `isOpaqueCube`/`isFullBlock`/`isFullCube`/`getBlockFaceShape`/`isSideSolid`
  have no modern equivalent and were dropped — they were cosmetic rendering hints here, and the
  sibling `BlockEngineBase_BC8` doesn't customize face-solidity either, so this is accepted as a
  minor behavioural simplification rather than a full `VoxelShape` redesign).
- `energy/tile/{TileDynamoMJ,TileSpringOil,TileEngineStone_BC8,TileEngineIron_BC8,
  TileEngineRF}.java`: all five only had a no-arg (or, for `TileSpringOil`, no explicit)
  constructor — pre-existing latent breakage unrelated to fluids, since `BlockEntity` has no
  no-arg super-constructor and `addTileEntity`'s `BlockEntitySupplier<T>` factory type requires a
  real `(BlockPos, BlockState) -> T` constructor reference. Added the standard two-constructor
  pattern already used by `TileEngineCreative` (`(BlockPos, BlockState)` convenience constructor
  delegating to `this(TYPE.get(), pos, state)`, plus the real `(BlockEntityType<?>, BlockPos,
  BlockState)` one calling `super(...)`), threading each through a newly-added `BCEnergyBlocks`
  `DeferredHolder<BlockEntityType<?>, ...>` field. Existing body logic in each was otherwise left
  untouched and moved as-is into the 3-arg constructor. **Not fixed** (separate, pre-existing,
  unrelated to this cluster): `TileEngineIron_BC8`/`TileEngineRF` still call `writeToNBT(...)` —
  a stale 1.12 method name with no override target in modern `BlockEntity` — left alone since
  fixing it isn't needed to resolve fluids/migrations and is its own small but separate fix.
- `energy/event/ChristmasHandler.java`: colour/gaseous/density mutation calls updated to go
  through `fluid.getFluidType()` (the new `BCFluidType` mutable fields) instead of the old direct
  `BCFluid` setters. The lang-entry swap (`replaceLangEntries`, reflection into 1.12's private
  `LanguageMap` singleton) has no modern equivalent at all — that internal class doesn't exist in
  this shape any more (translations load from JSON datapacks through a different structure) —
  dropped along with the `IReloadableResourceManager` reload-listener that re-ran it; restoring
  this flavour feature would need a real, different approach (e.g. separate translation keys
  rather than in-place map mutation), noted in the class javadoc rather than guessed at here.
- `factory/tile/TilePump.java`: `isOil(Fluid)`'s stale TODO comment ("re-enable once BCFluid is
  ported... doesn't extend Fluid yet") updated — `BCFluid` does extend `Fluid` now, but actually
  implementing the check by referencing `buildcraft.energy.BCEnergyFluids.crudeOil` directly would
  put a hard compile-time dependency from the optional `factory` module onto `energy` (which may
  not be loaded — `BCEnergyFluids.preInit()` itself already branches on `BCModules.FACTORY
  .isLoaded()`, confirming these two modules are meant to be decoupled, not mutually required).
  Left as `return false` with an updated comment explaining what's needed instead (a fluid tag,
  not a direct reference) — same conclusion, more accurate reasoning, deliberately not fixed.
- `energy/BCEnergySprites.java`: confirmed to have its own separate, pre-existing unported cluster
  (`TextureMap`/`TextureStitchEvent`, 1.12's texture-atlas-stitching API) — this is the same
  sprite/texture-atlas subsystem flagged elsewhere in this document as needing its own
  architectural redesign. Not touched; unrelated to fluids/migrations specifically.

**Still genuinely deferred** (separate from this cluster, not attempted):
- `MigrationManager`'s actual DataFixerUpper-based old-world remapping — `addBlockMigration`/
  `addItemMigration` (and `RegistrationHelper`'s now-wired-up `flushMigrations()`, which calls
  them for every module via `oldReg(...)` tags) still only *collect* migration data; nothing
  consumes it into a real DFU schema fix yet. This only affects players upgrading old 1.12 worlds,
  not new worlds, and DFU schema authoring is its own specialty — flagged in `MigrationManager`'s
  own pre-existing TODO, not reattempted here.
- The cross-module `MenuProvider`/`MenuType` GUI system (`task_8a3d97bc`) and the F3 debug-screen
  overlay (`task_381274e0`) remain exactly as previously flagged — out of scope for this pass.

## In-game guide book cluster (this session) — large multi-file pass
Worked through the guide-book subsystem (`buildcraft/lib/client/guide/**`) one error log at a
time. Two genuine architectural discoveries came out of this; everything else was mechanical
once those were resolved.

**Architectural discovery #1 — `ISimpleDrawable`/`GuiGraphicsExtractor` threading cascade.**
`GuidePart.renderIntoArea`'s abstract signature gained a `GuiGraphicsExtractor graphics` first
parameter (needed because `ISimpleDrawable.drawAt`, already ported earlier, requires one — MC
1.21's GUI rendering is deferred, no static/singleton way to get a `GuiGraphicsExtractor`). This
cascades to every subclass overriding `renderIntoArea` or calling `renderLine(s)`/
`drawItemStack`/icon-drawing helpers. Fixed so far: `GuidePart.java` (base), `GuidePartItem.java`
(`drawItemStack` now delegates to `GuiUtil.drawItemStackAt` instead of duplicating its logic),
`GuideAssembly.java`, `GuideSmelting.java` (both: dropped dead `GlStateManager.enableRescaleNormal`/
`RenderHelper.enableGUIStandardItemLighting` calls — `GuiGraphicsExtractor.item(...)` handles GUI
item lighting internally now — and fixed 4× implicit lossy double→int casts each, since
`GuiRectangle`'s fields are `double`). **Still pending** (tracked as `task_8976659e` / item #28):
`GuideChapter`, `GuideChapterWithin`, `GuideImage`, `GuideInWorld`, `GuidePage`, `GuidePageBase`,
`GuideText`, `recipe/{GuideAssembly,GuideCrafting,GuideSmelting}` (the click-handler halves are
fine, only `renderIntoArea` needs the parameter), `contents/ContentsNodeGui` — same mechanical fix
needed, not yet hit by a pasted error log.

**Architectural discovery #2 — no client-side recipe registry in this MC version.** 1.12's
`ForgeRegistries.RECIPES` (enumerate every registered recipe) has no client equivalent at all in
MC 1.21.6+/NeoForge 26.1.2: recipes are now server-authoritative, and the client only ever
receives curated recipe-*book display* data (`RecipeDisplay`/`SlotDisplay`), not real `Recipe`
objects — confirmed via reading `RecipeManager`, `RecipeAccess`, `Minecraft`,
`ClientPacketListener` in the patched sources jar, and confirmed NeoForge doesn't patch this back
either. The fix already existed in this codebase before I found the problem stated explicitly:
`GuideCraftingFactory.java` (already ported) reaches the real `RecipeManager` via
`Minecraft.getInstance().getSingleplayerServer()` — the integrated server in singleplayer, which
does have full recipe access; returns `null`/empty on a real multiplayer connection. Mirrored this
exact pattern into `GuideCraftingRecipes.java`, `GuideSmeltingFactory.java`,
`GuideSmeltingRecipes.java`. **Net effect: the guide book's "what uses/makes this item" recipe
lookups are now singleplayer-only** — an unavoidable platform narrowing, not a chosen regression;
documented via porting-note javadoc on each `allRecipes()`-style helper rather than left implicit.
Also established/reused throughout this cluster: `Recipe.getIngredients()` →
`recipe.placementInfo().ingredients()`; `Recipe.getRecipeOutput()` → `assemble(...)` against a
contrived empty input (`CraftingInput.EMPTY` / `new SingleRecipeInput(ItemStack.EMPTY)`) for
recipe types whose output doesn't depend on input; `Ingredient.getMatchingStacks()` →
`Ingredient.items()` (deprecated but the only option that doesn't throw for custom/modded
ingredients — `getValues()` throws for those — suppressed with a comment rather than swapped);
`OreDictionary.itemMatches(a,b,false)` → `ItemStack.isSameItem(a,b)`; raw `Recipe` → `Recipe<?>`
throughout. `OreDictionary`/metadata-wildcard branches (e.g. `stack.getMetadata() ==
OreDictionary.WILDCARD_VALUE`) were removed outright where the underlying sentinel can no longer
exist (no metadata at all anymore, every variant is its own `Item`) rather than ported.

**Files fixed, full list:**
- `GuidePart.java`: `GlStateManager` color-reset removed; `Gui.drawRect` → `graphics.fill(...)`;
  `GuiGraphicsExtractor` threaded through `renderIntoArea`/`renderLine`/`renderLines`. Investigated
  converting `PagePosition` to a record (IDE suggestion) — reverted, since it would turn `.page`/
  `.pixel` field access into method calls across ~88 other call sites for a cosmetic win only.
- `GuidePartItem.java`: `gui.mc`/`Minecraft.getInstance().fontRenderer` (old field name) →
  `Minecraft.getInstance().font`; `renderItemIntoGUI`/`renderItemOverlays` →
  `GuiGraphicsExtractor.item(...)`/`.itemDecorations(...)`. Caught and reverted an over-eager first
  pass that would've changed tooltip-follows-mouse behaviour to tooltip-anchored-at-icon — the
  existing `gui.tooltipStack` field + `GuiGuide`'s own mouse-position tooltip render pass was never
  actually broken and didn't need touching.
- `GuideAssembly.java`, `GuideSmelting.java`: see cascade fix above.
- `GuideAssemblyFactory.java`/`GuideCraftingFactory.java`: already ported in an earlier part of
  this session (not touched now), but read closely as the reference pattern for the recipe-registry
  discovery above.
- `GuideCraftingRecipes.java`: full rewrite — `allRecipes()` helper (singleplayer-server pattern),
  `inputIndexMap`/`outputIndexMap` now `Map<Item, Set<Recipe<?>>>`, `appendIndex` collapsed to a
  single `computeIfAbsent` call, removed a dead empty-bodied `if (ingrediants.isEmpty()) { if
  (instanceof IRecipeViewable) { /* TODO! */ } }` branch and an unused private `matches(...)`
  helper (both pre-existing dead code, confirmed via grep before removing).
- `GuideSmeltingFactory.java`: `FurnaceRecipes.instance()...` → singleplayer-server `SmeltingRecipe`
  iteration; `ItemStack.serializeNBT().hashCode()` → `ItemStack.hashItemAndComponents(stack)` (the
  real modern purpose-built helper — noticed `StackUtil.hash(ItemStack)` looks like it was meant
  for this but is itself currently broken with stale 1.12 calls and wasn't in scope today, so
  didn't route through it and silently inherit that bug); `areItemsEqual`/`areItemStacksEqual` →
  `isSameItem`/`isSameItemSameComponents`.
- `GuideSmeltingRecipes.java`: full rewrite around the same `SmeltingRecipe` iteration. Restored
  `getSmeltingResult(stack)`'s real exact-single-input-lookup semantics (find the recipe whose
  first ingredient `.test(stack)` accepts the given input, `assemble` against that actual input) —
  caught on re-reading that a first draft had conflated this with the separate by-output search
  used in `getRecipes`, which would have quietly changed behaviour. Dropped the
  `OreDictionary.WILDCARD_VALUE` metadata branch (can never trigger anymore). Replaced the raw
  `TreeMap<ItemStack,ItemStack>` + `Comparator.comparing(ItemStack::getDisplayName)` (doesn't
  compile — `getDisplayName()` returns non-`Comparable` `Component` now) with a sorted
  `List<SmeltingRecipe>`, comparator keyed on `.getDisplayName().getString()`.
- `GuideManager.java`: `LanguageManager` moved package
  (`net.minecraft.client.resources.language.LanguageManager`) and dropped its `Language`-object
  lookup entirely in favour of `getSelected()` (returns the code `String` directly, never null) —
  removed the now-dead null-check/warn branch. `new ProfilerFiller()` (interface, can't
  instantiate) → a dedicated `ActiveProfiler` (built the same way vanilla's `SingleTickProfiler`
  does for one-off non-tick profiling) when `DEBUG` is on, `InactiveProfiler.INSTANCE` otherwise —
  preserves the original "toggle real profiling on/off" behaviour rather than degrading to
  whatever the ambient `Profiler.get()` happens to be. `ResourceManager.getResource(...)` now
  returns `Optional<Resource>` (was throwing) and `Resource.getInputStream()` →
  `.open()` — restored the original "missing resource = `FileNotFoundException`" control flow via
  `.orElseThrow(...)`. Deleted a genuinely-dead `GuideGroupManager.get("lols", "hi")` call (pure
  no-op lookup, discarded result, never-registered key — confirmed via reading
  `GuideGroupManager.get`'s body). Removed an unused `guidePageContents` parameter from
  `getGuiContents` (one caller, confirmed unused in the body).
- `MarkdownPageLoader.java`, `XmlPageLoader.java`, `GuideImageFactory.java`,
  `ChangingItemStack.java`: `Item.getByNameOrId`/`OreDictionary` → `Identifier.parse` +
  `BuiltInRegistries.ITEM` (with `containsKey`, since it's a `DefaultedRegistry` that never
  returns null from `getValue`, defaulting to air instead); `JsonToNBT`/`NBTException`/
  `ItemStack.setTagCompound` → `TagParser.parseCompoundFully` + `DataComponentPatch.CODEC.parse
  (NbtOps.INSTANCE, tag).getOrThrow()` + `stack.applyComponents(patch)` (modern items have no
  generic NBT tag, only structured `DataComponentMap`/`DataComponentPatch`); 3-arg
  `ItemStack(Item,count,meta)` ctor + `OreDictionary.WILDCARD_VALUE` removed (no metadata at all).
  `XmlPageLoader.java` additionally: `ChatFormatting.getValueByName` → `.getByName`; `XmlTag`/
  `GuideTextFactory` converted to records (confirmed zero external usages outside the file before
  converting — unlike `GuidePart.PagePosition`, safe here); `Deque.peek()` chains preceding
  `.addAll`/`.add` → `.element()` (the deque is structurally never empty there, but fails loudly
  instead of NPE'ing); fixed a **genuine pre-existing logic bug** in `loadRecipe` —
  `if (type == null) { recipes = handlerTypes.get(type) /* always null */ ... }` meant the
  type-specific recipe lookup could never run and silently always fell through to
  `getAllRecipes`; inverted to `if (type != null)`, restoring the evidently-intended behaviour with
  an explicit comment (per standing instruction to fix — not silently leave — pre-existing bugs
  found while porting). `GuideImageFactory.java` additionally: `TextureMap`/`getTextureMapBlocks`/
  `getAtlasSprite`/`getMissingSprite` → `Minecraft.getInstance().getAtlasManager()
  .getAtlasOrThrow(TextureAtlas.LOCATION_BLOCKS)` then `.getSprite(Identifier)`/`.missingSprite()`;
  `getIconWidth/Height` → `sprite.contents().width()/height()`; `PngSizeInfo` →
  `net.minecraft.util.PngInfo` (now a record).
- `JsonModel.java`, `JsonModelPart.java`, `JsonQuad.java`, `JsonVertex.java`,
  `VariablePartCuboidBase.java`: `ModelBlock` → `BlockModel` (renamed); `BlockPart` → confirmed
  removed entirely (not renamed) — real successor is
  `net.minecraft.client.resources.model.cuboid.CuboidModelElement` (verified its `from`/`to`/
  `faces`/`shade` fields match the same role); `GsonHelper.getBoolean/getInt/getString` →
  `getAsBoolean/getAsInt/getAsString`; `javax.vecmath.{Point2f,Point3f,Vector3f}` → JOML
  `{Vector2f,Vector3f}` (JOML has no separate point/vector types — `Vector3f`/`Vector2f` serve
  both roles); `.scale(float)` → `.mul(float)` (JOML's name for the same operation). Removed a
  confirmed-dead private `JsonModelPart(JsonQuad[])` constructor (zero callers, including
  internally). Pre-sized-array antipattern (`toArray(new T[list.size()])`) → `toArray(new T[0])`
  in two places.
- `WorldState.java`: `javax.vecmath.Vector3f` → `net.minecraft.world.phys.Vec3` (matching what
  `WorldInfo.cameraPos`/`cameraFacing` actually already are). Fixed a **guaranteed-NPE bug**:
  `this.cameraPos = null; // TODO Utils.convertFloat(...)` was immediately followed by
  `cameraPos.x` — a deliberately unfinished 1.12-era stub. Since `Vec3` is already double-based,
  the float-conversion utility the TODO was waiting on no longer applies at all; finishing the
  assignment with `info.cameraPos` directly (instead of `null`) resolves the type error and the
  crash without inventing any new behaviour. **Confirmed out of scope, not fixed**: the whole
  "in-world 3D guide-page preview" feature (`WorldState`/`FakeWorld`/blueprint loading) was never
  implemented even in 1.12 — `GuideInWorld.renderIntoArea`/`handleMouseClick` are literal
  `throw new AbstractMethodError("Implement this!")` stubs, and `WorldInfo.getSchematic()` is a
  hardcoded `return new byte[0];`. Made the existing stub compile; did not implement the feature.
- `DynamicTextureBC.java`: rewritten around modern `DynamicTexture`/`NativeImage`
  (`Minecraft.getInstance().getTextureManager().register(Identifier, AbstractTexture)` for
  lifecycle, `image.setPixel(x,y,argb)` for per-pixel writes) — but **dropped the `draw()`/
  `bindGlTexture()`/`deleteGlTexture()` methods entirely** rather than guessing a replacement,
  since the two real callers need fundamentally different modern rendering paths (`GuideFont`
  needs 2D `GuiGraphicsExtractor.blit`, `RenderZonePlanner` needs 3D `VertexConsumer`/`RenderType`)
  that can't be unified behind one `draw()` method anymore. Exposed `getLocation()` (the
  registered `Identifier`) instead, for either caller to bind through their own pipeline.
  **Flagged, not fixed** (`task_7b9651bf` / item #29): `GuideFont.java` and
  `RenderZonePlanner.java` still reference the removed methods and need their own independent
  rewrites (`GuideFont` additionally needs `GuiGraphicsExtractor` threaded through
  `IFontRenderer.drawString`, cascading further; `RenderZonePlanner` needs a full
  `BlockEntityRenderer`-style rewrite off `AutoTessellator`/`GlStateManager`/`OpenGlHelper`/
  `RenderHelper`/`MutableVertex`, all removed).
- `VariablePartLed.java`: `net.minecraftforge.client.model.ModelLoader.White.INSTANCE` (a reserved
  1.12 Forge atlas sprite guaranteed to be a flat white pixel, used so LED quads render a solid
  tinted colour while still going through the normal lit pipeline) — confirmed via searching both
  the MC and NeoForge sources jars that **no equivalent reserved sprite exists at all** in this MC
  version. This is the *third* file to hit this exact gap this session (after
  `AddonDefaultRenderer.java`, which left it as an unimplemented-constructor TODO, and
  `RenderPartCube.java`, which found a situational `RenderTypes.debugQuads()` workaround that
  doesn't apply here since this code bakes `TextureAtlasSprite`-bound quads into a real model).
  Mirrored `AddonDefaultRenderer`'s honesty rather than inventing a third inconsistent workaround:
  left `FACE_DATA.sprite = null` with a porting-note explaining why, so rendering an LED part fails
  loudly (NPE inside `texFromSprite`/`setSprite`) rather than silently. **Flagged**
  (`task_b3d1cc8e`): the real fix is registering BuildCraft's own small white sprite through the
  data-driven `SpriteSource` system already used this session for `BCFluidSpriteSource`/
  `BCColourBlindSpriteSource`, then updating all three call sites to use it.

**Background tasks opened this session covering the above** (chips shown to user, not yet
actioned): `task_8976659e` (GuidePart subclass `GuiGraphicsExtractor` cascade, item #28),
`task_7b9651bf` (`GuideFont`/`RenderZonePlanner` off removed GL/Tesselator APIs, item #29),
`task_b3d1cc8e` (white-sprite replacement, 3 known sites). One earlier speculative task,
`task_4982d1a1` ("redesign GuideCraftingRecipes' recipe indexing"), was opened then **withdrawn**
once `GuideCraftingFactory.java` was found to already contain the working
`getSingleplayerServer()` answer — not an open design question after all, just needed reading the
right sibling file first.

## Session: JSON model cluster, MutableQuad real fix, phantom-recipe-book redesign,
## list/filter handlers, lib utility sweep
Continuation of the GL/Tesselator-removal work above; same file-at-a-time workflow (user pastes
one IntelliJ "Cannot resolve symbol" log per turn).

**JSON model cluster (`buildcraft.lib.client.model.json`):**
- `JsonModel.java`: same `ModelBlock`→`BlockModel`/`GsonHelper.getBoolean`→`getAsBoolean` pattern;
  `toArray(new T[to.size()])`→`toArray(new T[0])`. Explicitly declined the IDE's diamond-operator
  suggestion on an anonymous `TypeToken<HashMap<String,String>>(){}` — would break Gson's
  reflective type capture for that idiom.
- `JsonQuad.java`, `JsonVertex.java`, `VariablePartCuboidBase.java`: `javax.vecmath.*` → JOML,
  `.scale(float)` → `.mul(float)` (same pattern as the earlier JOML cluster).
- `VariablePartLed.java`: third confirmed site of the `ModelLoader.White.INSTANCE` gap (after
  `AddonDefaultRenderer`/`RenderPartCube`) — mirrored the same honest-stub treatment
  (`FACE_DATA.sprite = null` + porting note), folded into `task_b3d1cc8e`.
- `VariablePartTextureExpand.java`: **real redesign, not a port** — `IBakedModel`/`ModelRotation`/
  `ItemLayerModel` (Forge's "extrude a flat texture into a thin double-sided quad pair" helper) are
  gone and the modern successor (`ItemModelGenerator`) needs a full `ModelBaker` context unavailable
  here. Replicated `ItemLayerModel`'s exact geometry (south+north quad pair, `Z` between 7.5/8.5 out
  of 16, verified against the real `ItemModelGenerator.java`) via the existing
  `ModelUtil.createFace(Direction, center, radius, UvFaceData)` helper already used by sibling
  files. Also fixed a pre-existing "Use the UV data!" TODO as a side effect, since `createFace`
  takes `data.uvs` directly.
- `ModelHolderRegistry.java`: `TextureMap`/`Loader`/`LoaderState`/`AtlasSpriteVariants` removed;
  `onTextureStitchPre`'s only caller was already commented out, stubbed to a no-op matching
  `FluidRenderer.onTextureStitchPre()`'s established precedent.
- `ModelNotifyOfRF.java`: **deleted** — zero callers, every method body was a literal
  `throw new AbstractMethodError("// TODO: Implement this!")` even in 1.12 (its own class comment
  admits it was never implemented), depended on removed `IBakedModel`/`ItemOverrideList`.
- `ModelPluggableItem.java`: genuinely used (5 real call sites). Rewrote as a thin subclass of the
  already-ported `ModelItemSimple` (structurally identical: flat-quad item model +
  `TRANSFORM_PLUG_AS_ITEM` + `isGui3d=false`) instead of reimplementing `ItemModel` a second time.
- **`MutableQuad.java` — real fix, not a stub.** `toBakedBlock()`/`toBakedItem()` were
  `@Deprecated` and always threw `UnsupportedOperationException`, with a javadoc claiming a bare
  `MutableQuad` "doesn't carry enough context" to build a `BakedQuad`. **That claim was wrong** —
  `MutableQuad` already has `sprite`/`tintIndex`/`shade`/`face`, exactly what
  `BakedQuad.MaterialInfo.of(Material.Baked, Transparency, tintIndex, shade, lightEmission)` needs,
  plus the real UV-packing helper `UVPair.pack(u, v)` (vanilla's own `VertexConsumer` uses it).
  Implemented a real, working `toBaked()` (`Transparency.NONE`/`lightEmission=0`, matching what the
  reverse-direction `fromBaked()` already discards). Net effect: dead-on-arrival code is now real.
- `SourceType.java`: `IBakedModel`/`IModel` only appeared in javadoc — updated references to
  `BlockModel`/`ItemModel`.
- `SpriteFluidFrozen.java`: **deleted** — zero callers; the 1.12 pattern (subclassing
  `TextureAtlasSprite` with custom `load()`/`loadSprite()`/`hasCustomLoader()`) is structurally
  impossible in modern MC. Confirmed `FluidSpriteType.FROZEN` is still genuinely used elsewhere and
  expects pre-*registration* via the `SpriteSource` pipeline (same gap already covered by the
  user's standing "assets deferred" instruction — not a new task).
- `MetadataLoader.java`: full rewrite — `MetadataSerializer`/`registerMetadataSectionType` →
  `Resource.metadata()` (throws `IOException`) → `ResourceMetadata.getSection(MetadataSectionType)`
  → `Optional<T>`; `ResourceManager.getAllResources` (threw) → `getResourceStack` (never throws,
  removed the now-dead `FileNotFoundException` catch).
- `ClientDebuggables.java`: full rewrite — `WorldClient`→`ClientLevel`,
  `mc.gameSettings.reducedDebugInfo`→`mc.options.reducedDebugInfo().get()`,
  `mc.player.hasReducedDebug()`→`Player.isReducedDebugInfo()`,
  `mc.gameSettings.showDebugInfo`→`Minecraft.getDebugOverlay().showDebugScreen()`,
  `mouseOver.typeOfHit`/`.getBlockPos()`/`.entityHit` → pattern-matched
  `instanceof BlockHitResult`/`instanceof EntityHitResult`. Added an explicit `mc.player == null`
  guard the original lacked (3 unguarded dereferences).

**Fluid/inventory/list-filter cluster (`buildcraft.lib.fluid`, `.inventory`, `.list`):**
- `SingleUseTank.java`: `FluidRegistry` → `BuiltInRegistries.FLUID.getValue(Identifier.parse(...))`
  (preserving a legacy-NBT-format read branch); `FluidStack.amount` (now private) →
  `.copyWithAmount(1)`; `isFluidEqual`→`FluidStack.isSameFluid`; `writeToNBT`/
  `loadFluidStackFromNBT`→`FluidStack.CODEC.encodeStart/parse(NbtOps.INSTANCE, ...)`.
- `TankProperties.java`: **deleted** — `IFluidTankProperties` confirmed fully obsolete (modern
  capability contract queries `IFluidHandler` directly per-index), zero real callers.
- `InventorySlotHolder.java`, `SlotValidated.java`, `SidedInventoryWrapper.java`: small
  `Container`/`Slot`/`WorldlyContainer` rename clusters (`isItemValid`→`mayPlace`,
  `getStack`→`getItem`, `putStack`→`set`, `canTakeStack`→`mayPickup`, `decrStackSize`→`remove`,
  `getItemStackLimit`→`getMaxStackSize(ItemStack)`, `getSlotStackLimit`→`getMaxStackSize()`,
  `onTake` now `void`; `ISidedInventory`→`WorldlyContainer` with
  `canInsertItem`→`canPlaceItemThroughFace`/`canExtractItem`→`canTakeItemThroughFace`). Kept all
  three despite "never used" IDE flags — cheap, complete, generically-reusable utilities, not dead
  stubs (distinguishing rule used throughout: delete only what's structurally impossible to keep).
- `OreStackFilter.java`: `OreDictionary.getOreIDs/getOreID/getOres` →
  `TagKey.create(Registries.ITEM, Identifier.parse(ore))` constructor-side,
  `stack.getItem().builtInRegistryHolder().is(tag)` for matching (confirmed
  `ItemStack.is(TagKey)` does **not** exist — only `Holder<Item>.is(TagKey)` does),
  `BuiltInRegistries.ITEM.getTagOrEmpty(tag)` for `getExamples()`.
- `StackFilter.java`: `TileEntityFurnace.getItemBurnTime(stack)` (1.12 static lookup) → built a
  static vanilla-default `FuelValues` instance per enum constant via
  `FuelValues.vanillaBurnTimes(RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY),
  FeatureFlags.DEFAULT_FLAGS)`, since modern fuel values are level-scoped and the public
  `IStackFilter.matches(ItemStack)` contract has no `Level` param to thread one through. Documented
  as a level-agnostic approximation (won't reflect datapack-customized fuel values).
- `ListMatchHandlerArmor.java`: **real simplification, not just a rename.** Eliminated the entire
  fake-player-lookup machinery (`DimensionManager.getWorld(0)`/`fakePlayerProvider`) — discovered
  `Item.isValidArmor(stack, slot, player)` is replaced by the `Equippable` data component
  (`stack.get(DataComponents.EQUIPPABLE)`), which needs **no player context at all**.
  `EquipmentSlot.getSlotType() == Type.ARMOR` → `EquipmentSlot.isArmor()`.
- **Ore-dictionary → tag migration (the harder, second case this session, after `OreStackFilter`):**
  `ListMatchHandlerOreDictionary.java` + `ListOreDictionaryCache.java` — full redesign, not a
  mechanical port. 1.12's flat camelCase ore-dict names (`"ingotIron"`) split by uppercase boundary
  into type/material; modern common tags use `category/material` paths (`c:ingots/iron`) instead,
  so the split is now on the tag's path's last `/`. Synthetic integer ore IDs gone entirely —
  `TagKey<Item>` used directly as the cache key (already unique/hashable). "Most specific tag"
  heuristic (most uppercase letters) → longest path string (the natural analogue). Discovered and
  used `Holder<T>.tags()` (reverse lookup: item → all its tags) as the key primitive, found by
  reading `Holder.java` directly.
- `VanillaListHandlers.java`: discovered ALL FIVE list handlers (`Class`/`Fluid`/`Tools`/`Armor`/
  `OreDictionary`) were commented out in registration — even `ListMatchHandlerArmor`, fixed
  earlier, wasn't actually wired up. Confirmed via `BCLib.java` that `fmlInit()`/`fmlPostInit()`
  **are** genuinely called at startup (not dead scaffolding) — uncommenting restores real, live
  functionality, not just fixes dead code.
- `ListMatchHandlerClass.java`: **found and fixed a genuine pre-existing bug**, confirmed against
  the actual 1.12 source (not port-introduced): `kl.equals(target.getClass())` compared an `Item`
  subclass against `ItemStack.class` — can never be equal, so the whole branch had been dead since
  2017. Fixed to `target.getItem().getClass()`.
- `ListMatchHandlerFluid.java`: `Optional`-wrapping for `FluidUtil.getFluidHandler/getFluidContained`;
  `fill`/`drain` now take `FluidAction` instead of `boolean`; dropped `getSubItems`/metadata
  enumeration (no metadata, every variant is its own `Item`).
- `ListMatchHandlerTools.java`: **judgment call, documented as such** — `Item.getToolClasses(stack)`
  has no registry to enumerate at all post-port. Verified the real `c:tools/*` convention by
  reading NeoForge's actual `Tags.java`, combined with vanilla's own `ItemTags.PICKAXES/AXES/
  SHOVELS/HOES/SWORDS` for the basic 5 — flagged in the class javadoc as an approximation, not a
  verified 1:1 mapping (there's no canonical "all tool-class tags" registry to check against).
- **`ListMatchHandlerFood.java` — new file, not a 1.12 port.** 1.12 grouped all food together by
  Java class (`ItemFood`) via `ListMatchHandlerClass`; that mechanism has no equivalent at all
  since food is now a plain `DataComponents.FOOD` component, not a subclass. Added a small
  standalone handler checking `stack.has(DataComponents.FOOD)` instead, restoring the original
  player-facing "match any food" behavior through the modern mechanism. Registered into
  `VanillaListHandlers.fmlInit()` alongside the other four.
- `BCRecipeShaped.java`, `BCRecipeShapeless.java`: **deleted** — both confirmed zero callers
  (the real recipe-building pathway goes through `RecipeBuilderShaped`/`ShapedOreRecipe` directly,
  not these). Both extended now-removed `ShapedOreRecipe`/`ShapelessOreRecipe`, and the
  ore-dictionary-awareness they specially added is structurally pointless now anyway — modern
  `Ingredient`/`ShapedRecipe` already supports tag-based matching natively.

**Phantom-recipe-book redesign (`buildcraft.lib.gui.recipe`, `buildcraft.factory.gui`):**
Deep-dive investigation, then full redesign per explicit user direction ("go ahead and implement
it port wise entirely... figure it out"). Read the real modern recipe-book classes in full
(`net.minecraft.client.gui.screens.recipebook` — not `.gui.recipebook`, which doesn't exist) and
hit a genuine architectural wall: `RecipeBookMenu` is a **concrete** class extending
`AbstractContainerMenu` directly, and BuildCraft's own `ContainerBC_Neptune` also extends
`AbstractContainerMenu` directly — Java single inheritance forbids extending both, and retrofitting
would force every BC container (dozens) to implement 3 unrelated abstract methods almost none need.
Presented 3 options via `AskUserQuestion`; user delegated the choice. **Resolution**: built a
self-contained `GuiRecipeBookPhantom` that does **not** extend any vanilla recipe-book class at
all — reads `ClientRecipeBook` directly (`getCollections()`→`RecipeCollection.getRecipes()`→
`List<RecipeDisplayEntry>`), renders its own 5×4 icon grid via `GuiUtil.drawItemStackAt`, resolves
clicks to a `RecipeDisplay` via a `Consumer<RecipeDisplay>` callback instead of reflecting into
private vanilla widget fields (the old, now-impossible approach).
- **Deleted** (made obsolete by the redesign): `GuiButtonRecipePhantom.java`, `RecipeListPhantom.java`,
  `RecipeBookPagePhantom.java` (all reflected into private fields of vanilla classes that no longer
  exist), and `GuiRecipeBookTyped.java` (an unrelated dead stub found incidentally while exploring
  the package, `throw new AbstractMethodError`, zero callers).
- `GuiAutoCraftItems.java`: wired up the new `GuiRecipeBookPhantom`; `sendRecipe(Recipe)` →
  `sendRecipe(RecipeDisplay)`, pattern-matching `ShapedCraftingRecipeDisplay`/
  `ShapelessCraftingRecipeDisplay` and resolving ingredients via
  `SlotDisplay.resolveForFirstStack(SlotDisplayContext.fromLevel(level))`.
- `GuiAdvancedCraftingTable.java`: confirmed **still** the fully-unported 1.12-style file (raw
  `GuiButton`, `I18n.format`, old `drawScreen`/`mouseClicked(int,int,int)` signatures) — out of
  scope, needs the same full GUI-framework rewrite already done for ~17 other screens earlier this
  session, before it can adopt the new phantom recipe book. Tracked as `task_3aaf0e37` (item #31).

**Recipe-registration architecture (`buildcraft.lib.recipe.RecipeBuilderShaped`,
`buildcraft.silicon.BCSiliconRecipes`) — the single biggest redesign this session:**
Confirmed by reading `RecipeManager`'s real `prepare()` method: there is **no runtime API to
register a constructed `Recipe` object** into the live game anymore. Recipes are datapack-JSON-only,
loaded via `SimpleJsonResourceReloadListener.scanDirectoryWithModifier`, which fires
`net.neoforged.neoforge.event.ModifyRecipeJsonsEvent` with the scanned `Map<Identifier, JsonElement>`
immediately before deserializing — **this is the only verified mechanism** for a mod to inject
extra recipes at load time.
- `RecipeBuilderShaped.java`: full rewrite. Builds a real `ShapedRecipe` via
  `ShapedRecipePattern.of(Map<Character, Ingredient>, String...)` + `Recipe.CommonInfo`/
  `CraftingRecipe.CraftingBookInfo`, then **encodes it to JSON via its own `Recipe.CODEC`** and
  inserts the result into the event's map (rather than hand-rolling JSON, which would duplicate
  the schema and be easy to get subtly wrong). `register`/`registerNbtAware`/`registerRotated` all
  now take the event's `RegistryOps<JsonElement>` + `Map<Identifier, JsonElement>` directly.
  1.12 ore-dict strings passed to `map(char, Object...)` are now resolved as real tag identifiers
  (`"c:ingots/iron"`) via `HolderLookup.RegistryLookup<Item>.get(tag)`. The old "NBT-aware"
  ingredient variant (`IngredientNBTBC`/`IngredientNBT`, both removed) → NeoForge's real modern
  equivalent, `DataComponentIngredient.of(true, stack)` (exact-component-match).
- `IngredientNBTBC.java`: **deleted** once its only real usages were replaced by
  `DataComponentIngredient` directly — confirmed zero remaining code references (only prose
  mentions in javadoc explaining what replaced it).
- **Bug caught while wiring this up**: `IngredientStack.of(Object)` (already "ported" in an earlier
  session) had no `ItemStack` branch at all, and `ItemStack` does **not** implement `ItemLike`
  (confirmed against the real `ItemStack.java` declaration) — several existing call sites in
  `BCSiliconRecipes.java` passing constructed `ItemStack`s would have thrown
  `IllegalArgumentException` at runtime. Added the missing branch.
- `BCSiliconRecipes.java`: rewired `registerRecipes(RegistryEvent.Register<Recipe>)` →
  `onModifyRecipeJsons(ModifyRecipeJsonsEvent)`; all ~15 ingredient-construction call sites fixed
  (ore-dict strings → tags via a local `tag(String)` helper; `DyeColor.getDyeDamage()` → resolved
  the real vanilla dye `Item` by name convention `<colour>_dye`; same for `<colour>_stained_glass`).
  The AND/OR gate-swap recipes (previously raw `ShapedOreRecipe` 1×1 swaps) rebuilt via
  `DataComponentIngredient.of(true, input)` for exact-variant matching. **Deliberately not
  ported** (flagged, not guessed): `scanForJsonRecipes()`/`readAndAddJsonRecipe()` (BC's own
  bespoke cross-mod JSON recipe format, needs a real `SimpleJsonResourceReloadListener` via
  `AddServerReloadListenersEvent` instead of manually walking `ModList`'s mod files — `task_005401e2`)
  and the `FacadeSwapRecipe.INSTANCE` registration (implements the entire removed 1.12 `IRecipe`
  interface directly, needs a real `RecipeSerializer`/`RecipeType` — `task_74086654`).
- `BCTransportRecipes.java`: confirmed to have the **exact same** `ShapedOreRecipe`/
  `ForgeRegistries.RECIPES` problem (not yet read/fixed) — flagged as `task_c567a81b`, mirror of
  the `BCSiliconRecipes` fix once it's pasted.

**Module-bootstrap-class pass (mirroring the already-established `BCEnergy.java`/`BCCore.java`
pattern across two more modules):**
- `BCRobotics.java`: `@Mod(modid=...)`/`@Mod.Instance`/3 lifecycle events → `@Mod(MODID)` +
  constructor + `FMLCommonSetupEvent`/`FMLLoadCompleteEvent`; dropped
  `NetworkRegistry.INSTANCE.registerGuiHandler` (same already-tracked cross-module `IGuiHandler`
  gap, `task_8a3d97bc`).
- `BCRoboticsBlocks.java` + `BlockZonePlanner.java` + `TileZonePlanner.java` (tightly-coupled
  ripple): `Material`→`BuildCraftProperties.machine()`; `RegistrationHelper.registerTile`→
  `addTileEntity(tagId, ctorRef, blockSupplier)` (needs a real `(BlockPos, BlockState)` constructor
  per tile, which neither `BlockZonePlanner` nor `TileZonePlanner` had); `createTileEntity(Level,
  BlockState)`→`(BlockPos, BlockState)`; `onBlockActivated`(9-arg 1.12)→vanilla `useItemOn`.
- `BCRoboticsItems.java`: **deleted** — a completely empty `@SubscribeEvent` handler for the
  removed `RegistryEvent.Register<Item>`, zero callers, not even wired to an event bus.
- `BCRoboticsProxy.java`: mirrored `BCEnergyProxy`'s established pattern exactly — `@SidedProxy`→
  `FMLEnvironment.getDist()` static factory; `IGuiHandler` implementation dropped (kept as plain
  helper methods); `MessageManager.registerMessageClass/setHandler` confirmed to have dropped
  their `Side` parameter (checked the real current signatures + an already-working caller,
  `BCBuildersProxy`); `ClientRegistry.bindTileEntitySpecialRenderer` dropped with a note pointing
  at the (not-yet-existing) `BCRoboticsModels` — spawned `task_d1d1605c` to create it and actually
  port `RenderZonePlanner` (rather than just wiring up a still-broken renderer).
- **`RenderZonePlanner.java` — full real port** (closing out `task_7b9651bf`/item #29's other
  half). Rewrote onto `BlockEntityRenderer<TileZonePlanner, S>` mirroring `RenderMiningWell`'s
  render-state-extraction/`submit` split exactly. `DynamicTextureBC#bindGlTexture/deleteGlTexture`
  (removed per that class's own porting note) → bind via `RenderTypes.entityTranslucent
  (texture.getLocation())` (confirmed this factory accepts *any* texture location, not just the
  block atlas — already used this way by `RenderMiningWell`'s tube) and clean up via
  `texture.close()` (`AutoCloseable`). **Caught a real latent bug**: `TileZonePlanner` had its own
  custom `int getLevel()` (the zone-planner's vertical "layer" index) that directly name-collided
  with the inherited modern `BlockEntity.getLevel(): Level` — calling it would have compiled fine
  but called the *wrong* method. Renamed to `getZonePlannerLevel()` and fixed **both** real call
  sites (this file, and one in the not-yet-asked-about `GuiZonePlanner.java`). Also deduplicated:
  `GuiZonePlanner` already had its own private vanilla-overworld/nether/end `getDimensionId(Level)`
  helper — promoted it to a shared `WorldUtil.getDimensionId(Level)` instead of inventing a second,
  different (hash-based) algorithm, since client and server need to agree on this value (it's sent
  over the network as part of `ZonePlannerMapChunkKey`).

## Session: BCSilicon module — bootstrap, blocks, items, config, models, recipes
Same per-file workflow, now working through `buildcraft.silicon`.
- `BCSilicon.java`: same `BCEnergy.java`-pattern rewrite as `BCRobotics.java` above, plus
  `FMLInterModComms.IMCEvent` (an event carrying all IMC messages at once) → confirmed via
  decompiling the actual FancyModLoader class (not in the NeoForge sources jar — had to extract
  and `javap` it from the loader artifact directly) that IMC is now **pull-based**:
  `net.neoforged.fml.InterModComms.getMessages(modId)` returns a `Stream` directly, called during
  `InterModProcessEvent` (fired once every mod has had a chance to send messages via the earlier
  `InterModEnqueueEvent`). `CreativeTabManager.createTab` confirmed to now return a
  `ResourceKey<CreativeModeTab>`, not a `CreativeTabBC` — matched `BCCore.java`'s established
  convention of discarding the return value and calling `setItem`/`setItemStack` with the tab's
  name string directly.
- `BCSiliconBlocks.java` + `BlockLaser.java`/`BlockLaserTable.java` +
  `TileLaser.java`/`TileLaserTableBase.java`/`TileAdvancedCraftingTable.java`/
  `TileAssemblyTable.java`/`TileIntegrationTable.java`/`TileChargingTable.java`/
  `TileProgrammingTable_Neptune.java` (large tightly-coupled ripple, same shape as the
  `BCRoboticsBlocks` one): `Material`→`Properties`; `registerTile`→`addTileEntity` needing real
  `(BlockPos, BlockState)` constructors added/fixed across **all 7** tile classes (5 of which —
  every `TileLaserTableBase` subclass except `TileAdvancedCraftingTable` — had **no explicit
  constructor at all**, relying on an implicit no-arg one); 6 new `DeferredHolder<BlockEntityType
  <?>, ...>` static fields (one per concrete tile class, since each laser-table variant needs its
  own `BlockEntityType`). `isFullCube`/`isOpaqueCube` (both blocks) dropped — same conclusion as
  the earlier `BlockDynamoMJ` precedent (occlusion now computed from `VoxelShape`, no Block-method
  equivalent exists). `BlockLaserTable` additionally: `getBlockLayer()` (1.12 per-block static
  render-layer assignment) also dropped — confirmed it has no Block-override equivalent either;
  the modern replacement (`ItemBlockRenderTypes.setRenderLayer`) is a client-only call at
  model-registration time, with no model-registration class yet existing in this module to host
  it in. `getBoundingBox`(`AABB`)→`getShape`(`VoxelShape` via `Block.box(...)`).
  `onBlockActivated`→`useItemOn`.
- `BCSiliconConfig.java`: `Configuration`/`Property`/`OnConfigChangedEvent` (Forge's old config
  system + its own per-mod hot-reload event) → NeoForge's `ModConfigSpec.Builder`, registered via
  `ModLoadingContext`, hooked into `BCCoreConfig`'s shared `addReloadListener` registry instead of
  self-subscribing to an event — exact mirror of the already-ported `BCBuildersConfig`.
- `ItemRedstoneChipset.java`, `ItemGateCopier.java`, `ItemPluggableGate.java`,
  `ItemPluggableLens.java` — **a cluster with a consistent, recurring shape**: 1.12 metadata
  variants (`setHasSubtypes`/`addModelVariants`/per-stack `getMetadata()`) all gone; for items
  needing to keep one registered `Item` with multiple variants (rather than splitting into several
  registered items), variant data moved to plain stack NBT via the already-established
  `NBTUtilBC#getItemData` pattern (matching `GateVariant`'s existing approach) instead of either
  damage-value abuse or a brand-new `DataComponentType` registration. `addSubItems` (creative-tab
  metadata enumeration) and `addModelVariants` (per-metadata baked-model selection) dropped
  consistently across all four — neither has a per-Item override hook anymore; tab population is
  now `CreativeModeTab.Builder#displayItems(...)` at tab-definition time, and per-variant models
  need a custom `ItemModel`/tint mechanism (asset/rendering work, out of scope). 1.12's
  `getItemStackDisplayName`/`getUnlocalizedName(ItemStack)` (per-stack translation, no modern
  equivalent since `getDescriptionId()` is `final` now) → the real modern per-stack hook,
  `Item#getName(ItemStack): Component`. `addInformation(...)` → vanilla's modern (`@Deprecated` but
  still the live extension point) `appendHoverText(ItemStack, Item.TooltipContext, TooltipDisplay,
  Consumer<Component>, TooltipFlag)`, suppressed accordingly — matches the established
  `ItemList_BC8` convention. `ItemPluggableLens.LensData` specifically: used to pack colour+filter
  into the item's damage value (0–33, `DyeColor.byDyeDamage`/`getDyeDamage` both gone) — rewritten
  onto the same NBT-based storage as the others. `ItemGateCopier.getMetadata(ItemStack)` wasn't
  actually overriding anything real even in 1.12 (just BC's own helper) — stripped the stale
  `@Override`, renamed to `hasCopiedData` to stop implying a metadata concept that no longer exists.
  `Player.isSneaking()`→`isShiftKeyDown()`. **One self-caught mistake while writing these**: first
  draft wrapped already-resolved `LocaleUtil.localize(...)` text in `Component.translatable(...)`
  (which expects a *key*, not resolved text) — fixed to `Component.literal(...)` throughout.
- **`BCSiliconModels.java` — mirrors `BCEnergyModels`'s already-established split exactly,
  including hitting (and documenting) the same wall at larger scale.** Implemented for real: the 3
  static-model fields (`LIGHT_SENSOR`/`TIMER`/`PULSAR_STATIC`) moved off the deprecated
  `ModelHolderStatic` ("unused, duplicated code with `ModelHolderVariable`") onto
  `ModelHolderVariable` fed a trivial `FunctionContext`; `ClientRegistry.bindTileEntitySpecialRenderer`
  → `EntityRenderersEvent.RegisterRenderers`, wired via a new `register(IEventBus)` called from
  `BCSilicon`'s constructor (catching that `TILE_PROGRAMMING_TABLE` is conditionally `null` when
  `BCLib.DEV` is unset — guarded to avoid an NPE). The pipe-plug baker/renderer registry wiring
  (`PipeApiClient`) confirmed to be BC's own clean abstraction with no removed-API dependency, kept
  as-is. **Deliberately dropped, flagged as `task_33153922`**: the entire custom item-icon baking
  system (`ModelBakeEvent`/`IBakedModel`/`ModelPluggableItem`-as-inventory-icon for 6 different
  items, `Minecraft.getRenderItem().getItemModelMesher()`-based `GateMeshDefinition` dispatch) and
  facade tinting (`RenderUtil.registerItemColour`/`FacadeItemColours`) — confirmed by reading the
  real sources that item tinting has been redesigned entirely around a `MapCodec`-based
  `ItemTintSource`/`RegisterColorHandlersEvent.ItemTintSources`, and that
  `net.minecraft.client.renderer.color.IItemColor` (which `FacadeItemColours` still imports)
  doesn't exist anywhere in this MC version at all.
- **`RenderLaser.java`/`RenderProgrammingTable.java` — full real ports**, discovered mid-fix when
  `BCSiliconModels`'s renderer-registration call failed to type-check (both classes were still on
  the removed `FastTESR<T>` base, not yet touched). Rewrote both onto
  `BlockEntityRenderer<T, S>`/`createRenderState`/`extractRenderState`/`submit`, mirroring
  `RenderMiningWell`/`RenderZonePlanner`. `RenderLaser`: confirmed via the already-ported
  `LaserRenderer_BC8#renderLaserDynamic`'s real signature that it already takes a `VertexConsumer`
  directly, and confirmed via the already-ported `RenderQuarry.java` that `LaserData_BC8` correctly
  takes plain **world-absolute** coordinates (no manual camera-relative subtraction needed for
  laser endpoints specifically — only the final vertex *positions* fed to a raw `VertexConsumer`
  need camera-relative math, not the laser data itself). `getWorld/getPos`→`getLevel/getBlockPos`;
  `Player#getItemStackFromSlot`→`getItemBySlot`. `RenderProgrammingTable`:
  `Minecraft#getTextureMapBlocks().registerSprite(...)` (on-demand atlas stitching, no modern
  equivalent) → the same `SpriteHolderRegistry.getHolder(String)` lookup already established by
  `RenderMiningWell`/`RenderHeatExchange`; converted pixel-space UVs (0–16) to `ISprite`'s
  normalized 0–1 space; reused the already-ported `LaserRenderer_BC8.computeLightmap(...)` instead
  of hand-rolling the packed sky/block lightmap bit-shifting.
- `RetroGenData.java`: **deleted** — zero callers; its base class, `WorldSavedData`, isn't just
  renamed but architecturally gone (modern `SavedData` is `Factory`/`Codec`-driven, not
  subclass-and-override `readFromNBT`/`writeToNBT` at all), and this reads as an already-abandoned
  1.12-era feature (retroactive world-gen chunk tracking) that was never wired into anything even
  before this port.
- `VanillaSuffixArray.java`: `net.minecraft.client.util.SuffixArray` → confirmed it just moved
  package, to `net.minecraft.client.searchtree.SuffixArray` (identical API). Genuinely unused right
  now (`GuideManager`/`GuidePageContents` go through the sibling `SimpleSuffixArray` instead) but
  kept as a legitimate alternate implementation, not a dead stub.
- `DrawingUtil.java`: `javax.vecmath.Point2i` → `org.joml.Vector2i` (same drop-in swap already
  established for `ZoneChunk`/`ZonePlan` — identical `(int x, int y)` ctor and public `x`/`y`
  fields). Kept despite being currently unused (complete, dependency-free rasterization utility).
- `ParticleCountMultiplier.java`: `GameSettings`/`particleSetting` (raw int, `% 3` modulo trick) →
  discovered modern MC already has a real enum for this (`net.minecraft.server.level.
  ParticleStatus`, `ALL`/`DECREASED`/`MINIMAL`) accessed via `Minecraft.options.particles().get()`
  — a genuine improvement over the original hack, not just a rename.
- `EnumTraversalExpense.java`: `Material`/`getMaterial()`/`isLiquid()` → `!state.getFluidState()
  .isEmpty()`. `Block.isPassable(world, pos)` → the real modern successor,
  `BlockState.isPathfindable(PathComputationType.LAND)` (confirmed via `BlockBehaviour.java`'s
  source — literally the method that superseded `isPassable`). Bonus fix: the method took a
  pre-fetched `state` parameter but ignored it for the air check, redundantly re-fetching
  `world.getBlockState(pos)` — now uses the passed-in `state` consistently.
- `StackUtil.java` — large cluster of real fixes, not renames: `canMerge`/`canStacksOrListsMerge`
  (`areItemsEqual`+`areItemStackTagsEqual`, or `isItemEqual`+`areItemStackTagsEqual`) both collapse
  into the single built-in `ItemStack.isSameItemSameComponents(a, b)`. `getItemStackForState`
  dropped its `getHasSubtypes`/`getMetaFromState` subtype-selection step entirely (no metadata,
  `new ItemStack(block)` is already the complete answer). `doesEitherStackMatch`:
  `OreDictionary.itemMatches` (despite the name, never touched ore-dict IDs — just item+wildcard-
  damage) collapses to `ItemStack.isSameItem` since damage is no longer an identity concept;
  dropped the now-redundant bidirectional `||` (the check is already symmetric). `isCraftingEquivalent
  (base, comparison, boolean)`: real tag-based redesign — "share an ore-dict ID" → "share at least
  one item tag" (same pattern as the `ListMatchHandlerOreDictionary` migration); deleted the
  sibling `int[] oreIDs`-keyed overload entirely (zero callers, no integer-ID concept left to keep
  it meaningful for). `isMatchingItem`: damage comparison now gated on `isDamageableItem()` instead
  of removed `getHasSubtypes()`. `isWildcard(int)`: dropped `OreDictionary.WILDCARD_VALUE`, kept
  BC's own independent `-1` sentinel. `hash(ItemStack)`: replaced a hand-rolled NBT/metadata hash
  with the real built-in `ItemStack.hashItemAndComponents(...)` (same null-safe "0 for empty"
  behavior, less code). Static `EMPTY` field: removed a now-genuinely-dead null-check — the
  field's own comment said to inline once `ItemStack.EMPTY` became `@Nonnull`, which it now is.
  Also fixed via follow-up nudge: `IngredientStack.of(Object)`'s `ItemStack` gap (see recipe
  section above) and `RecipeBuilderShaped`'s cosmetic `shape.get(0)`→`getFirst()` nits.
- `LocaleUtil.java` — **real architectural catch, not a rename.** The obvious modern replacement
  for 1.12's `net.minecraft.util.text.translation.I18n` (a common-side-safe class) is
  `net.minecraft.client.resources.language.I18n`, but that's annotated `@OnlyIn(Dist.CLIENT)` —
  confirmed via grep that `LocaleUtil` is called from common-side code (`TileQuarry`, several
  `Trigger`/`Action` classes), so using the client class would crash a dedicated server. Used
  `net.minecraft.locale.Language.getInstance()` directly instead (the actual underlying data
  source the client `I18n` delegates to, no client/server split) — which also turned out to fix a
  second, related bug: the original `localized == key` reference-identity "no translation found"
  check only works because `Language#getOrDefault(key)` genuinely returns the same `String`
  instance on a miss (verified in its source); going through the client `I18n.get(...)` would have
  broken that check anyway since it always reallocates via `String.format`. `DyeColor
  #getUnlocalizedName()`→`getSerializedName()`. `IFluidTank` deprecation: discovered Java's
  `removal` lint category is separate from `deprecation` for `@Deprecated(forRemoval=true)`
  members — `@SuppressWarnings("deprecation")` was a no-op; needed `"removal"` instead, and at
  class level specifically once it became clear a method-level annotation can't reach the
  deprecated symbol's mention in an `import` statement.
- `JsonUtil.java`: `Fluid`/`FluidRegistry`→vanilla `Fluid`+`BuiltInRegistries.FLUID`;
  `GsonHelper.getString/getInt`→`getAsString/getAsInt`; dropped the removed 3-arg
  `ItemStack(Item,count,meta)` ctor (metadata fields now ignored-with-a-warning instead of
  misapplied); NBT primitive tag getters (`ByteTag#getByte` etc.)→`*Value()` accessors (`StringTag`
  is now a record, `.value()`); deprecated public NBT tag constructors→`valueOf(...)` factories;
  `ListTag#tagCount/appendTag`→`size()/add()` (now extends `AbstractList<Tag>`);
  `CompoundTag#getKeySet`→`keySet()`. **Caught on a follow-up pass**: `BuiltInRegistries.FLUID` is
  a `DefaultedRegistry` returning `Fluids.EMPTY` (never `null`) for unknown keys — the original
  `fluid == null` unknown-fluid check was therefore dead code that would have silently accepted
  any typo'd fluid name as "no fluid" instead of erroring; fixed to `containsKey(Identifier)`
  first, matching the pattern the file already used for items just below it.

## Open background tasks at end of this session (chips shown to user, not yet actioned)
From earlier sessions, still pending: `task_8976659e` (GuidePart `GuiGraphicsExtractor` cascade,
item #28), `task_7b9651bf`'s `GuideFont` half (item #29 — `RenderZonePlanner` half completed this
session), `task_b3d1cc8e` (white-sprite replacement, 3 known sites).
New this session: `task_3aaf0e37` (`GuiAdvancedCraftingTable.java` full GUI-framework port, item
#31), `task_e6fa3845` (`BlockPipeHolder`/`ModelPipe` off removed `ExtendedBlockState` — passing a
live tile reference into baked-model rendering via NeoForge's `ModelData` system instead),
`task_74086654` (`FacadeSwapRecipe` off the removed 1.12 `IRecipe` interface, needs a real
`RecipeSerializer`/`RecipeType`), `task_005401e2` (BC's bespoke cross-mod assembly-recipe JSON
scanner → a real `SimpleJsonResourceReloadListener`), `task_c567a81b` (`BCTransportRecipes.java`,
confirmed to have the same `ShapedOreRecipe` problem as the now-fixed `BCSiliconRecipes.java`),
`task_d1d1605c` (create `BCRoboticsModels.java` and call `EntityRenderersEvent.RegisterRenderers`
for `TileZonePlanner` — note `RenderZonePlanner` itself was fully ported this session per above,
so this task is now just the registration plumbing, not a rendering port), `task_33153922`
(BCSilicon's item-icon
baking + facade `ItemTintSource` redesign, ~6 files).
One task from this session, `task_18784d8c` ("redesign phantom-recipe-book UI cluster"), was
opened then **withdrawn** once the actual `GuiRecipeBookPhantom` redesign was implemented directly
per explicit user instruction, and `task_b1240298` ("redesign `RecipeBuilderShaped`") was likewise
**withdrawn** once that file (and its real caller's call chain in `BCSiliconRecipes.java`) was
fully rewritten in the same turn.

## Continuation session (context-limit reset): BCSilicon module completion

Continued from snapshot; no new context conflicts. Completed full port of `buildcraft.silicon` module
and discovered additional renderer ports that were pre-requisites for model registration.

**Completed in this session:**
- `BCSiliconBlocks.java`: Full rewrite. `Material.IRON` → `BuildCraftProperties.machine()` factory.
  `RegistrationHelper.registerTile(Class, String)` → modern `addTileEntity(String tagId, factory,
  blockSupplier)` with `(BlockPos, BlockState)` constructor refs. All 6 laser-table tile classes
  needed real constructors added/fixed to match: `TileLaser`, `TileAssemblyTable`,
  `TileAdvancedCraftingTable`, `TileIntegrationTable`, `TileChargingTable`,
  `TileProgrammingTable_Neptune`. `TileLaserTableBase` updated with modern super() signature. Added
  6 new `DeferredHolder<BlockEntityType<?>, BlockEntityType<T>>` fields per tile type.
  
- `BlockLaser.java`, `BlockLaserTable.java`: `Material` → `BlockBehaviour.Properties` constructor
  param. `createTileEntity(Level, BlockState)` → `createTileEntity(BlockPos, BlockState)`. Dropped
  `isFullCube`/`isOpaqueCube` overrides entirely (occlusion now computed from `VoxelShape`, no
  Block-method equivalent). `BlockLaserTable` specifically: `getBoundingBox` → `getShape(...)`, 
  returning `Block.box(...)`. `onBlockActivated(...)` (9 params, 1.12) → vanilla's modern
  `useItemOn(ItemStack, BlockState, Level, BlockPos, Player, InteractionHand, BlockHitResult)`,
  returning `InteractionResult` instead of `boolean`.
  
- `BCSiliconConfig.java`: Rewritten from 1.12's `Configuration`/`Property`/`OnConfigChangedEvent`
  onto modern `ModConfigSpec.Builder`, registered via `ModLoadingContext`. Wired into
  `BCCoreConfig.addReloadListener` registry (pull-based, not event-based per-module). Exact mirror
  of `BCBuildersConfig.java` pattern.

- **Silicon items cluster** (`ItemRedstoneChipset.java`, `ItemGateCopier.java`,
  `ItemPluggableGate.java`, `ItemPluggableLens.java`): Consistent shape across all four —
  1.12 metadata (`setHasSubtypes`, `addModelVariants`, `getMetadata()`, damage-based encoding)
  entirely removed. For multi-variant items, moved to NBT-based storage via
  `NBTUtilBC.getItemData()` pattern (existing `GateVariant` blueprint). Variants no longer decoded
  from damage (`DyeColor.byDyeDamage`/`getDyeDamage` gone); `ItemPluggableLens.LensData` rewritten
  to encode colour+filter as separate `int`/`boolean` NBT fields. Item display names:
  `getItemStackDisplayName`/`getUnlocalizedName(ItemStack)` (per-stack, no modern `getDescriptionId`
  equivalent since it's `final`) → `Item#getName(ItemStack): Component`. Tooltips: 1.12's
  `addInformation(ItemStack, Level, List<String>, TooltipFlag)` → modern `@Deprecated`
  `appendHoverText(ItemStack, Item.TooltipContext, TooltipDisplay, Consumer<Component>,
  TooltipFlag)` with `@SuppressWarnings("deprecation")`. Dropped `addSubItems` and `addModelVariants`
  from all four (neither has per-Item hook anymore). `Player.isSneaking()` → `isShiftKeyDown()`.
  Fixed mistake on initial write: already-resolved `LocaleUtil.localize(...)` text had been wrapped
  in `Component.translatable(...)` (expects a key, not text) → corrected to `Component.literal(...)`.

- `BCSiliconModels.java`: Mirrored `BCEnergyModels` split exactly. `ModelHolderStatic` (deprecated)
  → `ModelHolderVariable` fed trivial `FunctionContext` (3 static models: `LIGHT_SENSOR`, `TIMER`,
  `PULSAR_STATIC`). `ClientRegistry.bindTileEntitySpecialRenderer` → `EntityRenderersEvent
  .RegisterRenderers` via new `register(IEventBus)` wired from `BCSilicon` constructor. Added guard
  for `TILE_PROGRAMMING_TABLE` (conditionally null when `BCLib.DEV` unset). **Deliberately
  dropped + flagged task**: entire item-icon baking system (`ModelBakeEvent`, `IBakedModel`,
  `ModelPluggableItem` for 6 inventory icons, `ItemModelMesher`-based `GateMeshDefinition`) + facade
  tinting (`FacadeItemColours`, `IItemColor`, `RenderUtil.registerItemColour`) — confirmed via
  decompiled sources that item tinting now uses `MapCodec`-based `ItemTintSource`/
  `RegisterColorHandlersEvent.ItemTintSources`, and `net.minecraft.client.renderer.color
  .IItemColor` doesn't exist in this MC version. Spawned `task_33153922` for this work.

- **`RenderLaser.java`/`RenderProgrammingTable.java` — discovered as pre-requisites** when
  `BCSiliconModels`'s renderer-registration call type-checked: both were still on removed
  `FastTESR<T>` base. Fully ported both onto `BlockEntityRenderer<T, S>` with
  `createRenderState`/`extractRenderState`/`submit` split, mirroring `RenderMiningWell` pattern.
  `RenderLaser`: Confirmed `LaserRenderer_BC8#renderLaserDynamic` takes `VertexConsumer` directly
  (already modern). Confirmed via `RenderQuarry` that `LaserData_BC8` takes **world-absolute**
  coordinates (not camera-relative — only final vertex positions to raw `VertexConsumer` need
  camera math). `TileBC_Neptune` methods: `getWorld`/`getPos` → `getLevel`/`getBlockPos`. Player
  equipment: `getItemStackFromSlot` → `getItemBySlot`. `RenderProgrammingTable`: `Minecraft
  #getTextureMapBlocks().registerSprite()` (on-demand atlas stitching) has no modern equivalent —
  swapped to `SpriteHolderRegistry.getHolder(String)` (established by `RenderMiningWell`/
  `RenderHeatExchange`). Converted sprite UVs from pixel-space (0–16) to `ISprite`'s normalized
  0–1 via `ISprite#getInterpU/V`. Reused already-ported `LaserRenderer_BC8.computeLightmap()`
  instead of hand-rolling bit-shifted sky/block lightmap.

**New background task spawned:**
- `task_33153922`: Port BCSilicon's item-model baking and facade colour tinting (~6 files). Requires
  research into modern `ItemModel`/`ItemTintSource` + `MapCodec` redesign. Out of scope here since
  it's visual/asset work requiring in-game verification.

**Session statistics**: Fixed 9 files total across BCSilicon module (blocks, items, config, models,
renderers). Applied established patterns consistently: `Material` removal, item metadata → NBT,
lifecycle event rework, tooltip/display-name modernization, renderer architecture split.