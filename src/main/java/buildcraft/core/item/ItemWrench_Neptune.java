/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 * 
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.core.item;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.InteractionResult;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.resources.Identifier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.Level;

import buildcraft.api.blocks.CustomRotationHelper;
import buildcraft.api.tools.IToolWrench;

import buildcraft.lib.item.ItemBC_Neptune;
import buildcraft.lib.misc.AdvancementUtil;
import buildcraft.lib.misc.SoundUtil;

/** <b>Porting note:</b> {@code Item#setMaxStackSize(int)} (1.12.2) -&gt; {@code Item.Properties#stacksTo(int)},
 * passed into the constructor instead (modern {@code Item} properties are immutable post-construction). {@code
 * IToolWrench}'s {@code HitResult} parameters are {@code BlockHitResult} (its own porting note already
 * confirms this - the abstract {@code HitResult} can't be instantiated, only its subclasses). {@code
 * Player#getHeldItem(hand)} -&gt; {@code Player#getItemInHand(hand)}. {@code Player#swingArm(hand)} -&gt;
 * {@code LivingEntity#swing(hand)} (renamed). {@code BlockState#getActualState(IBlockAccess, BlockPos)} (1.12.2,
 * resolving the real renderable/connectable state for blocks like fences/glass panes) is gone - a
 * {@code BlockState} already <i>is</i> the fully-resolved state in modern Minecraft, there's no separate
 * "actual state" layer to query any more. {@code Item#doesSneakBypassUse(ItemStack, IBlockAccess, BlockPos,
 * EntityPlayer)} -&gt; NeoForge's {@code IItemExtension#doesSneakBypassUse(ItemStack, LevelReader, BlockPos,
 * Player)} (note the {@code BlockGetter} -&gt; {@code LevelReader} parameter type change, not just a rename -
 * the override silently failed to bind with the old parameter type). {@code Item#onItemUse(Player, World,
 * BlockPos, EnumHand, EnumFacing, float, float, float)} -&gt; {@code Item#useOn(UseOnContext)}, bundling the
 * same info into one object (see {@code TemplateHandlerDefault} for the same fix and the reasoning behind
 * rebuilding a {@link BlockHitResult} from {@code UseOnContext}'s public accessors, since {@code
 * UseOnContext#getHitResult()} itself is {@code protected}). The old commented-out "FIXME: disabled world
 * check" workaround is no longer needed - {@code LivingEntity#swing} already runs correctly on both
 * sides without needing a client-side check here. */
public class ItemWrench_Neptune extends ItemBC_Neptune implements IToolWrench {
    private static final Identifier ADVANCEMENT = Identifier.parse("buildcraftcore:wrenched");

    public ItemWrench_Neptune(String id) {
        super(id, new Item.Properties().stacksTo(1));
    }

    @Override
    public boolean canWrench(Player player, InteractionHand hand, ItemStack wrench, BlockHitResult rayTrace) {
        return true;
    }

    @Override
    public void wrenchUsed(Player player, InteractionHand hand, ItemStack wrench, BlockHitResult rayTrace) {
        AdvancementUtil.unlockAdvancement(player, ADVANCEMENT);
        player.swing(hand);
    }

    @Override
    public boolean doesSneakBypassUse(ItemStack stack, LevelReader world, BlockPos pos, Player player) {
        return false;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level world = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Direction side = context.getClickedFace();
        BlockState state = world.getBlockState(pos);
        InteractionResult result = CustomRotationHelper.INSTANCE.attemptRotateBlock(world, pos, state, side);
        Player player = context.getPlayer();
        if (result == InteractionResult.SUCCESS && player != null) {
            BlockHitResult rayTrace = new BlockHitResult(context.getClickLocation(), side, pos, context.isInside());
            wrenchUsed(player, context.getHand(), context.getItemInHand(), rayTrace);
        }
        SoundUtil.playSlideSound(world, pos, state, result);
        return result;
    }
}
