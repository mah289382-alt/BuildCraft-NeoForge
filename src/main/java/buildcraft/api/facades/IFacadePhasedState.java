package buildcraft.api.facades;

import javax.annotation.Nullable;

import net.minecraft.world.item.DyeColor;

/** <b>Porting note:</b> {@code DyeColor} → {@code DyeColor}. */
public interface IFacadePhasedState {
    IFacadeState getState();

    @Nullable
    DyeColor getActiveColor();
}
