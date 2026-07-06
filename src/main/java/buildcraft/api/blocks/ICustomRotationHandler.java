package buildcraft.api.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * <b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b>
 * <ul>
 *   <li>{@code BlockState} → {@code BlockState}</li>
 *   <li>{@code InteractionResult} → {@code InteractionResult}</li>
 *   <li>{@code Direction} → {@code Direction}</li>
 *   <li>{@code Level} → {@code Level}</li>
 * </ul>
 */
public interface ICustomRotationHandler {
    InteractionResult attemptRotation(Level world, BlockPos pos, BlockState state, Direction sideWrenched);
}
