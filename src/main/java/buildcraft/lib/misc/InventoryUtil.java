/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.misc;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.annotation.Nonnull;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;

import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import buildcraft.api.inventory.IItemTransactor;
import buildcraft.api.transport.IInjectable;

import buildcraft.lib.inventory.ItemTransactorHelper;

public class InventoryUtil {
    // Drops

    public static void dropAll(Level world, Vec3 vec, ResourceHandler<ItemResource> handler) {
        dropAll(world, vec.x, vec.y, vec.z, handler);
    }

    public static void dropAll(Level world, BlockPos pos, ResourceHandler<ItemResource> handler) {
        dropAll(world, pos.getX(), pos.getY(), pos.getZ(), handler);
    }

    public static void dropAll(Level world, double x, double y, double z, ResourceHandler<ItemResource> handler) {
        for (int i = 0; i < handler.size(); i++) {
            try (Transaction tx = Transaction.openRoot()) {
                ItemResource resource = handler.getResource(i);
                if (resource.isEmpty()) continue;
                int extracted = handler.extract(i, resource, Integer.MAX_VALUE, tx);
                tx.commit();
                drop(world, x, y, z, resource.toStack(extracted));
            }
        }
    }

    public static void dropAll(Level world, BlockPos pos, NonNullList<ItemStack> toDrop) {
        for (ItemStack stack : toDrop) {
            if (stack == null) {
                throw new NullPointerException("Null stack!");
            }
            drop(world, pos, stack);
        }
    }

    public static void drop(Level world, BlockPos pos, @Nonnull ItemStack stack) {
        // Porting note: Block#spawnAsEntity(Level, BlockPos, ItemStack) was renamed to #popResource(...).
        Block.popResource(world, pos, stack);
    }

    public static void drop(Level world, Vec3 vec, @Nonnull ItemStack stack) {
        drop(world, vec.x, vec.y, vec.z, stack);
    }

    public static void drop(Level world, double x, double y, double z, @Nonnull ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        ItemEntity entity = new ItemEntity(world, x, y, z, stack);
        world.addFreshEntity(entity);
    }

    // Sending items around

    /** @return The leftover stack */
    @Nonnull
    public static ItemStack addToRandomInventory(Level world, BlockPos pos, @Nonnull ItemStack stack) {
        if (stack.isEmpty()) {
            return StackUtil.EMPTY;
        }
        List<Direction> toTry = new ArrayList<>(6);
        Collections.addAll(toTry, Direction.values());
        Collections.shuffle(toTry);
        for (Direction face : toTry) {
            BlockEntity tile = world.getBlockEntity(pos.relative(face));
            IItemTransactor transactor = ItemTransactorHelper.getTransactor(tile, face.getOpposite());
            stack = transactor.insert(stack, false, false);
            if (stack.isEmpty()) {
                return StackUtil.EMPTY;
            }
        }
        return stack;
    }

    /** Look around the tile given in parameter in all 6 position, tries to add the items to a random injectable tile
     * around. Will make sure that the location the items are coming from (identified by the {@code ignore}
     * parameter) isn't used again so that entities don't go backwards. Returns true if successful, false otherwise. */
    @Nonnull
    public static ItemStack addToRandomInjectable(Level world, BlockPos pos, Direction ignore,
        @Nonnull ItemStack stack) {
        if (stack.isEmpty()) {
            return StackUtil.EMPTY;
        }
        List<Direction> toTry = new ArrayList<>(6);
        Collections.addAll(toTry, Direction.values());
        Collections.shuffle(toTry);
        for (Direction face : toTry) {
            if (face == ignore) continue;
            BlockEntity tile = world.getBlockEntity(pos.relative(face));
            IInjectable injectable = ItemTransactorHelper.getInjectable(tile, face.getOpposite());
            stack = injectable.injectItem(stack, true, face.getOpposite(), null, 0);
            if (stack.isEmpty()) {
                return StackUtil.EMPTY;
            }
        }
        return stack;
    }

    /** Attempts to add the given stack to the best acceptor, in this order: {@code ResourceHandler<ItemResource>} instances,
     * {@link IInjectable} instances, and finally dropping it down on the ground. */
    public static void addToBestAcceptor(Level world, BlockPos pos, Direction ignore, @Nonnull ItemStack stack) {
        stack = addToRandomInjectable(world, pos, ignore, stack);
        stack = addToRandomInventory(world, pos, stack);
        drop(world, pos, stack);
    }

    /** Adds every stack from src to dst. Doesn't add empty stacks. */
    public static void addAll(ResourceHandler<ItemResource> src, NonNullList<ItemStack> dst) {
        for (int i = 0; i < src.size(); i++) {
            ItemStack stack = src.getResource(i).toStack(src.getAmountAsInt(i));
            if (!stack.isEmpty()) {
                dst.add(stack);
            }
        }
    }

    /** Adds the given {@link ItemStack} to the player's inventory, or drops it in front of them if there was not enough
     * room. */
    public static void addToPlayer(Player player, ItemStack stack) {
        if (player.getInventory().add(stack)) {
            // Porting note: Player#inventoryContainer -> containerMenu; AbstractContainerMenu#detectAndSendChanges()
            // was renamed to broadcastChanges().
            player.containerMenu.broadcastChanges();
        } else {
            // Porting note: Player#dropItem(ItemStack, boolean, boolean) is gone - the modern #drop(ItemStack,
            // boolean) only takes a thrownFromHand flag (the old 1.12 "traceItem" flag had no real effect by
            // that point anyway).
            player.drop(stack, false);
        }
    }

    // NBT migration
}
