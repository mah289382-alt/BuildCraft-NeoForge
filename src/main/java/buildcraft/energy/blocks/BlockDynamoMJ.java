package buildcraft.energy.blocks;

import javax.annotation.Nullable;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import buildcraft.api.blocks.ICustomRotationHandler;

import buildcraft.lib.block.BlockBCTile_Neptune;
import buildcraft.lib.tile.TileBC_Neptune;

import buildcraft.energy.tile.TileDynamoMJ;

/** <b>Porting note:</b> {@code Material} (removed) -&gt; {@code BlockBehaviour.Properties}, matching {@code
 * BlockEngineBase_BC8}'s already-ported constructor shape. {@code createTileEntity(Level, BlockState)} -&gt;
 * {@code createTileEntity(BlockPos, BlockState)}. The 1.12 occlusion/shape hooks ({@code isOpaqueCube}/{@code
 * isFullBlock}/{@code isFullCube}) have no modern equivalent at all (occlusion is computed from {@code
 * VoxelShape} now) and were purely rendering-optimization hints here (the tile-entity-rendered model is never
 * actually a full cube), so they're dropped rather than reimplemented. {@code getBlockFaceShape}/{@code
 * isSideSolid} (face-solidity depending on the dynamo's current facing) are also dropped - {@code
 * BlockEngineBase_BC8}, the sibling engine block, doesn't customize this either, so this isn't a special case
 * BuildCraft otherwise treats as load-bearing; it's a minor solidity nuance (e.g. for redstone/attachment checks)
 * that's accepted as a small behavioral simplification rather than worth a full {@code VoxelShape} redesign.
 * {@code getRenderType(BlockState)} -&gt; {@code getRenderShape(BlockState)}. {@code neighborChanged} gained a
 * leading {@code @Nullable Orientation} param. */
public class BlockDynamoMJ extends BlockBCTile_Neptune implements ICustomRotationHandler {

    public BlockDynamoMJ(BlockBehaviour.Properties properties, String id) {
        super(properties, id);
    }

    @Override
    @Nullable
    public TileBC_Neptune createTileEntity(BlockPos pos, BlockState state) {
        return new TileDynamoMJ(pos, state);
    }

    /** <b>Porting note:</b> {@code RenderShape.ENTITYBLOCK_ANIMATED} (1.12, "render via the BlockEntityRenderer
     * instead of a static baked model") no longer exists - this MC version's {@code RenderShape} enum only has
     * {@code INVISIBLE}/{@code MODEL}. {@code INVISIBLE} is the correct modern equivalent: it tells the chunk
     * mesh builder to skip the static-model render path entirely, while the {@code BlockEntityRenderer} (which
     * dispatches independently of this value) still renders the block every frame as before. */
    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected void neighborChanged(BlockState state, Level world, BlockPos pos, Block block,
        @Nullable Orientation orientation, boolean movedByPiston) {
        super.neighborChanged(state, world, pos, block, orientation, movedByPiston);
        if (world.isClientSide()) return;
        BlockEntity tile = world.getBlockEntity(pos);
        if (tile instanceof TileDynamoMJ engine) {
            engine.rotateIfInvalid();
        }
    }

    // ICustomRotationHandler

    @Override
    public InteractionResult attemptRotation(Level world, BlockPos pos, BlockState state, Direction sideWrenched) {
        BlockEntity tile = world.getBlockEntity(pos);
        if (tile instanceof TileDynamoMJ engine) {
            return engine.attemptRotation();
        }
        return InteractionResult.FAIL;
    }
}
