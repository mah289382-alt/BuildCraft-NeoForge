/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.transport;

import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;

import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;

import buildcraft.api.properties.BuildCraftProperties;

import buildcraft.lib.registry.RegistrationHelper;

import buildcraft.transport.block.BlockFilteredBuffer;
import buildcraft.transport.block.BlockPipeHolder;
import buildcraft.transport.tile.TileFilteredBuffer;
import buildcraft.transport.tile.TilePipeHolder;

public class BCTransportBlocks {
    private static final RegistrationHelper HELPER = new RegistrationHelper();

    public static DeferredBlock<BlockFilteredBuffer> filteredBuffer;
    public static DeferredBlock<BlockPipeHolder> pipeHolder;

    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TileFilteredBuffer>> TILE_FILTERED_BUFFER;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TilePipeHolder>> TILE_PIPE_HOLDER;

    public static void preInit() {
        filteredBuffer = HELPER.addBlockAndItem("block.filtered_buffer",
            () -> new BlockFilteredBuffer(BuildCraftProperties.machine(), "block.filtered_buffer"));
        // Not based on BuildCraftProperties.machine() - that adds requiresCorrectToolForDrops(), but pipes
        // have always broken instantly with any tool/empty hand (matching the original 1.12 0.25 hardness).
        //
        // Porting note: addForcedBlock, not addBlockAndItem - unlike block.filtered_buffer, there's no
        // "item.block.pipe_holder" tag (confirmed via BCTransport's static tag block), since this block has no
        // standalone item form: ItemPipeHolder (one per pipe material/type) represents it in inventory instead.
        pipeHolder = HELPER.addForcedBlock("block.pipe_holder",
            () -> new BlockPipeHolder(
                BlockBehaviour.Properties.of().strength(0.25F, 3.0F).noOcclusion(), "block.pipe_holder"
            ));

        TILE_FILTERED_BUFFER = HELPER.addTileEntity("tile.filtered_buffer", TileFilteredBuffer::new, () -> filteredBuffer.get());
        TILE_PIPE_HOLDER = HELPER.addTileEntity("tile.pipe_holder", TilePipeHolder::new, () -> pipeHolder.get());
    }
}
