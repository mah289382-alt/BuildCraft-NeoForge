/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.transport.stripes;

import java.util.List;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import net.neoforged.neoforge.common.IShearable;

import buildcraft.api.transport.IStripesActivator;
import buildcraft.api.transport.IStripesHandlerItem;

/** <b>Porting note:</b> {@code net.minecraft.item.ItemShears} -&gt; {@code net.minecraft.world.item.ShearsItem}.
 * {@code net.minecraftforge.common.IShearable} moved to {@code net.neoforged.neoforge.common.IShearable}, with
 * a real signature change confirmed by reading its current source directly: both {@code isShearable}/{@code
 * onSheared} now take the (possibly-null) {@link Player} as their first parameter, and {@code onSheared} no
 * longer takes a {@code fortune} int. {@code ItemStack#attemptDamageItem(amount, random, player)} (returning a
 * boolean "did it break") doesn't exist - confirmed the real modern equivalent is {@code ItemStack#hurtAndBreak
 * (int, ServerLevel, ServerPlayer, Consumer<Item>)}, which takes the damage source level explicitly and fires
 * its {@code onBreak} callback instead of returning a boolean - the original's "shrink the stack if the damage
 * broke it" logic moves into that callback. {@code Player#getRNG()} -&gt; {@code Entity#getRandom()} (the real
 * accessor, inherited from {@code LivingEntity}/{@code Entity}, confirmed via {@code IShearable}'s own source
 * using it the same way). {@code World#setBlockState(pos, AIR, 11)}'s "Might become obsolete" comment was a
 * 1.12-era note about flag {@code 11} possibly changing meaning in a future MC version - unrelated to this
 * port, flags are unchanged, so the call itself is kept as-is (just the API rename {@code setBlockState} -&gt;
 * {@code setBlock}, already correct in this file). */
public enum StripesHandlerShears implements IStripesHandlerItem {
    INSTANCE;

    @Override
    public boolean handle(Level world,
                          BlockPos pos,
                          Direction direction,
                          ItemStack stack,
                          Player player,
                          IStripesActivator activator) {
        if (!(stack.getItem() instanceof ShearsItem)) {
            return false;
        }

        pos = pos.relative(direction);
        BlockState state = world.getBlockState(pos);
        Block block = state.getBlock();

        if (block instanceof IShearable shearableBlock) {
            if (shearableBlock.isShearable(player, stack, world, pos)) {
                List<ItemStack> drops = shearableBlock.onSheared(player, stack, world, pos);
                if (world instanceof ServerLevel serverLevel) {
                    stack.hurtAndBreak(1, serverLevel, player instanceof ServerPlayer sp ? sp : null,
                        item -> stack.shrink(1));
                }
                world.setBlock(pos, Blocks.AIR.defaultBlockState(), 11);
                for (ItemStack dropStack : drops) {
                    activator.sendItem(dropStack, direction);
                }
                return true;
            }
        }
        return false;
    }
}
