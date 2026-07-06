package buildcraft.lib.registry;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;

import javax.annotation.Nullable;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import buildcraft.lib.block.BlockBCBase_Neptune;
import buildcraft.lib.item.ItemBlockBC_Neptune;
import buildcraft.lib.registry.TagManager.EnumTagType;
import buildcraft.lib.registry.TagManager.EnumTagTypeMulti;

/**
 * Convenience wrapper around NeoForge's {@link DeferredRegister} for BuildCraft items and blocks.
 *
 * <p><b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b>
 * Previously, each {@code RegistrationHelper} instance registered itself with {@code MinecraftForge.EVENT_BUS} and
 * flushed collected items/blocks to the registry via {@code RegistryEvent.Register}. NeoForge uses
 * {@link DeferredRegister} instead — all registry entries must be declared as lazy suppliers before the game loads,
 * and the registry fires them automatically at the right time.
 *
 * <p>Key API changes:
 * <ul>
 *   <li>{@link #addForcedItem(String, Supplier)} now returns a {@link DeferredItem} (lazy holder) instead of
 *       the item instance directly. Callers should store {@code DeferredItem<ItemFoo>} and use {@code .get()} when
 *       they need the live item object (only valid after registry fires).</li>
 *   <li>Ore dictionary ({@code OreDictionary}) is gone — {@link #registerOredictEntries()} is a no-op.
 *       Tags are data-driven via JSON ({@code data/buildcraft/tags/items/...}).</li>
 *   <li>Tile entity ({@code BlockEntity}) registration is now separate; use {@link #addTileEntity}.</li>
 *   <li>Call {@link #register(IEventBus)} once in the mod constructor to wire up the shared registers.</li>
 * </ul>
 */
public final class RegistrationHelper {

    /** Shared DeferredRegister instances — one per namespace, reused across all RegistrationHelper instances. */
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems("buildcraft");
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks("buildcraft");
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
        DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, "buildcraft");

    /** Wire up the shared DeferredRegisters to the mod event bus. Call once in the main mod constructor. */
    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
        BLOCK_ENTITY_TYPES.register(modBus);
    }

    // -------------------------------------------------------------------------
    // Items
    // -------------------------------------------------------------------------

    /**
     * Register an item unconditionally, resolving its registry name from the TagManager.
     *
     * @param tagId   The BC tag ID (e.g. {@code "item.guide"}) — used to look up the registry name.
     * @param factory Supplier that constructs the item. The item's constructor may still accept {@code tagId}.
     */
    public <I extends Item> DeferredItem<I> addForcedItem(String tagId, Supplier<I> factory) {
        String regName = TagManager.getTag(tagId, EnumTagType.REGISTRY_NAME);
        DeferredItem<I> holder = ITEMS.register(regName, factory);
        trackItemTags(tagId, holder);
        return holder;
    }

    /**
     * Register an item only if it is enabled in {@link RegistryConfig} (i.e. not in the disabled-items list).
     * Returns {@code null} if the item is disabled.
     */
    @Nullable
    public <I extends Item> DeferredItem<I> addItem(String tagId, Supplier<I> factory) {
        String regName = TagManager.getTag(tagId, EnumTagType.REGISTRY_NAME);
        // Check disabled list before declaring — if disabled, skip registration entirely.
        if (!RegistryConfig.isEnabled("items", regName, tagId)) {
            return null;
        }
        return addForcedItem(tagId, factory);
    }

    // -------------------------------------------------------------------------
    // Blocks — stubs pending BlockBCBase_Neptune port
    // -------------------------------------------------------------------------

    /**
     * Register a block unconditionally, resolving its registry name from the TagManager.
     * Full implementation pending port of {@code BlockBCBase_Neptune}.
     */
    public <B extends Block> DeferredBlock<B> addForcedBlock(String tagId, Supplier<B> factory) {
        String regName = TagManager.getTag(tagId, EnumTagType.REGISTRY_NAME);
        DeferredBlock<B> holder = BLOCKS.register(regName, factory);
        trackBlockTags(tagId, holder);
        return holder;
    }

    /**
     * Register a block only if enabled in {@link RegistryConfig}. Returns {@code null} if disabled.
     */
    @Nullable
    public <B extends Block> DeferredBlock<B> addBlock(String tagId, Supplier<B> factory) {
        String regName = TagManager.getTag(tagId, EnumTagType.REGISTRY_NAME);
        if (!RegistryConfig.isEnabled("blocks", regName, tagId)) {
            return null;
        }
        return addForcedBlock(tagId, factory);
    }

    /**
     * Register a block unconditionally, plus a matching {@link buildcraft.lib.item.ItemBlockBC_Neptune} sharing the
     * same registry name. Equivalent to the old {@code addBlockAndItem(Block)}.
     */
    public <B extends BlockBCBase_Neptune> DeferredBlock<B> addBlockAndItem(String tagId, Supplier<B> factory) {
        DeferredBlock<B> block = addForcedBlock(tagId, factory);
        String regName = TagManager.getTag(tagId, EnumTagType.REGISTRY_NAME);
        ITEMS.register(regName, () -> new ItemBlockBC_Neptune(block.get()));
        return block;
    }

    // -------------------------------------------------------------------------
    // BlockEntity (BlockEntity) registration
    // -------------------------------------------------------------------------

    /**
     * Register a {@link BlockEntityType}, resolving its registry name from the TagManager.
     *
     * @param tagId   The BC tag ID (e.g. {@code "tile.filtered_buffer"}) — used to look up the registry name.
     * @param factory Constructor reference of the form {@code TileFoo::new}, taking {@code (BlockPos, BlockState)}.
     * @param block   Supplier for the block this tile entity is valid for (usually a {@link DeferredBlock}).
     */
    public <T extends BlockEntity> DeferredHolder<BlockEntityType<?>, BlockEntityType<T>> addTileEntity(String tagId,
        BlockEntityType.BlockEntitySupplier<T> factory, Supplier<? extends Block> block) {
        String regName = TagManager.getTag(tagId, EnumTagType.REGISTRY_NAME);
        return BLOCK_ENTITY_TYPES.register(regName, () -> new BlockEntityType<>(factory, block.get()));
    }

    // -------------------------------------------------------------------------
    // Ore dictionary → no-op (replaced by data-driven tags)
    // -------------------------------------------------------------------------

    /**
     * No-op. The Forge Ore Dictionary no longer exists in NeoForge/modern MC.
     * Item tags are data-driven ({@code data/buildcraft/tags/items/...}) and don't need programmatic registration.
     */
    public static void registerOredictEntries() {
        // Ore dictionary was replaced by vanilla/NeoForge tag system. No programmatic registration needed.
    }

    // -------------------------------------------------------------------------
    // Internal helpers
    // -------------------------------------------------------------------------

    /** Pending migrations collected during {@code addForcedItem}/{@code addForcedBlock} calls (which happen in
     * module constructors, before the registry has fired) — flushed once the holders are actually live, by
     * {@link #flushMigrations()}. Porting note: NeoForge constructs independent mods in parallel on a thread
     * pool (see {@code TagManager}'s own porting note for the full explanation), so this is added to
     * concurrently from multiple mods' constructors - a plain {@code ArrayList} isn't safe for that. */
    private static final List<Runnable> pendingMigrations = new CopyOnWriteArrayList<>();

    private static void trackItemTags(String tagId, DeferredItem<?> holder) {
        String[] oldRegNames = TagManager.getMultiTag(tagId, EnumTagTypeMulti.OLD_REGISTRY_NAME);
        if (oldRegNames.length > 0) {
            pendingMigrations.add(() -> MigrationManager.INSTANCE.addItemMigration(holder.get(), oldRegNames));
        }
    }

    private static void trackBlockTags(String tagId, DeferredBlock<?> holder) {
        String[] oldRegNames = TagManager.getMultiTag(tagId, EnumTagTypeMulti.OLD_REGISTRY_NAME);
        if (oldRegNames.length > 0) {
            pendingMigrations.add(() -> MigrationManager.INSTANCE.addBlockMigration(holder.get(), oldRegNames));
        }
    }

    /** Resolves all migrations collected via {@code oldReg(...)} tags into {@link MigrationManager}. Must be
     * called after the registry has fired for every mod (i.e. from {@code FMLCommonSetupEvent} or later — that
     * event only fires once {@code RegisterEvent} has completed for every mod's registries, so any one mod
     * calling this is safe regardless of mod load order). Called once, from {@code BCLib}'s common-setup
     * handler, since {@link #ITEMS}/{@link #BLOCKS} are shared across every BuildCraft module. */
    public static void flushMigrations() {
        for (Runnable migration : pendingMigrations) {
            migration.run();
        }
        pendingMigrations.clear();
    }
}
