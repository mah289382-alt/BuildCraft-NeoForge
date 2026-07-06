/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.energy;

import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;

import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;

import buildcraft.api.enums.EnumEngineType;
import buildcraft.api.enums.EnumSpring;

import buildcraft.lib.item.ItemBlockBC_Neptune;
import buildcraft.lib.registry.RegistrationHelper;

import buildcraft.core.BCCoreBlocks;
import buildcraft.energy.blocks.BlockDynamoMJ;
import buildcraft.energy.tile.TileDynamoMJ;
import buildcraft.energy.tile.TileEngineIron_BC8;
import buildcraft.energy.tile.TileEngineRF;
import buildcraft.energy.tile.TileEngineStone_BC8;
import buildcraft.energy.tile.TileSpringOil;

/** <b>Porting note:</b> {@code Material} (removed) -&gt; {@code BlockBehaviour.Properties}. {@code
 * RegistrationHelper.addForcedBlock(Block)}/{@code addForcedItem(Item)}/{@code registerTile(Class, String)}
 * (eager, pre-{@code DeferredRegister} signatures) -&gt; the {@code addForcedBlock(tagId, Supplier)}/
 * {@code addTileEntity(tagId, factory, blockSupplier)} pattern already established by {@code BCCoreBlocks}. */
public class BCEnergyBlocks {

    private static final RegistrationHelper HELPER = new RegistrationHelper();

    public static DeferredBlock<BlockDynamoMJ> mjDynamo;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TileDynamoMJ>> TILE_MJ_DYNAMO;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TileSpringOil>> TILE_SPRING_OIL;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TileEngineStone_BC8>> TILE_ENGINE_STONE;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TileEngineIron_BC8>> TILE_ENGINE_IRON;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TileEngineRF>> TILE_ENGINE_RF;

    public static void preInit() {

        if (BCEnergyConfig.enableMjDynamo) {
            mjDynamo = HELPER.addForcedBlock("block.mj_dynamo",
                () -> new BlockDynamoMJ(BlockBehaviour.Properties.of(), "block.mj_dynamo"));
            HELPER.addForcedItem("item.block.mj_dynamo", () -> new ItemBlockBC_Neptune(mjDynamo.get()));
            TILE_MJ_DYNAMO = HELPER.addTileEntity("tile.mj_dynamo", TileDynamoMJ::new, () -> mjDynamo.get());
        }

        EnumSpring.OIL.tileConstructor = TileSpringOil::new;

        TILE_SPRING_OIL = HELPER.addTileEntity("tile.spring.oil", TileSpringOil::new, () -> BCCoreBlocks.spring.get());
        TILE_ENGINE_STONE = HELPER.addTileEntity("tile.engine.stone", TileEngineStone_BC8::new, () -> BCCoreBlocks.engine.get());
        TILE_ENGINE_IRON = HELPER.addTileEntity("tile.engine.iron", TileEngineIron_BC8::new, () -> BCCoreBlocks.engine.get());
        TILE_ENGINE_RF = HELPER.addTileEntity("tile.engine.rf", TileEngineRF::new, () -> BCCoreBlocks.engine.get());
    }

    // Porting note: see BCCoreBlocks#commonSetup's own porting note - DeferredBlock#get() throws "Trying to
    // access unbound value" if called before the RegisterEvent has fired. Deferred to here, called from
    // BCEnergy's onCommonSetup (FMLCommonSetupEvent), which fires after registration completes.
    public static void commonSetup() {
        if (BCCoreBlocks.engine != null) {
            BCCoreBlocks.engine.get().registerEngine(EnumEngineType.STONE, TileEngineStone_BC8::new);
            BCCoreBlocks.engine.get().registerEngine(EnumEngineType.IRON, TileEngineIron_BC8::new);
            if (BCEnergyConfig.enableRfEngine) {
                BCCoreBlocks.engine.get().registerEngine(EnumEngineType.RF, TileEngineRF::new);
            }
        }

        // Porting note: moved from preInit() - BCFluidEntry#getBlock() is deferred (see FluidManager's own
        // porting note), only safe to call from FMLCommonSetupEvent onward.
        EnumSpring.OIL.liquidBlock = BCEnergyFluids.crudeOil[0].getBlock().defaultBlockState();
    }
}
