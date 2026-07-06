/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.engine;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.world.level.block.entity.BlockEntityType;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;

import buildcraft.api.blocks.ICustomRotationHandler;
import buildcraft.api.core.IEngineType;

import buildcraft.lib.block.BlockBCTile_Neptune;
import buildcraft.lib.item.ItemBlockBCMulti;
import buildcraft.lib.misc.NBTUtilBC;
import buildcraft.lib.registry.RegistryConfig;
import buildcraft.lib.tile.TileBC_Neptune;

/**
 * <b>Porting note:</b> {@code getStack(E)}, {@code getSubBlocks} and {@code damageDropped} relied on item-damage
 * meta variants to distinguish engine types, which no longer exist. Each engine type should eventually be
 * registered as its own item; for now {@code getStack(E)} returns a plain stack of this block and the
 * per-variant item list ({@code getSubBlocks}) and {@code damageDropped} have been removed.
 * <p>
 * {@code Block#getRegistryName()} (1.12.2) is gone - {@code BuiltInRegistries.BLOCK.getKey(block)} is the
 * modern replacement (same one already used elsewhere in this port, e.g. {@code CustomPaintHelper}).
 * <p>
 * {@code net.minecraft.world.level.block.state}/{@code .properties} are marked with the JSpecify {@code NullMarked}
 * annotation upstream, but this codebase doesn't use JSpecify annotations elsewhere - adopting it project-wide
 * is out of scope for this port, so the resulting nags about overrides not repeating that contract are
 * suppressed here rather than mixing annotation systems for just this one class (same choice already made for
 * {@code Tank}/{@code ItemHandlerSimple}).
 */
@SuppressWarnings("NullableProblems")
public abstract class BlockEngineBase_BC8<E extends Enum<E> & IEngineType> extends BlockBCTile_Neptune
    implements ICustomRotationHandler {
    private final Map<E, BlockEntityType.BlockEntitySupplier<? extends TileEngineBase_BC8>> engineTileConstructors =
        createEngineMap(getEngineProperty().getValueClass());

    /** Pulled out into its own generic-method call (rather than {@code new EnumMap<>(...)} or {@code new
     * EnumMap<E, ...>(...)} inline) because both the diamond and the explicit-type-argument forms trigger
     * conflicting IDE nags on this exact bound-type-variable + {@code EnumMap} combination - generic method
     * type inference here doesn't have that problem. */
    private static <E extends Enum<E> & IEngineType> Map<E, BlockEntityType.BlockEntitySupplier<? extends TileEngineBase_BC8>>
        createEngineMap(Class<E> engineClass) {
        return new EnumMap<>(engineClass);
    }

    public BlockEngineBase_BC8(BlockBehaviour.Properties properties, String id) {
        super(properties, id);
    }

    // Engine directly related methods

    public void registerEngine(E type, BlockEntityType.BlockEntitySupplier<? extends TileEngineBase_BC8> constructor) {
        if (RegistryConfig.isEnabled("engines",
            BuiltInRegistries.BLOCK.getKey(this) + "/" + type.name().toLowerCase(Locale.ROOT),
            getUnlocalizedName(type))) {
            engineTileConstructors.put(type, constructor);
        }
    }

    public boolean isRegistered(E type) {
        return engineTileConstructors.containsKey(type);
    }

    /** <b>Porting note:</b> item-damage meta is gone, so the engine type is now written into the stack's
     * variant NBT (see {@link buildcraft.lib.item.ItemBlockBCMulti#VARIANT_KEY}) - the same key
     * {@code ItemEngine_BC8} reads for the per-stack display name, and {@link #getStateForPlacement} reads to
     * place the correct engine variant. */
    @Nonnull
    public ItemStack getStack(E type) {
        ItemStack stack = new ItemStack(this, 1);
        CompoundTag nbt = NBTUtilBC.getItemData(stack);
        nbt.putInt(ItemBlockBCMulti.VARIANT_KEY, type.ordinal());
        NBTUtilBC.setItemData(stack, nbt);
        return stack;
    }

    /** Reads the engine variant back from the stack written by {@link #getStack(Enum)} so each creative-tab
     * entry places its own engine type rather than always the default (meta 0 / wood). */
    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (state == null) {
            return null;
        }
        int variant = NBTUtilBC.getItemData(context.getItemInHand()).getIntOr(ItemBlockBCMulti.VARIANT_KEY, 0);
        return state.setValue(getEngineProperty(), getEngineType(variant));
    }

    public abstract Property<E> getEngineProperty();

    public abstract E getEngineType(int meta);

    public abstract String getUnlocalizedName(E engine);

    // BlockState

    @Override
    protected void addProperties(StateDefinition.Builder<Block, BlockState> builder) {
        super.addProperties(builder);
        builder.add(getEngineProperty());
    }

    // Misc Block Overrides

    /** <b>Porting note:</b> {@code RenderShape.ENTITYBLOCK_ANIMATED} (1.12) no longer exists - this MC version's
     * {@code RenderShape} enum only has {@code INVISIBLE}/{@code MODEL}. {@code INVISIBLE} is the correct
     * modern equivalent (skip the static-model render path; the {@code BlockEntityRenderer} still renders the
     * block every frame regardless of this value), see {@code BlockDynamoMJ#getRenderShape} for the same fix. */
    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    @Nullable
    public TileBC_Neptune createTileEntity(BlockPos pos, BlockState state) {
        E engineType = state.getValue(getEngineProperty());
        BlockEntityType.BlockEntitySupplier<? extends TileEngineBase_BC8> constructor = engineTileConstructors.get(engineType);
        if (constructor == null) {
            return null;
        }
        return constructor.create(pos, state);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block,
        @Nullable Orientation orientation, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, block, orientation, movedByPiston);
        if (level.isClientSide()) return;
        BlockEntity tile = level.getBlockEntity(pos);
        if (tile instanceof TileEngineBase_BC8 engine) {
            engine.rotateIfInvalid();
        }
    }

    // ICustomRotationHandler

    @Override
    public InteractionResult attemptRotation(Level world, BlockPos pos, BlockState state, Direction sideWrenched) {
        BlockEntity tile = world.getBlockEntity(pos);
        if (tile instanceof TileEngineBase_BC8 engine) {
            return engine.attemptRotation();
        }
        return InteractionResult.FAIL;
    }
}
