package buildcraft.api.items;

import java.util.List;

import javax.annotation.Nonnull;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import buildcraft.api.core.IBox;
import buildcraft.api.core.IZone;

/**
 * <b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b>
 * <ul>
 *   <li>{@code net.minecraft.item.ItemStack} → {@code net.minecraft.world.item.ItemStack}</li>
 *   <li>{@code Direction} → {@code Direction}</li>
 *   <li>{@code net.minecraft.util.math.BlockPos} → {@code net.minecraft.core.BlockPos}</li>
 *   <li>Item damage/metadata ({@code getItemDamage}/{@code setItemDamage}) no longer exists on
 *       {@code ItemStack}. {@link MapLocationType} is now stored directly in the stack's {@link CustomData}
 *       component (the same NBT compound {@code ItemMapLocation} already uses for its other persistent state),
 *       rather than as item-stack metadata.</li>
 * </ul>
 *
 * Created by asie on 2/28/15. */
public interface IMapLocation extends INamedItem {
    enum MapLocationType {
        CLEAN,
        SPOT,
        AREA,
        PATH,
        ZONE,
        /** Like PATH but repeats around in a loop. */
        PATH_REPEATING;

        private static final String TAG = "mapLocationType";

        public final int meta = ordinal();

        public static MapLocationType getFromStack(@Nonnull ItemStack stack) {
            CustomData data = stack.get(DataComponents.CUSTOM_DATA);
            if (data == null) {
                return MapLocationType.CLEAN;
            }
            CompoundTag nbt = data.copyTag();
            int ordinal = nbt.getIntOr(TAG, CLEAN.ordinal());
            MapLocationType[] values = values();
            return ordinal >= 0 && ordinal < values.length ? values[ordinal] : CLEAN;
        }

        public void setToStack(@Nonnull ItemStack stack) {
            CustomData.update(DataComponents.CUSTOM_DATA, stack, nbt -> nbt.putInt(TAG, ordinal()));
        }
    }

    /** This function can be used for SPOT types.
     * 
     * @param stack
     * @return The point representing the map location. */
    BlockPos getPoint(@Nonnull ItemStack stack);

    /** This function can be used for SPOT and AREA types.
     * 
     * @param stack
     * @return The box representing the map location. */
    IBox getBox(@Nonnull ItemStack stack);

    /** This function can be used for SPOT, AREA and ZONE types. The PATH type needs to be handled separately.
     * 
     * @param stack
     * @return An IZone representing the map location - also an instance of IBox for SPOT and AREA types. */
    IZone getZone(@Nonnull ItemStack stack);

    /** This function can be used for SPOT and PATH types.
     * 
     * @param stack
     * @return A list of BlockPoses representing the path the Map Location stores. */
    List<BlockPos> getPath(@Nonnull ItemStack stack);

    /** This function can be used for SPOT types only.
     * 
     * @param stack
     * @return The side of the spot. */
    Direction getPointSide(@Nonnull ItemStack stack);
}
