package buildcraft.api.core;

/** <b>Porting note (Forge 1.12.2 -> NeoForge 1.21+):</b> 1.12.2's {@code net.minecraft.util.InteractionResult} no
 * longer exists, and modern {@code net.minecraft.world.InteractionResult} is a sealed interface with no generic
 * payload, so it cannot be used as a drop-in replacement for {@code ActionResult<T>}-style return values used by the
 * BuildCraft API (e.g. {@link IFluidHandlerAdv}-related pipe flow methods). This is a small local re-creation of the
 * old enum, kept alongside {@link ActionResult} purely so that BuildCraft-internal API method signatures can keep
 * their original shape and logic. */
public enum InteractionResult {
    SUCCESS,
    FAIL,
    PASS
}
