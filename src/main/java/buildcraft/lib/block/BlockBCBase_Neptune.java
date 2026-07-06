/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.lib.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.Property;

import buildcraft.api.properties.BuildCraftProperties;

import buildcraft.lib.registry.TagManager;
import buildcraft.lib.registry.TagManager.EnumTagType;

/**
 * <b>Porting note (Forge 1.12.2 -> NeoForge 1.21+):</b> the 1.12 {@code Material}-based constructor and meta-based
 * blockstate system ({@code getMetaFromState}/{@code getStateFromMeta}, {@code withProperty}, {@code
 * createBlockState() -> StateDefinition}) no longer exist. Blocks are now configured via {@link
 * BlockBehaviour.Properties} (hardness/resistance/sound/etc, passed in by the caller from {@link
 * buildcraft.lib.registry.RegistrationHelper}), properties are declared via {@link
 * #createBlockStateDefinition(StateDefinition.Builder)} and read/written with {@code getValue}/{@code setValue}, and
 * {@code withRotation}/{@code withMirror} are replaced by the protected {@link #rotate(BlockState, Rotation)}/{@link
 * #mirror(BlockState, Mirror)} hooks. The registry name ({@code setRegistryName}) and creative tab ({@code
 * setCreativeTab}) are likewise no longer set here -- they come from the {@code DeferredRegister} key and {@code
 * CreativeModeTab} registration respectively. The 1.12 {@code rotateBlock}/{@code
 * isExceptBlockForAttachWithPiston} wrench hooks have no modern equivalent (wrench rotation is now handled entirely
 * via {@link IBlockWithFacing#attemptRotation}) and have been removed.
 */
public class BlockBCBase_Neptune extends Block {
    public static final Property<Direction> PROP_FACING = BuildCraftProperties.BLOCK_FACING;
    public static final Property<Direction> BLOCK_FACING_6 = BuildCraftProperties.BLOCK_FACING_6;

    /** The tag used to identify this in the {@link TagManager}. Note that this may be empty if this block doesn't use
     * the tag system. */
    public final String id;

    /** @param id The ID that will be looked up in the {@link TagManager} when registering blocks. Pass null or the
     *            empty string to bypass the {@link TagManager} entirely. */
    public BlockBCBase_Neptune(BlockBehaviour.Properties properties, String id) {
        super(applyRegistryId(properties, id));
        if (id == null) {
            id = "";
        }
        this.id = id;

        if (this instanceof IBlockWithFacing) {
            Property<Direction> facingProp = ((IBlockWithFacing) this).getFacingProperty();
            registerDefaultState(defaultBlockState().setValue(facingProp, Direction.NORTH));
        }
    }

    // Porting note: BlockBehaviour's constructor calls Properties#effectiveDrops()/getDescriptionId(), both of
    // which throw "Block id not set" unless Properties#setId(...) was called first - confirmed (via the
    // bytecode of NeoForge's own DeferredRegister.Blocks#registerBlock) that this is normally done by NeoForge
    // itself, but ONLY for that convenience overload; the plain Supplier<Block> overload used by every
    // BuildCraft block registration (RegistrationHelper#addForcedBlock/addBlockAndItem) never calls it at all.
    // Every BuildCraft block already passes its own TagManager id through this exact constructor, so it's set
    // here once, for all of them, computing the real registry key the same way RegistrationHelper does (tag ->
    // REGISTRY_NAME, under the shared "buildcraft" namespace) - rather than touching every individual block
    // registration call site.
    private static BlockBehaviour.Properties applyRegistryId(BlockBehaviour.Properties properties, String id) {
        if (id != null && !id.isEmpty()) {
            String regName = TagManager.getTag(id, EnumTagType.REGISTRY_NAME);
            properties.setId(ResourceKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("buildcraft", regName)));
        }
        return properties;
    }

    // BlockState

    protected void addProperties(StateDefinition.Builder<Block, BlockState> builder) {
        if (this instanceof IBlockWithFacing) {
            builder.add(((IBlockWithFacing) this).getFacingProperty());
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        addProperties(builder);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rot) {
        if (this instanceof IBlockWithFacing) {
            Property<Direction> prop = ((IBlockWithFacing) this).getFacingProperty();
            Direction facing = state.getValue(prop);
            state = state.setValue(prop, rot.rotate(facing));
        }
        return state;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirrorIn) {
        if (this instanceof IBlockWithFacing) {
            Property<Direction> prop = ((IBlockWithFacing) this).getFacingProperty();
            Direction facing = state.getValue(prop);
            state = state.setValue(prop, mirrorIn.mirror(facing));
        }
        return state;
    }

    // Others

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (state != null && this instanceof IBlockWithFacing) {
            IBlockWithFacing b = (IBlockWithFacing) this;
            BlockPos pos = context.getClickedPos();
            LivingEntity placer = context.getPlayer();
            Direction orientation = context.getHorizontalDirection();

            if (placer != null) {
                orientation = placer.getDirection();

                if (b.canFaceVertically()) {
                    if (Mth.abs((float) placer.getX() - pos.getX()) < 2.0F
                        && Mth.abs((float) placer.getZ() - pos.getZ()) < 2.0F) {
                        double y = placer.getY() + placer.getEyeHeight();

                        if (y - pos.getY() > 2.0D) {
                            orientation = Direction.DOWN;
                        }

                        if (pos.getY() - y > 0.0D) {
                            orientation = Direction.UP;
                        }
                    }
                }
            }

            state = state.setValue(b.getFacingProperty(), orientation.getOpposite());
        }
        return state;
    }
}
