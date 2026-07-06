package buildcraft.api.enums;

import java.util.Locale;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import buildcraft.api.properties.BuildCraftProperties;

/**
 * <b>Porting note:</b>
 * <ul>
 *   <li>{@code BlockState} → {@code BlockState}</li>
 *   <li>{@code net.minecraft.init.Blocks} → {@code net.minecraft.world.level.block.Blocks}</li>
 *   <li>{@code Blocks.WATER.defaultBlockState()} → {@code Blocks.WATER.defaultBlockState()}</li>
 *   <li>{@code BlockEntity} → {@code BlockEntity}</li>
 *   <li>{@code StringRepresentable} → {@code StringRepresentable}, {@code getName()} → {@code getSerializedName()}</li>
 * </ul>
 */
public enum EnumSpring implements StringRepresentable {
    WATER(5, -1, Blocks.WATER.defaultBlockState()),
    OIL(6000, 8, null); // Set in BuildCraftEnergy

    public static final EnumSpring[] VALUES = values();

    public final int tickRate, chance;
    public BlockState liquidBlock;
    public boolean canGen = true;
    public BlockEntityType.BlockEntitySupplier<? extends BlockEntity> tileConstructor;

    private final String lowerCaseName = name().toLowerCase(Locale.ROOT);

    EnumSpring(int tickRate, int chance, BlockState liquidBlock) {
        this.tickRate = tickRate;
        this.chance = chance;
        this.liquidBlock = liquidBlock;
    }

    public static EnumSpring fromState(BlockState state) {
        return state.getValue(BuildCraftProperties.SPRING_TYPE);
    }

    @Override
    public String getSerializedName() {
        return lowerCaseName;
    }
}
