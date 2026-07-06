/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.silicon;

import net.minecraft.world.level.block.entity.BlockEntityType;

import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;

import buildcraft.api.enums.EnumLaserTableType;
import buildcraft.api.properties.BuildCraftProperties;

import buildcraft.lib.BCLib;
import buildcraft.lib.registry.RegistrationHelper;

import buildcraft.silicon.block.BlockLaser;
import buildcraft.silicon.block.BlockLaserTable;
import buildcraft.silicon.tile.TileAdvancedCraftingTable;
import buildcraft.silicon.tile.TileAssemblyTable;
import buildcraft.silicon.tile.TileChargingTable;
import buildcraft.silicon.tile.TileIntegrationTable;
import buildcraft.silicon.tile.TileLaser;
import buildcraft.silicon.tile.TileProgrammingTable_Neptune;

/** <b>Porting note:</b> {@code Material} (1.12 block-classification) is gone - replaced by
 * {@link BuildCraftProperties#machine()}, the same factory every other BC machine block in this port already
 * uses. {@code RegistrationHelper#registerTile} was renamed {@code addTileEntity} and now needs a
 * {@code (BlockPos, BlockState)} constructor reference plus the owning block's supplier, instead of just a
 * {@code Class} - each laser-table tile class (and {@code TileLaser}/{@code TileLaserTableBase}) needed a real
 * constructor added/fixed to match (they previously relied on a no-arg constructor with no
 * {@link BlockEntityType} reference at all). */
public class BCSiliconBlocks {
    private static final RegistrationHelper HELPER = new RegistrationHelper();

    public static DeferredBlock<BlockLaser> laser;
    public static DeferredBlock<BlockLaserTable> assemblyTable;
    public static DeferredBlock<BlockLaserTable> advancedCraftingTable;
    public static DeferredBlock<BlockLaserTable> integrationTable;
    public static DeferredBlock<BlockLaserTable> chargingTable;
    public static DeferredBlock<BlockLaserTable> programmingTable;

    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TileLaser>> TILE_LASER;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TileAssemblyTable>> TILE_ASSEMBLY_TABLE;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TileAdvancedCraftingTable>> TILE_ADVANCED_CRAFTING_TABLE;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TileIntegrationTable>> TILE_INTEGRATION_TABLE;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TileChargingTable>> TILE_CHARGING_TABLE;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TileProgrammingTable_Neptune>> TILE_PROGRAMMING_TABLE;

    public static void preInit() {
        laser = HELPER.addBlockAndItem("block.laser", () -> new BlockLaser(BuildCraftProperties.machine(), "block.laser"));
        assemblyTable = createLaserTable(EnumLaserTableType.ASSEMBLY_TABLE, "block.assembly_table");
        advancedCraftingTable = createLaserTable(EnumLaserTableType.ADVANCED_CRAFTING_TABLE, "block.advanced_crafting_table");
        integrationTable = createLaserTable(EnumLaserTableType.INTEGRATION_TABLE, "block.integration_table");
        if (BCLib.DEV) {
            chargingTable = createLaserTable(EnumLaserTableType.CHARGING_TABLE, "block.charging_table");
            programmingTable = createLaserTable(EnumLaserTableType.PROGRAMMING_TABLE, "block.programming_table");
        }

        TILE_LASER = HELPER.addTileEntity("tile.laser", TileLaser::new, () -> laser.get());
        TILE_ASSEMBLY_TABLE = HELPER.addTileEntity("tile.assembly_table", TileAssemblyTable::new, () -> assemblyTable.get());
        TILE_ADVANCED_CRAFTING_TABLE = HELPER.addTileEntity(
            "tile.advanced_crafting_table", TileAdvancedCraftingTable::new, () -> advancedCraftingTable.get()
        );
        TILE_INTEGRATION_TABLE =
            HELPER.addTileEntity("tile.integration_table", TileIntegrationTable::new, () -> integrationTable.get());
        if (BCLib.DEV) {
            TILE_CHARGING_TABLE =
                HELPER.addTileEntity("tile.charging_table", TileChargingTable::new, () -> chargingTable.get());
            TILE_PROGRAMMING_TABLE = HELPER.addTileEntity(
                "tile.programming_table", TileProgrammingTable_Neptune::new, () -> programmingTable.get()
            );
        }
    }

    private static DeferredBlock<BlockLaserTable> createLaserTable(EnumLaserTableType type, String id) {
        return HELPER.addBlockAndItem(id, () -> new BlockLaserTable(type, BuildCraftProperties.machine(), id));
    }
}
