package buildcraft.api.blocks;

import javax.annotation.Nullable;

import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;

/**
 * Provides a way to paint blocks from any position. You can either implement this on a block, or register an instance
 * for a block with {@link CustomPaintHelper}.
 *
 * <b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b>
 * <ul>
 *   <li>{@code BlockState} → {@code BlockState}</li>
 *   <li>{@code DyeColor} → {@code DyeColor}</li>
 *   <li>{@code InteractionResult} → {@code InteractionResult}</li>
 *   <li>{@code Direction} → {@code Direction}</li>
 *   <li>{@code Level} → {@code Level}</li>
 *   <li>{@code Vec3} → {@code Vec3}</li>
 * </ul>
 */
public interface ICustomPaintHandler {
    /**
     * Attempts to paint the given block. This can also only paint a specific part of the block (as the hit position is
     * given).
     *
     * @param world        The world that the block is contained within.
     * @param pos          The position of the block.
     * @param state        The current state of the block.
     * @param hitPos       The absolute hit position of the paintbrush, relative the world's origin.
     * @param hitSide      The side of the block that was hit.
     * @param paintColour  The paint colour to attempt to paint with, null if the paint should be cleared.
     * @return {@link InteractionResult#SUCCESS} if painted, {@link InteractionResult#FAIL} if already that colour,
     *         {@link InteractionResult#PASS} if this handler doesn't know how to handle the block.
     */
    InteractionResult attemptPaint(Level world, BlockPos pos, BlockState state, Vec3 hitPos,
        @Nullable Direction hitSide, @Nullable DyeColor paintColour);
}
