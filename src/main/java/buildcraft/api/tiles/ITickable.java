package buildcraft.api.tiles;

/**
 * <b>Porting note:</b> {@code net.minecraft.util.ITickable} was removed in modern Minecraft (block entity ticking is
 * now wired up per-{@code BlockEntityType} via a {@code BlockEntityTicker}). This is a local shim re-creating the
 * 1.12.2 interface so that not-yet-ported BuildCraft tiles continue to compile unchanged; wiring {@link #update()}
 * up to the new {@code BlockEntityTicker} system is part of the (deferred) {@code BlockEntityType} registry epic.
 * Moved here from a {@code net.minecraft.util} shim package, which can't coexist with the real {@code minecraft}
 * module owning that same package name (a {@code java.lang.module.ResolutionException} at boot).
 */
public interface ITickable {
    void update();
}
