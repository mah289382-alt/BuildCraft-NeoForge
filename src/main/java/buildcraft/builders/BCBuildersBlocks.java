/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.builders;

import net.minecraft.world.level.block.entity.BlockEntityType;

import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;

import buildcraft.api.properties.BuildCraftProperties;

import buildcraft.lib.registry.RegistrationHelper;

import buildcraft.builders.block.BlockArchitectTable;
import buildcraft.builders.block.BlockBuilder;
import buildcraft.builders.block.BlockElectronicLibrary;
import buildcraft.builders.block.BlockFiller;
import buildcraft.builders.block.BlockFrame;
import buildcraft.builders.block.BlockQuarry;
import buildcraft.builders.block.BlockReplacer;
import buildcraft.builders.tile.TileArchitectTable;
import buildcraft.builders.tile.TileBuilder;
import buildcraft.builders.tile.TileElectronicLibrary;
import buildcraft.builders.tile.TileFiller;
import buildcraft.builders.tile.TileQuarry;
import buildcraft.builders.tile.TileReplacer;

public class BCBuildersBlocks {

    private static final RegistrationHelper HELPER = new RegistrationHelper();

    public static DeferredBlock<BlockFiller> filler;
    public static DeferredBlock<BlockBuilder> builder;
    public static DeferredBlock<BlockArchitectTable> architect;
    public static DeferredBlock<BlockElectronicLibrary> library;
    public static DeferredBlock<BlockReplacer> replacer;
    public static DeferredBlock<BlockFrame> frame;
    public static DeferredBlock<BlockQuarry> quarry;

    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TileFiller>> TILE_FILLER;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TileBuilder>> TILE_BUILDER;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TileArchitectTable>> TILE_ARCHITECT;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TileElectronicLibrary>> TILE_LIBRARY;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TileReplacer>> TILE_REPLACER;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TileQuarry>> TILE_QUARRY;

    public static void fmlPreInit() {
        filler = HELPER.addBlockAndItem("block.filler", () -> new BlockFiller(BuildCraftProperties.machine(), "block.filler"));
        builder = HELPER.addBlockAndItem("block.builder", () -> new BlockBuilder(BuildCraftProperties.machine(), "block.builder"));
        architect = HELPER.addBlockAndItem("block.architect", () -> new BlockArchitectTable(BuildCraftProperties.machine(), "block.architect"));
        library = HELPER.addBlockAndItem("block.library", () -> new BlockElectronicLibrary(BuildCraftProperties.machine(), "block.library"));
        replacer = HELPER.addBlockAndItem("block.replacer", () -> new BlockReplacer(BuildCraftProperties.machine(), "block.replacer"));
        frame = HELPER.addBlockAndItem("block.frame", () -> new BlockFrame(BuildCraftProperties.machine(), "block.frame"));
        quarry = HELPER.addBlockAndItem("block.quarry", () -> new BlockQuarry(BuildCraftProperties.machine(), "block.quarry"));

        // Porting note: this used to be a separate fmlInit(), called from onCommonSetup (FMLCommonSetupEvent) -
        // but addTileEntity(...) itself (the registration call, not the deferred block/tile construction inside
        // it) must run before RegisterEvent has fired for BLOCK_ENTITY_TYPE, same as every other module's tile
        // registration. FMLCommonSetupEvent fires strictly after every RegisterEvent has already completed, so
        // calling this from there throws "Cannot register new entries to DeferredRegister after RegisterEvent
        // has been fired." - merged into fmlPreInit() (called from the mod constructor) instead.
        TILE_FILLER = HELPER.addTileEntity("tile.filler", TileFiller::new, () -> filler.get());
        TILE_BUILDER = HELPER.addTileEntity("tile.builder", TileBuilder::new, () -> builder.get());
        TILE_ARCHITECT = HELPER.addTileEntity("tile.architect", TileArchitectTable::new, () -> architect.get());
        TILE_LIBRARY = HELPER.addTileEntity("tile.library", TileElectronicLibrary::new, () -> library.get());
        TILE_REPLACER = HELPER.addTileEntity("tile.replacer", TileReplacer::new, () -> replacer.get());
        TILE_QUARRY = HELPER.addTileEntity("tile.quarry", TileQuarry::new, () -> quarry.get());
    }
}
