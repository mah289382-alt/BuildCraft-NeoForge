/** Copyright (c) 2011-2015, SpaceToad and the BuildCraft Team http://www.mod-buildcraft.com
 * <p/>
 * The BuildCraft API is distributed under the terms of the MIT License. Please check the contents of the license, which
 * should be located as "LICENSE.API" in the BuildCraft source code distribution. */
package buildcraft.transport.stripes;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import buildcraft.api.transport.IStripesActivator;
import buildcraft.api.transport.IStripesHandlerItem;

public enum StripesHandlerPlaceBlock implements IStripesHandlerItem {
    INSTANCE;

    @Override
    public boolean handle(Level world,
                          BlockPos pos,
                          Direction direction,
                          ItemStack stack,
                          Player player,
                          IStripesActivator activator) {
        if (!(stack.getItem() instanceof BlockItem)) {
            return false;
        }
        if (!world.getBlockState(pos.relative(direction)).isAir()) {
            return false;
        }
        // Porting note: Item#onItemUse(Player, Level, BlockPos, InteractionHand, Direction, hitX, hitY, hitZ)
        // is gone - the modern equivalent is Item#useOn(UseOnContext), bundling the same data into a
        // BlockHitResult (location is the block's centre, matching the old 0.5/0.5/0.5 hit coordinates).
        BlockPos targetPos = pos.relative(direction);
        BlockHitResult hitResult = new BlockHitResult(
            Vec3.atCenterOf(targetPos), direction, targetPos, false
        );
        stack.getItem().useOn(new UseOnContext(world, player, InteractionHand.MAIN_HAND, stack, hitResult));
        return true;
    }
}
