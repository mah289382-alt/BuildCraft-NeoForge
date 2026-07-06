/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.core.item;

import javax.annotation.Nonnull;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionResult;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;

import buildcraft.api.blocks.CustomPaintHelper;

import buildcraft.lib.item.ItemBC_Neptune;
import buildcraft.lib.misc.ColourUtil;
import buildcraft.lib.misc.NBTUtilBC;
import buildcraft.lib.misc.ParticleUtil;
import buildcraft.lib.misc.SoundUtil;
import buildcraft.lib.misc.StackUtil;

/** <b>Porting note:</b> 1.12's metadata-based item subtypes ({@code setHasSubtypes}, {@code addModelVariants},
 * {@code DyeColor.getMetadata()}/{@code byMetadata()}, the 3-arg {@code ItemStack(Item, count, meta)} constructor)
 * were removed entirely in the 1.13 "flattening" - there is no NeoForge 1.21 equivalent. Since the brush's actual
 * state (colour + uses-left) was already round-tripped through NBT (only the *selection* of which colour a stack
 * represented went through metadata), this is rewritten as a single registered item whose colour and uses-left
 * both live in NBT - {@code DyeColor.getId()}/{@code byId()} (the direct renames of the removed
 * {@code getMetadata()}/{@code byMetadata()}) are reused for the stored value so the on-disk representation is
 * unchanged in spirit. The per-colour distinct inventory icon (driven by the old per-metadata model variants) is
 * not reproduced here - that would need a component-keyed custom item model, which is being tracked as a separate,
 * mod-wide concern shared by every other item that used to rely on metadata variants (ItemBlockDecorated,
 * ItemPlastic, ItemWire, ItemRedstoneChipset, etc.) rather than re-solved ad-hoc per item.
 * <p>
 * {@code Item.getFontRenderer(ItemStack)} (the hook used to give this item's name/tooltip text a special font) was
 * also removed - the modern replacement is a per-item {@code IClientItemExtensions.getFont(...)} registered via
 * {@code RegisterClientExtensionsEvent} (see {@code BCCoreModels.onRegisterClientExtensions}), not an override on
 * the {@code Item} subclass itself. */
public class ItemPaintbrush_BC8 extends ItemBC_Neptune {
    private static final String DAMAGE = "damage";
    private static final String COLOUR = "colour";
    private static final int MAX_USES = 64;

    public ItemPaintbrush_BC8(String id) {
        super(id, new Item.Properties().stacksTo(1));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.FAIL;
        }
        ItemStack stack = StackUtil.asNonNull(context.getItemInHand());
        Brush brush = new Brush(stack);
        Level world = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Vec3 hitPos = context.getClickLocation();
        Direction facing = context.getClickedFace();
        if (brush.useOnBlock(world, pos, world.getBlockState(pos), hitPos, facing, player)) {
            ItemStack newStack = brush.save(stack);
            if (!newStack.isEmpty()) {
                player.setItemInHand(context.getHand(), newStack);
            }
            // We just changed the brush's NBT state
            player.containerMenu.broadcastChanges();
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.FAIL;
    }

    public Brush getBrushFromStack(ItemStack stack) {
        return new Brush(stack);
    }

    @Override
    public Component getName(ItemStack stack) {
        Brush brush = getBrushFromStack(stack);
        Component name = super.getName(stack);
        if (brush.colour != null) {
            return ColourUtil.getTextFullTooltipSpecial(brush.colour).copy().append(" ").append(name);
        }
        return name;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        Brush brush = new Brush(stack);
        return brush.colour != null && brush.usesLeft < MAX_USES;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        Brush brush = new Brush(stack);
        double fraction = 1 - (brush.usesLeft / (double) MAX_USES);
        return Math.round(13.0F * (float) Math.clamp(fraction, 0.0, 1.0));
    }

    /** Delegate class for handling */
    public class Brush {
        public DyeColor colour;
        public int usesLeft;

        public Brush(DyeColor colour) {
            this.colour = colour;
            usesLeft = MAX_USES;
        }

        public Brush(ItemStack stack) {
            CompoundTag nbt = NBTUtilBC.getItemData(stack);
            if (nbt.contains(COLOUR)) {
                colour = DyeColor.byId(nbt.getIntOr(COLOUR, 0));
                if (!nbt.contains(DAMAGE)) {
                    usesLeft = MAX_USES;
                } else {
                    usesLeft = MAX_USES - nbt.getByteOr(DAMAGE, (byte) 0);
                }
            } else {
                colour = null;
                usesLeft = 0;
            }
        }

        @Nonnull
        public ItemStack save() {
            return save(StackUtil.EMPTY);
        }

        @Nonnull
        public ItemStack save(@Nonnull ItemStack existing) {
            ItemStack stack = existing.isEmpty() ? new ItemStack(ItemPaintbrush_BC8.this) : existing;
            CompoundTag nbt = NBTUtilBC.getItemData(stack);
            if (colour != null) {
                nbt.putInt(COLOUR, colour.getId());
                nbt.putByte(DAMAGE, (byte) (MAX_USES - usesLeft));
            } else {
                nbt.remove(COLOUR);
                nbt.remove(DAMAGE);
            }
            NBTUtilBC.setItemData(stack, nbt);
            return stack == existing ? StackUtil.EMPTY : stack;
        }

        public boolean useOnBlock(Level world, BlockPos pos, BlockState state, Vec3 hitPos, Direction side, Player player) {
            if (colour != null && usesLeft <= 0) {
                return false;
            }

            InteractionResult result = CustomPaintHelper.INSTANCE.attemptPaintBlock(world, pos, state, hitPos, side, colour);

            if (result == InteractionResult.SUCCESS) {
                ParticleUtil.showChangeColour(world, hitPos, colour);
                SoundUtil.playChangeColour(world, pos, colour);

                if (!player.isCreative()) {
                    usesLeft--;
                }

                if (usesLeft <= 0) {
                    colour = null;
                    usesLeft = 0;
                }
                return true;
            }
            return false;
        }

        @Override
        public String toString() {
            return "[" + usesLeft + " of " + (colour == null ? "nothing" : colour.getName()) + "]";
        }
    }
}
