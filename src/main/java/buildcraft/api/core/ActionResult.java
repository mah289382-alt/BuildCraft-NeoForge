package buildcraft.api.core;

import javax.annotation.Nullable;

/** <b>Porting note (Forge 1.12.2 -> NeoForge 1.21+):</b> 1.12.2's {@code net.minecraft.util.ActionResult<T>} (a
 * simple holder of an {@code InteractionResult} plus a generic value) no longer exists in modern Minecraft, and there
 * is no direct vanilla/NeoForge replacement that carries an arbitrary generic payload alongside a result type. This
 * is a small local re-creation of the old class, used purely to keep BuildCraft-internal API method signatures (e.g.
 * {@code IFlowFluid#tryExtractFluidAdv}) identical in shape and logic to the original. */
public class ActionResult<T> {
    private final InteractionResult type;
    @Nullable
    private final T result;

    public ActionResult(InteractionResult type, @Nullable T result) {
        this.type = type;
        this.result = result;
    }

    public InteractionResult getType() {
        return type;
    }

    @Nullable
    public T getResult() {
        return result;
    }
}
