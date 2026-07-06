package buildcraft.api.enums;

import java.util.Locale;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import buildcraft.api.BCItems;

/**
 * <b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b>
 * <ul>
 *   <li>{@code net.minecraft.item.Item}/{@code ItemStack} → {@code net.minecraft.world.item.*}</li>
 *   <li>{@code StringRepresentable} → {@code StringRepresentable}, {@code getName()} → {@code getSerializedName()}</li>
 *   <li>Item metadata/damage values no longer exist. The chipset variant used to be stored as the item's
 *       damage value (0-4); this is now a TODO to be replaced with a data component once the silicon module's
 *       redstone chipset item is ported. {@link #getStack(int)} no longer encodes the variant, and
 *       {@link #fromStack(ItemStack)} always returns {@link #RED} until that is wired up.</li>
 * </ul>
 */
public enum EnumRedstoneChipset implements StringRepresentable {
    RED,
    IRON,
    GOLD,
    QUARTZ,
    DIAMOND;

    private final String name = name().toLowerCase(Locale.ROOT);

    public ItemStack getStack(int stackSize) {
        Item chipset = BCItems.Silicon.REDSTONE_CHIPSET;
        if (chipset == null) {
            return ItemStack.EMPTY;
        }

        // TODO: Encode the chipset variant via a data component once the silicon module is ported.
        return new ItemStack(chipset, stackSize);
    }

    public ItemStack getStack() {
        return getStack(1);
    }

    public static EnumRedstoneChipset fromStack(ItemStack stack) {
        if (stack == null) {
            return RED;
        }
        // TODO: Read the chipset variant via a data component once the silicon module is ported.
        return RED;
    }

    public static EnumRedstoneChipset fromOrdinal(int ordinal) {
        if (ordinal < 0 || ordinal >= values().length) {
            return RED;
        }
        return values()[ordinal];
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
