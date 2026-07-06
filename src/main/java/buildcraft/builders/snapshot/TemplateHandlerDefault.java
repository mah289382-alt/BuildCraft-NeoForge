/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.builders.snapshot;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.InteractionResult;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import buildcraft.api.template.ITemplateHandler;

public enum TemplateHandlerDefault implements ITemplateHandler {
    INSTANCE;

    /** <b>Porting note:</b> {@code ItemStack#onItemUse(EntityPlayer, World, BlockPos, EnumHand, EnumFacing,
     * float, float, float)} (1.12.2) is gone - the real per-stack right-click-on-block hook is now {@code
     * Item#useOn(UseOnContext)}, bundling the same level/pos/hand/player/face/hit-position info into a single
     * {@link UseOnContext} (built here from a {@link BlockHitResult}, computed from the same {@code (0.5, 0.0,
     * 0.5)} fractional hit position the old call used). {@code Player#getActiveHand()} (1.12.2, the hand
     * currently performing an active item-use action, e.g. drawing a bow) -&gt; {@code
     * LivingEntity#getUsedItemHand()} (the same narrow concept, just renamed). */
    @Override
    public boolean handle(Level world, BlockPos pos, Player player, ItemStack stack) {
        InteractionHand hand = player.getUsedItemHand();
        Vec3 hitLocation = Vec3.atLowerCornerOf(pos).add(0.5, 0.0, 0.5);
        BlockHitResult hitResult = new BlockHitResult(hitLocation, Direction.UP, pos, false);
        // The 3-arg UseOnContext constructor pulls the ItemStack from player.getItemInHand(hand) - we need the
        // exact `stack` instance passed into this method instead, so the 5-arg constructor is used here.
        UseOnContext context = new UseOnContext(world, player, hand, stack, hitResult);
        return stack.getItem().useOn(context) == InteractionResult.SUCCESS;
    }
}
