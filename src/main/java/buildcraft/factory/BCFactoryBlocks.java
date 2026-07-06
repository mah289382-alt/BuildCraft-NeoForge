/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 * 
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.factory;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntityType;

import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;

import buildcraft.api.properties.BuildCraftProperties;

import buildcraft.lib.registry.RegistrationHelper;

import buildcraft.factory.block.BlockAutoWorkbenchItems;
import buildcraft.factory.block.BlockChute;
import buildcraft.factory.block.BlockDistiller;
import buildcraft.factory.block.BlockFloodGate;
import buildcraft.factory.block.BlockHeatExchange;
import buildcraft.factory.block.BlockMiningWell;
import buildcraft.factory.block.BlockPlastic;
import buildcraft.factory.block.BlockPump;
import buildcraft.factory.block.BlockTank;
import buildcraft.factory.block.BlockTube;
import buildcraft.factory.block.BlockWaterGel;
import buildcraft.factory.item.ItemPlastic;
import buildcraft.factory.tile.TileAutoWorkbenchFluids;
import buildcraft.factory.tile.TileChute;
import buildcraft.factory.tile.TileHeatExchange;
import buildcraft.factory.tile.TileTank;
import buildcraft.factory.tile.TileAutoWorkbenchItems;
import buildcraft.factory.tile.TileDistiller_BC8;
import buildcraft.factory.tile.TileFloodGate;
import buildcraft.factory.tile.TileMiningWell;
import buildcraft.factory.tile.TilePump;

public class BCFactoryBlocks {

    private static final RegistrationHelper HELPER = new RegistrationHelper();

    public static DeferredBlock<BlockAutoWorkbenchItems> autoWorkbenchItems;
    public static DeferredBlock<BlockMiningWell> miningWell;
    public static DeferredBlock<BlockPump> pump;
    public static DeferredBlock<BlockTube> tube;
    public static DeferredBlock<BlockFloodGate> floodGate;
    public static DeferredBlock<BlockPlastic> plastic;
    public static DeferredBlock<BlockTank> tank;
    public static DeferredBlock<BlockChute> chute;
    public static DeferredBlock<BlockDistiller> distiller;
    public static DeferredBlock<BlockHeatExchange> heatExchange;

    // public static BlockAutoWorkbenchFluids autoWorkbenchFluids;
    public static DeferredBlock<BlockWaterGel> waterGel;

    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TileFloodGate>> TILE_FLOOD_GATE;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TilePump>> TILE_PUMP;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TileMiningWell>> TILE_MINING_WELL;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TileDistiller_BC8>> TILE_DISTILLER;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TileAutoWorkbenchItems>> TILE_AUTO_WORKBENCH_ITEMS;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TileAutoWorkbenchFluids>> TILE_AUTO_WORKBENCH_FLUIDS;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TileChute>> TILE_CHUTE;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TileHeatExchange>> TILE_HEAT_EXCHANGE;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TileTank>> TILE_TANK;

    public static void preInit() {
        plastic = HELPER.addForcedBlock("block.plastic",
            () -> new BlockPlastic(BuildCraftProperties.machine(), "block.plastic"));
        // Use a direct registry lookup instead of plastic.get() — DeferredHolder is only "bound" after
        // the registry freezes, which happens after both blocks and items RegisterEvents have fired.
        // BuiltInRegistries.BLOCK.getValue() does a direct map lookup that works during items RegisterEvent.
        Identifier plasticId = Identifier.fromNamespaceAndPath("buildcraft", "plastic_block");
        HELPER.addForcedItem("item.block.plastic", () -> new ItemPlastic(
            (BlockPlastic) BuiltInRegistries.BLOCK.getValue(plasticId)));

        floodGate = HELPER.addBlockAndItem("block.flood_gate",
            () -> new BlockFloodGate(BuildCraftProperties.machine(), "block.flood_gate"));
        autoWorkbenchItems = HELPER.addBlockAndItem("block.autoworkbench.item",
            () -> new BlockAutoWorkbenchItems(BuildCraftProperties.machine(), "block.autoworkbench.item"));
        miningWell = HELPER.addBlockAndItem("block.mining_well",
            () -> new BlockMiningWell(BuildCraftProperties.machine(), "block.mining_well"));
        pump = HELPER.addBlockAndItem("block.pump",
            () -> new BlockPump(BuildCraftProperties.machine(), "block.pump"));
        tube = HELPER.addForcedBlock("block.tube",
            () -> new BlockTube(BuildCraftProperties.machine(), "block.tube"));
        tank = HELPER.addBlockAndItem("block.tank",
            () -> new BlockTank(BuildCraftProperties.machine(), "block.tank"));
        chute = HELPER.addBlockAndItem("block.chute",
            () -> new BlockChute(BuildCraftProperties.machine(), "block.chute"));
        distiller = HELPER.addBlockAndItem("block.distiller",
            () -> new BlockDistiller(BuildCraftProperties.machine(), "block.distiller"));
        heatExchange = HELPER.addBlockAndItem("block.heat_exchange",
            () -> new BlockHeatExchange(BuildCraftProperties.machine(), "block.heat_exchange"));
        waterGel = HELPER.addForcedBlock("block.water_gel",
            () -> new BlockWaterGel(BuildCraftProperties.machine(), "block.water_gel"));

        TILE_FLOOD_GATE = HELPER.addTileEntity("tile.flood_gate", TileFloodGate::new, () -> floodGate.get());
        TILE_PUMP = HELPER.addTileEntity("tile.pump", TilePump::new, () -> pump.get());
        TILE_MINING_WELL = HELPER.addTileEntity("tile.mining_well", TileMiningWell::new, () -> miningWell.get());
        TILE_DISTILLER = HELPER.addTileEntity("tile.distiller", TileDistiller_BC8::new, () -> distiller.get());
        TILE_AUTO_WORKBENCH_ITEMS = HELPER.addTileEntity("tile.auto_workbench_items", TileAutoWorkbenchItems::new, () -> autoWorkbenchItems.get());
        TILE_AUTO_WORKBENCH_FLUIDS = HELPER.addTileEntity("tile.auto_workbench_fluids", TileAutoWorkbenchFluids::new, () -> autoWorkbenchItems.get());
        TILE_CHUTE = HELPER.addTileEntity("tile.chute", TileChute::new, () -> chute.get());
        TILE_HEAT_EXCHANGE = HELPER.addTileEntity("tile.heat_exchange", TileHeatExchange::new, () -> heatExchange.get());
        TILE_TANK = HELPER.addTileEntity("tile.tank", TileTank::new, () -> tank.get());
    }
}
