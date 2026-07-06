/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.robotics;

import net.minecraft.world.level.block.entity.BlockEntityType;

import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;

import buildcraft.api.properties.BuildCraftProperties;

import buildcraft.lib.registry.RegistrationHelper;

import buildcraft.robotics.block.BlockZonePlanner;
import buildcraft.robotics.tile.TileZonePlanner;

/** <b>Porting note:</b> {@code Material} (1.12 block-classification) is gone - block behaviour is now configured
 * via {@link buildcraft.api.properties.BuildCraftProperties#machine()} instead, the same factory every other BC
 * machine block in this port already uses regardless of its original 1.12 {@code Material} value.
 * {@code RegistrationHelper#registerTile} was renamed {@code addTileEntity} and now needs a
 * {@code (BlockPos, BlockState)} constructor reference plus the owning block's supplier, instead of just a
 * {@code Class}. */
public class BCRoboticsBlocks {
    private static final RegistrationHelper HELPER = new RegistrationHelper();

    public static DeferredBlock<BlockZonePlanner> zonePlanner;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TileZonePlanner>> TILE_ZONE_PLANNER;

    public static void preInit() {
        zonePlanner = HELPER.addBlockAndItem("block.zone_planner",
            () -> new BlockZonePlanner(BuildCraftProperties.machine(), "block.zone_planner"));

        TILE_ZONE_PLANNER = HELPER.addTileEntity("tile.zone_planner", TileZonePlanner::new, () -> zonePlanner.get());
    }
}
