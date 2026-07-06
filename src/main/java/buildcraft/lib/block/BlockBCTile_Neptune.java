/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.lib.block;

import java.util.function.BiConsumer;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import buildcraft.api.tiles.ITickable;
import buildcraft.lib.tile.TileBC_Neptune;

/**
 * <b>Porting note (Forge 1.12.2 -> NeoForge 1.21+):</b> {@code hasTileEntity}/{@code createTileEntity(Level,
 * BlockState)} are replaced by implementing {@link EntityBlock#newBlockEntity(BlockPos, BlockState)}. {@code
 * onBlockExploded} -> {@link #onExplosionHit}, {@code breakBlock} -> {@link #affectNeighborsAfterRemoval} (the
 * closest modern "block is being removed" hook), {@code onBlockPlacedBy} -> {@link Block#setPlacedBy}, {@code
 * onBlockActivated} -> {@link #useItemOn}, and {@code neighborChanged}'s old {@code BlockPos fromPos} parameter is
 * replaced by an {@code Orientation}; since {@link TileBC_Neptune#onNeighbourBlockChanged(Block, BlockPos)} doesn't
 * actually use either of its parameters (it just invalidates a cache), this block's own {@code pos} is passed
 * through unchanged.
 */
public abstract class BlockBCTile_Neptune extends BlockBCBase_Neptune implements EntityBlock {
    public BlockBCTile_Neptune(BlockBehaviour.Properties properties, String id) {
        super(properties, id);
    }

    @Nullable
    public abstract TileBC_Neptune createTileEntity(BlockPos pos, BlockState state);

    @Override
    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return createTileEntity(pos, state);
    }

    /** <b>Porting note:</b> 1.12's {@code ITickable} was ticked automatically by vanilla just by being a
     * {@code TileEntity} - the modern replacement requires every {@link EntityBlock} to opt in explicitly via
     * {@link #getTicker}, returning a {@link BlockEntityTicker} that the chunk's tick loop actually calls. This
     * was never overridden anywhere in the whole codebase, so every BuildCraft {@link ITickable} tile (including
     * {@code TilePipeHolder}) silently never ticked at all - {@code TilePipeHolder#update()} (which calls
     * {@code redrawBlock()} -&gt; {@code requestModelDataUpdate()} on receiving its first render-data packet) was
     * dead code, so the client's {@code ModelData} cache for {@code PROP_TILE} stayed stuck on its initial
     * (pre-pipe-data) snapshot forever - exactly the "placed pipe renders as a flat untextured cube, matching
     * neither its item icon nor any real per-material geometry" symptom (see {@code ModelPipe#collectParts}'s own
     * null-tile fallback branch). */
    @Override
    @Nullable
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return (lvl, pos, st, blockEntity) -> {
            if (blockEntity instanceof ITickable tickable) {
                tickable.update();
            }
        };
    }

    @Override
    protected void onExplosionHit(BlockState state, ServerLevel level, BlockPos pos, Explosion explosion,
        BiConsumer<ItemStack, BlockPos> dropConsumer) {
        BlockEntity tile = level.getBlockEntity(pos);
        if (tile instanceof TileBC_Neptune tileBC) {
            tileBC.onExplode(explosion);
        }
        super.onExplosionHit(state, level, pos, explosion, dropConsumer);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        BlockEntity tile = level.getBlockEntity(pos);
        if (tile instanceof TileBC_Neptune tileBC) {
            tileBC.onRemove();
        }
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        BlockEntity tile = level.getBlockEntity(pos);
        if (tile instanceof TileBC_Neptune tileBC) {
            tileBC.onPlacedBy(placer, stack);
        }
        super.setPlacedBy(level, pos, state, placer, stack);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
        InteractionHand hand, BlockHitResult hitResult) {
        BlockEntity tile = level.getBlockEntity(pos);
        if (tile instanceof TileBC_Neptune tileBC) {
            Vec3 hit = hitResult.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
            return tileBC.onActivated(player, hand, hitResult.getDirection(), (float) hit.x, (float) hit.y, (float) hit.z)
                ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }

    /** <b>Porting note:</b> 1.12's single {@code onBlockActivated} is split in two in modern MC -
     * {@link #useItemOn} only fires while the player is holding an item; an <i>empty-hand</i> right-click goes
     * through this hook instead. Both must forward to {@code TileBC_Neptune#onActivated}, otherwise
     * right-clicking a machine with nothing in hand silently does nothing (e.g. engine GUIs never opening). */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
        BlockHitResult hitResult) {
        BlockEntity tile = level.getBlockEntity(pos);
        if (tile instanceof TileBC_Neptune tileBC) {
            Vec3 hit = hitResult.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
            return tileBC.onActivated(player, InteractionHand.MAIN_HAND, hitResult.getDirection(),
                (float) hit.x, (float) hit.y, (float) hit.z)
                ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }
        return super.useWithoutItem(state, level, pos, player, hitResult);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block,
        @Nullable Orientation orientation, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, block, orientation, movedByPiston);
        BlockEntity tile = level.getBlockEntity(pos);
        if (tile instanceof TileBC_Neptune tileBC) {
            tileBC.onNeighbourBlockChanged(block, pos);
        }
    }
}
