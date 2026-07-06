package buildcraft.api.transport.pipe;

import net.minecraft.world.level.block.entity.BlockEntity;

/** <b>Porting note:</b> {@code BlockEntity} -> {@code BlockEntity}.
 *
 * Fired when the state of a pipe's tile entity changes. Listen for subclasses, not this one! */
public abstract class PipeEventTileState extends PipeEvent {
    PipeEventTileState(IPipeHolder holder) {
        super(holder);
    }

    /** Fired when the {@link BlockEntity} is invalidated */
    public static class Invalidate extends PipeEventTileState {
        public Invalidate(IPipeHolder holder) {
            super(holder);
        }
    }

    /** Fired when the {@link BlockEntity} is validated */
    public static class Validate extends PipeEventTileState {
        public Validate(IPipeHolder holder) {
            super(holder);
        }
    }

    /** Fired when the {@link BlockEntity}'s chunk is unloaded */
    public static class ChunkUnload extends PipeEventTileState {
        public ChunkUnload(IPipeHolder holder) {
            super(holder);
        }
    }
}
