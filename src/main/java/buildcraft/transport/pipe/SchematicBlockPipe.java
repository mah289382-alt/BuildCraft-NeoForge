/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.transport.pipe;

import java.util.List;

import javax.annotation.Nonnull;

import com.google.common.collect.ImmutableList;

import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;

import buildcraft.api.core.InvalidInputDataException;
import buildcraft.api.schematics.ISchematicBlock;
import buildcraft.api.schematics.SchematicBlockContext;
import buildcraft.api.transport.pipe.PipeApi;
import buildcraft.api.transport.pipe.PipeDefinition;

import buildcraft.lib.misc.NBTUtilBC;

import buildcraft.transport.BCTransportBlocks;
import buildcraft.transport.item.ItemPipeHolder;

public class SchematicBlockPipe implements ISchematicBlock {
    private CompoundTag tileNbt;
    private Rotation tileRotation = Rotation.NONE;

    // Porting note: BCTransportBlocks#pipeHolder is a DeferredBlock (a registry holder), not a Block itself -
    // compare against its real block instance via #get().
    public static boolean predicate(SchematicBlockContext context) {
        return context.world.getBlockState(context.pos).getBlock() == BCTransportBlocks.pipeHolder.get();
    }

    // Porting note: BlockEntity#serializeNBT() is gone - the real modern equivalent needs a
    // HolderLookup.Provider, obtained via Level#registryAccess().
    @Override
    public void init(SchematicBlockContext context) {
        BlockEntity tileEntity = context.world.getBlockEntity(context.pos);
        if (tileEntity == null) {
            throw new IllegalStateException();
        }
        tileNbt = tileEntity.saveWithFullMetadata(context.world.registryAccess());
    }

    @Nonnull
    @Override
    public List<ItemStack> computeRequiredItems() {
        try {
            ImmutableList.Builder<ItemStack> builder = ImmutableList.builder();
            PipeDefinition definition = PipeRegistry.INSTANCE.loadDefinition(
                tileNbt.getCompoundOrEmpty("pipe").getStringOr("def", "")
            );
            DyeColor color = NBTUtilBC.readEnum(
                tileNbt.getCompoundOrEmpty("pipe").get("col"),
                DyeColor.class
            );
            Item item = (Item) PipeApi.pipeRegistry.getItemForPipe(definition);
            // Porting note: ItemStack's old (Item, count, metadata) ctor is gone - metadata subtypes don't
            // exist anymore. The pipe's colour is stored as ItemPipeHolder's own NBT-backed colour (see that
            // class's porting note), written via its getStack(DyeColor) helper rather than constructing the
            // stack directly (matching the same fix already applied to Pipe#addDrops).
            if (item instanceof ItemPipeHolder itemPipeHolder) {
                builder.add(itemPipeHolder.getStack(color));
            } else if (item != null) {
                builder.add(new ItemStack(item));
            }
            return builder.build();
        } catch (InvalidInputDataException e) {
            throw new RuntimeException(e);
        }
    }

    // Porting note: Rotation#add(Rotation) was renamed to getRotated(Rotation).
    @Override
    public SchematicBlockPipe getRotated(Rotation rotation) {
        SchematicBlockPipe schematicBlock = new SchematicBlockPipe();
        schematicBlock.tileNbt = tileNbt;
        schematicBlock.tileRotation = tileRotation.getRotated(rotation);
        return schematicBlock;
    }

    @Override
    public boolean canBuild(Level world, BlockPos blockPos) {
        return world.getBlockState(blockPos).isAir();
    }

    // Porting note: TileEntity#create(World, NBTTagCompound) (a static factory that both constructed and
    // deserialized the tile in one step) is gone, along with BlockEntity#setWorld(Level)/Level#setTileEntity
    // (BlockPos, BlockEntity)/BlockEntity#rotate(Rotation). The real modern pattern (matching the established
    // SchematicBlockDefault#build/buildWithoutChecks convention) is: placing the block via #setBlock(...)
    // already creates a blank BlockEntity automatically (BlockPipeHolder is an EntityBlock), so just fetch it
    // back via #getBlockEntity(BlockPos) and load the saved NBT into that existing instance, then notify via
    // #blockEntityChanged(BlockPos). DeferredBlock#defaultBlockState() doesn't exist either - #get() first.
    // tileRotation's own application has no modern equivalent (BlockEntity#rotate(Rotation) is gone with no
    // replacement, and unlike SchematicBlockDefault's block-level JsonRule rotation rules, pipes have no
    // per-field NBT rotation mechanism at all) - flagged here rather than silently dropped; blueprint-rotated
    // pipes will currently place with their original, unrotated wire/pluggable-side data.
    @SuppressWarnings("Duplicates")
    @Override
    public boolean build(Level world, BlockPos blockPos) {
        if (world.setBlock(blockPos, BCTransportBlocks.pipeHolder.get().defaultBlockState(), 11)) {
            BlockEntity tileEntity = world.getBlockEntity(blockPos);
            if (tileEntity != null) {
                tileEntity.loadWithComponents(
                    TagValueInput.create(ProblemReporter.DISCARDING, world.registryAccess(), tileNbt)
                );
                world.blockEntityChanged(blockPos);
                return true;
            }
        }
        return false;
    }

    @SuppressWarnings("Duplicates")
    @Override
    public boolean buildWithoutChecks(Level world, BlockPos blockPos) {
        if (world.setBlock(blockPos, BCTransportBlocks.pipeHolder.get().defaultBlockState(), 0)) {
            BlockEntity tileEntity = world.getBlockEntity(blockPos);
            if (tileEntity != null) {
                tileEntity.loadWithComponents(
                    TagValueInput.create(ProblemReporter.DISCARDING, world.registryAccess(), tileNbt)
                );
                world.blockEntityChanged(blockPos);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean isBuilt(Level world, BlockPos blockPos) {
        return world.getBlockState(blockPos).getBlock() == BCTransportBlocks.pipeHolder.get();
    }

    @Override
    public CompoundTag serializeNBT() {
        CompoundTag nbt = new CompoundTag();
        nbt.put("tileNbt", tileNbt);
        nbt.put("tileRotation", NBTUtilBC.writeEnum(tileRotation));
        return nbt;
    }

    @Override
    public void deserializeNBT(CompoundTag nbt) throws InvalidInputDataException {
        tileNbt = nbt.getCompoundOrEmpty("tileNbt");
        tileRotation = NBTUtilBC.readEnum(nbt.get("tileRotation"), Rotation.class);
    }
}
