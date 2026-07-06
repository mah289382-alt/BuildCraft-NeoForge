package buildcraft.api.enums;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.state.BlockState;

import buildcraft.api.properties.BuildCraftProperties;

/** <b>Porting note:</b> {@code BlockState} → {@code BlockState}; {@code StringRepresentable} → {@code StringRepresentable}, {@code getName()} → {@code getSerializedName()}. */
public enum EnumMachineState implements StringRepresentable {
    OFF,
    ON,
    DONE;

    public static EnumMachineState getType(BlockState state) {
        return state.getValue(BuildCraftProperties.MACHINE_STATE);
    }

    @Override
    public String getSerializedName() {
        return name();
    }
}
