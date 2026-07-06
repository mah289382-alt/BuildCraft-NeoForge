package buildcraft.api.tiles;

import net.minecraft.core.BlockPos;

import buildcraft.api.core.IAreaProvider;

/** <b>Porting note:</b> {@code BlockPos} → {@code net.minecraft.core.BlockPos}.
 *
 * Used for more fine-grained control of whether or not a machine connects to the provider here. */
public interface ITileAreaProvider extends IAreaProvider {
    boolean isValidFromLocation(BlockPos pos);
}
