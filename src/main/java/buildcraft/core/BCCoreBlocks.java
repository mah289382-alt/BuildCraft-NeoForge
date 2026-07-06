/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.core;

import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;

import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;

import buildcraft.api.enums.EnumEngineType;
import buildcraft.api.properties.BuildCraftProperties;

import buildcraft.lib.BCLib;
import buildcraft.lib.registry.RegistrationHelper;

import buildcraft.core.block.BlockDecoration;
import buildcraft.core.block.BlockEngine_BC8;
import buildcraft.core.block.BlockMarkerPath;
import buildcraft.core.block.BlockMarkerVolume;
import buildcraft.core.block.BlockPowerConsumerTester;
import buildcraft.core.block.BlockSpring;
import buildcraft.core.item.ItemBlockDecorated;
import buildcraft.core.item.ItemBlockSpring;
import buildcraft.core.item.ItemEngine_BC8;
import buildcraft.core.tile.TileEngineCreative;
import buildcraft.core.tile.TileEngineRedstone_BC8;
import buildcraft.core.tile.TileMarkerPath;
import buildcraft.core.tile.TileMarkerVolume;
import buildcraft.core.tile.TilePowerConsumerTester;

public class BCCoreBlocks {

    private static final RegistrationHelper HELPER = new RegistrationHelper();

    public static DeferredBlock<BlockEngine_BC8> engine;
    public static DeferredBlock<BlockSpring> spring;
    public static DeferredBlock<BlockDecoration> decorated;
    public static DeferredBlock<BlockMarkerVolume> markerVolume;
    public static DeferredBlock<BlockMarkerPath> markerPath;
    public static DeferredBlock<BlockPowerConsumerTester> powerTester;

    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TileMarkerVolume>> TILE_MARKER_VOLUME;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TileMarkerPath>> TILE_MARKER_PATH;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TileEngineRedstone_BC8>> TILE_ENGINE_WOOD;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TileEngineCreative>> TILE_ENGINE_CREATIVE;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TilePowerConsumerTester>> TILE_POWER_TESTER;

    public static void preInit() {
        spring = HELPER.addForcedBlock("block.spring", () -> new BlockSpring(BuildCraftProperties.machine(), "block.spring"));
        HELPER.addItem("item.block.spring", () -> new ItemBlockSpring(spring.get()));

        decorated = HELPER.addForcedBlock("block.decorated", () -> new BlockDecoration(BlockBehaviour.Properties.of(), "block.decorated"));
        HELPER.addItem("item.block.decorated", () -> new ItemBlockDecorated(decorated.get()));

        markerVolume = HELPER.addBlockAndItem("block.marker.volume", () -> new BlockMarkerVolume(BuildCraftProperties.machine(), "block.marker.volume"));
        markerPath = HELPER.addBlockAndItem("block.marker.path", () -> new BlockMarkerPath(BuildCraftProperties.machine(), "block.marker.path"));

        if (BCLib.DEV) {
            powerTester = HELPER.addBlockAndItem("block.power_tester", () -> new BlockPowerConsumerTester(BuildCraftProperties.machine(), "block.power_tester"));
        }

        // noOcclusion: the engine renders entirely via its BlockEntityRenderer (RenderShape.INVISIBLE) - without
        // this the block still counts as a full opaque cube for light/culling and shows up as a black void.
        engine = HELPER.addForcedBlock("block.engine.bc", () -> new BlockEngine_BC8(BuildCraftProperties.machine().noOcclusion(), "block.engine.bc"));
        HELPER.addItem("item.block.engine.bc", () -> new ItemEngine_BC8<EnumEngineType>(engine.get()));

        TILE_MARKER_VOLUME = HELPER.addTileEntity("tile.marker.volume", TileMarkerVolume::new, () -> markerVolume.get());
        TILE_MARKER_PATH = HELPER.addTileEntity("tile.marker.path", TileMarkerPath::new, () -> markerPath.get());
        TILE_ENGINE_WOOD = HELPER.addTileEntity("tile.engine.wood", TileEngineRedstone_BC8::new, () -> engine.get());
        TILE_ENGINE_CREATIVE = HELPER.addTileEntity("tile.engine.creative", TileEngineCreative::new, () -> engine.get());
        if (BCLib.DEV) {
            TILE_POWER_TESTER = HELPER.addTileEntity("tile.power_tester", TilePowerConsumerTester::new, () -> powerTester.get());
        }
    }

    // Porting note: DeferredBlock#get() throws "Trying to access unbound value" if called before the
    // RegisterEvent has fired - this used to run synchronously in preInit() (mod construction), well before
    // that. registerEngine(...) also itself calls BuiltInRegistries.BLOCK.getKey(this), which similarly needs
    // the block to already be registered. Deferred to here, called from BCCore's onCommonSetup
    // (FMLCommonSetupEvent), which fires after registration completes.
    public static void commonSetup() {
        if (engine != null) {
            engine.get().registerEngine(EnumEngineType.WOOD, TileEngineRedstone_BC8::new);
            engine.get().registerEngine(EnumEngineType.CREATIVE, TileEngineCreative::new);
        }
    }
}
