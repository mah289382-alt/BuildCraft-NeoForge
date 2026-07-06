package buildcraft.api.transport.pluggable;

import java.util.Objects;

import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.core.Direction;

/** <b>Porting note:</b> {@code net.minecraft.util.BlockRenderLayer} doesn't exist in this MC version at all
 * (confirmed by direct jar inspection - it's only present in unrelated 1.12.2 reference-cache jars). The real
 * modern equivalent, confirmed by reading the decompiled {@code BakedQuad.MaterialInfo}/{@code
 * ModelBlockRenderer} sources, is {@code net.minecraft.client.renderer.chunk.ChunkSectionLayer} - same role
 * (which render bucket a block's geometry belongs to), just down to 3 constants (SOLID/CUTOUT/TRANSLUCENT -
 * CUTOUT_MIPPED and TRIPWIRE were merged away), and this class only ever used CUTOUT/TRANSLUCENT anyway. */
public abstract class PluggableModelKey {
    public final ChunkSectionLayer layer;
    public final Direction side;
    private final int hash;

    public PluggableModelKey(ChunkSectionLayer layer, Direction side) {
        if (layer != ChunkSectionLayer.CUTOUT && layer != ChunkSectionLayer.TRANSLUCENT) {
            throw new IllegalArgumentException("Can only use CUTOUT or TRANSLUCENT at the moment (was " + layer + ")");
        }
        if (side == null) throw new NullPointerException("side");
        this.layer = layer;
        this.side = side;
        this.hash = Objects.hash(layer, side);
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == this) return true;
        if (obj == null) return false;
        if (getClass() != obj.getClass()) return false;
        PluggableModelKey other = (PluggableModelKey) obj;
        if (layer != other.layer) return false;
        if (side != other.side) return false;
        return true;
    }

    @Override
    public int hashCode() {
        return hash;
    }
}
