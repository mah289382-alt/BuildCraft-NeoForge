/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */
package buildcraft.lib.fluid;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;

import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;
import net.neoforged.neoforge.client.event.TextureAtlasStitchedEvent;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import buildcraft.lib.client.render.fluid.FluidRenderer;

/**
 * Manages BuildCraft fluid registration.
 *
 * <p><b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b>
 * The fluid system changed completely. Old Forge had {@code FluidRegistry.registerFluid(fluid)} for a
 * single-class fluid. NeoForge now has a two-layer model: a {@link FluidType} (descriptive properties) plus a
 * {@link Fluid} {@code Source}/{@code Flowing} pair (flow mechanics), a {@link LiquidBlock}, and a
 * {@link BucketItem}, all linked via {@link BaseFlowingFluid.Properties} and registered through
 * {@link DeferredRegister}.
 *
 * <p><b>Deferred construction:</b> unlike {@code Block}/{@code Item}, {@code Fluid}'s own constructor creates
 * an intrusive holder for itself in {@code BuiltInRegistries.FLUID} immediately, which throws {@code
 * IllegalStateException: Registry is already frozen} if called outside the brief window {@code RegisterEvent}
 * opens for that registry. {@link #registerFluid} therefore can't hand back a live, fully-constructed fluid the
 * way 1.12's eager {@code FluidRegistry.registerFluid(fluid)} did - it returns a {@link BCFluidEntry} instead,
 * whose {@code Source}/{@code Flowing}/{@code Block} are only resolvable via {@code .get()}, and only safe to
 * call from {@code FMLCommonSetupEvent} onward (after every mod's {@code RegisterEvent}s have fired). Only
 * {@link BCFluidEntry#getFluidType()} is safe immediately, since {@link FluidType} isn't an intrusive-holder
 * registry.
 */
public class FluidManager {

    private static boolean registrationOpen = true; // replaces Loader state check
    // CopyOnWriteArrayList: added to from registration-time suppliers (see TagManager's porting note on
    // NeoForge's parallel mod construction for the full rationale).
    private static final List<BCFluid> registeredFluids = new CopyOnWriteArrayList<>();

    private static final DeferredRegister<FluidType> FLUID_TYPES =
        DeferredRegister.create(NeoForgeRegistries.FLUID_TYPES, "buildcraft");
    private static final DeferredRegister<Fluid> FLUIDS =
        DeferredRegister.create(BuiltInRegistries.FLUID, "buildcraft");
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks("buildcraft");
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems("buildcraft");

    /** Wire up the fluid-related DeferredRegisters to the mod event bus. Call once, from the main mod
     * constructor (alongside {@code RegistrationHelper.register(modBus)}). */
    public static void register(IEventBus modBus) {
        FLUID_TYPES.register(modBus);
        FLUIDS.register(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        // Auto-subscribes every @SubscribeEvent method below (onModelsBaked, onRegisterFluidModels,
        // onTextureStitchPost) - all three fire on the mod bus (IModBusEvent).
        modBus.register(FluidManager.class);
    }

    /** Defines, constructs, and registers a complete BuildCraft fluid: a {@link BCFluidType}, a
     * {@link BCFluid.Source}/{@link BCFluid.Flowing} pair, a {@link BCFluidBlock}, and a bucket {@link Item}.
     *
     * @param name        Unique registry path for this fluid (e.g. {@code "oil_heat_0"}).
     * @param stillTexture  Still-fluid texture location, consumed by {@link #onRegisterFluidModels}.
     * @param flowTexture   Flowing-fluid texture location, consumed by {@link #onRegisterFluidModels}.
     * @param density     Arbitrary density value; negative/zero means lighter than air (gaseous).
     * @param viscosity   Arbitrary viscosity (thickness) value.
     * @param temperature Arbitrary temperature value, in Kelvin-like units.
     * @param flammable   Whether this fluid's block can catch fire / spread fire.
     * @param sticky      Whether entities get stuck moving through this fluid (web-like).
     * @param heat        BuildCraft's own heat-tier value (0 = unheated).
     * @param heatable    Whether this fluid responds to heating (affects translated name suffixing).
     * @param slopeFindDistance How far the fluid can spread sideways while looking for a way to flow downward
     *                          (the modern analogue of 1.12's quanta-per-block travel distance — vanilla water
     *                          uses 4, lava uses 2).
     * @param mapColor    Map colour for the fluid's block.
     */
    public static BCFluidEntry registerFluid(
        String name, Identifier stillTexture, Identifier flowTexture, int density, int viscosity, int temperature,
        boolean flammable, boolean sticky, int heat, boolean heatable, int slopeFindDistance, MapColor mapColor
    ) {
        if (!registrationOpen) {
            throw new IllegalStateException("Can only register fluids before post-init!");
        }

        FluidType.Properties typeProperties = FluidType.Properties.create()
            .density(density)
            .viscosity(viscosity)
            .temperature(temperature)
            .lightLevel(0);
        // FluidType isn't an intrusive-holder registry, so it's safe to construct eagerly.
        BCFluidType fluidType = new BCFluidType(typeProperties, heat, heatable);
        fluidType.setTextures(stillTexture, flowTexture);

        // Porting note: BlockBehaviour's constructor calls Properties#effectiveDrops()/getDescriptionId(), both
        // of which throw "Block id not set" unless Properties#setId(...) was called first - see
        // BlockBCBase_Neptune#applyRegistryId's own porting note for the full explanation (NeoForge only does
        // this automatically for its registerBlock(...) convenience overload, not the plain Supplier<Block> one
        // used below). BCFluidBlock doesn't go through BlockBCBase_Neptune (it extends LiquidBlock directly),
        // so it needs setting here instead.
        BlockBehaviour.Properties blockProperties = BlockBehaviour.Properties.of()
            .mapColor(mapColor)
            .replaceable()
            .noCollision()
            .strength(100.0F)
            .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)
            .noLootTable()
            .liquid()
            .sound(net.minecraft.world.level.block.SoundType.EMPTY)
            .setId(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BLOCK,
                net.minecraft.resources.Identifier.fromNamespaceAndPath("buildcraft", name)));

        // Source/Flowing/Block must NOT be constructed eagerly - unlike Block/Item, Fluid's own constructor
        // creates an intrusive holder for itself immediately, which throws "Registry is already frozen" once
        // called outside the brief RegisterEvent window. Each is built lazily, inside its own DeferredRegister
        // supplier, referencing the others via forward DeferredHolder/DeferredBlock refs (a one-element array
        // lets the supplier read a reference that gets filled in moments later, once register() returns - a
        // plain local variable can't be forward-referenced like this).
        DeferredHolder<Fluid, BCFluid.Source>[] sourceHolder = new DeferredHolder[1];
        DeferredHolder<Fluid, BCFluid.Flowing>[] flowingHolder = new DeferredHolder[1];
        DeferredBlock<BCFluidBlock>[] blockHolder = new DeferredBlock[1];

        BaseFlowingFluid.Properties properties = new BaseFlowingFluid.Properties(
            () -> fluidType, () -> sourceHolder[0].get(), () -> flowingHolder[0].get()
        )
            .block(() -> blockHolder[0].get())
            .slopeFindDistance(slopeFindDistance)
            .explosionResistance(100.0F);

        sourceHolder[0] = FLUIDS.register(name, () -> {
            BCFluid.Source source = new BCFluid.Source(properties, sticky);
            source.setBlockName(name);
            registeredFluids.add(source);
            return source;
        });
        flowingHolder[0] = FLUIDS.register(name + "_flowing", () -> {
            BCFluid.Flowing flowing = new BCFluid.Flowing(properties, sticky);
            flowing.setBlockName(name);
            return flowing;
        });
        // Cross-wiring (source<->flowing<->block) is done here, inside the block's own supplier, rather than in
        // a separate deferred pass: the FLUID registry's RegisterEvent is guaranteed to fire before BLOCK's
        // (vanilla bootstraps fluids before blocks, since LiquidBlock needs a Fluid reference), so by the time
        // this supplier runs, sourceHolder[0]/flowingHolder[0] are already resolvable.
        blockHolder[0] = BLOCKS.register(name, () -> {
            BCFluid.Source source = sourceHolder[0].get();
            BCFluid.Flowing flowing = flowingHolder[0].get();
            BCFluidBlock block = new BCFluidBlock(flowing, blockProperties, flammable);
            source.setBlock(block);
            flowing.setBlock(block);
            source.setCounterpart(flowing);
            flowing.setCounterpart(source);
            return block;
        });
        FLUID_TYPES.register(name, () -> fluidType);
        // Porting note: same "Item id not set" gap as the block above (BucketItem extends Item directly, not
        // BuildCraft's own ItemBC_Neptune hierarchy) - see BlockBCBase_Neptune#applyRegistryId's porting note.
        ITEMS.register(name + "_bucket", () -> new BucketItem(
            sourceHolder[0].get(), new Item.Properties().craftRemainder(net.minecraft.world.item.Items.BUCKET).stacksTo(1)
                .setId(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ITEM,
                    net.minecraft.resources.Identifier.fromNamespaceAndPath("buildcraft", name + "_bucket")))
        ));

        return new BCFluidEntry(fluidType, sourceHolder[0], flowingHolder[0], blockHolder[0]);
    }

    /** Registers a {@code FluidModel} (still/flow sprite pair) for every fluid built via {@link #registerFluid}.
     * BuildCraft's fluid textures are pre-coloured per variant rather than tinted at render time (see {@link
     * BCFluidType}'s class Javadoc), so no {@code BlockTintSource}/overlay material is needed. */
    @SubscribeEvent

    public static void onRegisterFluidModels(RegisterFluidModelsEvent event) {
        for (BCFluid fluid : registeredFluids) {
            BCFluidType type = fluid.getFluidType();
            FluidModel.Unbaked model = new FluidModel.Unbaked(
                new Material(type.getStillTexture()), new Material(type.getFlowTexture()), null, null
            );
            event.register(model, fluid, fluid.getCounterpart());
        }
    }

    /** Call from post-init to seal registrations. */
    public static void sealRegistration() {
        registrationOpen = false;
    }

    /** Computes and caches an average colour for every registered fluid's still texture, once stitching has
     * completed and every sprite is guaranteed resolvable. See {@link FluidRenderer#computeAndRegisterAverageColour}.
     *
     * <p><b>Porting note:</b> {@code TextureAtlasStitchedEvent} fires once per atlas (blocks, items, particles,
     * armor trims, etc.), not just once overall - {@link FluidRenderer#getFluidSprite} always queries the
     * BLOCKS atlas specifically, so this must only run for that one event. Without this check, an earlier
     * stitch event for a different atlas (e.g. particles, confirmed stitched first) ran this while the BLOCKS
     * atlas itself hadn't finished its own upload yet, throwing "atlas is not initialized". */
    @SubscribeEvent

    public static void onTextureStitchPost(TextureAtlasStitchedEvent event) {
        if (!event.getAtlas().location().equals(net.minecraft.data.AtlasIds.BLOCKS)) {
            return;
        }
        for (BCFluid fluid : registeredFluids) {
            FluidRenderer.computeAndRegisterAverageColour(fluid);
        }
    }

    @SubscribeEvent

    public static void onModelsBaked(ModelEvent.BakingCompleted event) {
        // TODO: register fluid block state mappers once BCEnergyModels' static-model-baking cluster is ported.
        // Old: event.getModelManager().getBlockModelShapes()
        //          .registerBlockWithStateMapper(fluid, new StateMap.Builder().ignore(BlockFluidBase.LEVEL).build());
        // Modern: fluid blocks use JSON blockstate files; programmatic state-mapping is no longer needed.
        // The LiquidBlock's blockstate JSON handles all model variants via the fluid_type tag.
    }
}
