package buildcraft.api.enums;

import java.util.Locale;

import net.minecraft.util.StringRepresentable;

/** <b>Porting note:</b> {@code StringRepresentable} → {@code StringRepresentable}, {@code getName()} → {@code getSerializedName()}. */
public enum EnumPowerStage implements StringRepresentable {
    BLUE,
    GREEN,
    YELLOW,
    RED,
    OVERHEAT,
    BLACK;

    public static final EnumPowerStage[] VALUES = values();

    private final String modelName = name().toLowerCase(Locale.ROOT);

    public String getModelName() {
        return modelName;
    }

    @Override
    public String getSerializedName() {
        return getModelName();
    }
}
