package buildcraft.api.enums;

import net.minecraft.util.StringRepresentable;

/** <b>Porting note:</b> {@code StringRepresentable} → {@code StringRepresentable}, {@code getName()} → {@code getSerializedName()}. */
public enum EnumLaserTableType implements StringRepresentable {
    ASSEMBLY_TABLE,
    ADVANCED_CRAFTING_TABLE,
    INTEGRATION_TABLE,
    CHARGING_TABLE,
    PROGRAMMING_TABLE;

    @Override
    public String getSerializedName() {
        return name();
    }
}
