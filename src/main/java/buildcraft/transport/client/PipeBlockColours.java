package buildcraft.transport.client;

import javax.annotation.Nullable;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import buildcraft.api.transport.pluggable.PipePluggable;

import buildcraft.transport.tile.TilePipeHolder;

/** <b>Porting note:</b> {@code net.minecraft.client.renderer.color.IBlockColor} doesn't exist in this MC
 * version - confirmed the real modern equivalent is {@code net.minecraft.client.color.block.BlockTintSource}
 * (see {@code BCTransportModels}'s class javadoc for the full explanation of why this is a plain runtime
 * registration, unlike the data-driven item-tint system).
 * <p>
 * <b>Known simplification (not a precise 1:1 port):</b> 1.12's {@code colorMultiplier(state, world, pos,
 * tintIndex)} received a packed {@code tintIndex} (encoding both which face, via {@code tintIndex % 6}, and
 * which per-pluggable tint layer, via {@code tintIndex / 6}) - this let the block model assign up to ~36
 * distinct per-quad tint sources. Modern {@code BlockColors} instead keys a {@code List<BlockTintSource>} by
 * that same index, meaning a precise port would need a *list* of ~36 small per-face/per-layer
 * {@code BlockTintSource} instances registered together, not one shared instance - which in turn depends on
 * how the block's own model JSON assigns {@code tintindex} to each quad, an asset-side concern outside this
 * fix's scope. Until that's revisited, this single instance is registered for index 0 only and approximates the
 * original by returning whichever attached pluggable's own {@code getBlockColor(0)} is non-default, checking
 * every face in turn - correct for the common case of a single coloured pluggable, but doesn't reproduce
 * per-face-precise tinting if multiple differently-coloured pluggables are attached at once.
 * <p>
 * The context-free {@code color(BlockState)} overload (no world/tile access possible) returns -1, matching the
 * original's own "no world/pos available" fallback. */
public enum PipeBlockColours implements BlockTintSource {
    INSTANCE;

    @Override
    public int color(BlockState state) {
        return -1;
    }

    @Override
    public int colorInWorld(BlockState state, @Nullable BlockAndTintGetter world, @Nullable BlockPos pos) {
        if (world != null && pos != null) {
            BlockEntity tile = world.getBlockEntity(pos);
            if (tile instanceof TilePipeHolder tilePipeHolder) {
                for (Direction side : Direction.values()) {
                    PipePluggable pluggable = tilePipeHolder.getPluggable(side);
                    if (pluggable != null) {
                        int colour = pluggable.getBlockColor(0);
                        if (colour != -1) {
                            return colour;
                        }
                    }
                }
            }
        }
        return -1;
    }
}
