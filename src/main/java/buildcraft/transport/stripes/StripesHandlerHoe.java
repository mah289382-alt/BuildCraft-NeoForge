/**
 * Copyright (c) 2011-2015, SpaceToad and the BuildCraft Team http://www.mod-buildcraft.com
 * <p/>
 * The BuildCraft API is distributed under the terms of the MIT License. Please check the contents of the license, which
 * should be located as "LICENSE.API" in the BuildCraft source code distribution.
 */
package buildcraft.transport.stripes;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.InteractionResult;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import buildcraft.api.transport.IStripesActivator;
import buildcraft.api.transport.IStripesHandlerItem;

/** <b>Porting note:</b> {@code net.minecraft.item.ItemHoe} doesn't exist - confirmed the real modern class is
 * {@code net.minecraft.world.item.HoeItem}. {@code ItemStack#onItemUse(player, world, pos, hand, facing, hitX,
 * hitY, hitZ)} is now private - confirmed the real public entry point is {@code ItemStack#useOn(UseOnContext)},
 * which needs a real {@link BlockHitResult} built from the target position/face instead of separate
 * pos/facing/hitX/Y/Z parameters. */
public enum StripesHandlerHoe implements IStripesHandlerItem {
    INSTANCE;

    @Override
    public boolean handle(Level world,
                          BlockPos pos,
                          Direction direction,
                          ItemStack stack,
                          Player player,
                          IStripesActivator activator) {

        if (!(stack.getItem() instanceof HoeItem)) {
            return false;
        }

        pos = pos.relative(direction);
        if (useHoeOn(stack, player, world, pos) != InteractionResult.PASS) {
            return true;
        }

        if (direction != Direction.UP && useHoeOn(stack, player, world, pos.below()) != InteractionResult.PASS) {
            return true;
        }

        return false;
    }

    private static InteractionResult useHoeOn(ItemStack stack, Player player, Level world, BlockPos pos) {
        BlockHitResult hitResult = new BlockHitResult(Vec3.atBottomCenterOf(pos), Direction.UP, pos, false);
        UseOnContext context = new UseOnContext(world, player, InteractionHand.MAIN_HAND, stack, hitResult);
        return stack.useOn(context);
    }

}
