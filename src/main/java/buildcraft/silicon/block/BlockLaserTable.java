/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.silicon.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;

import buildcraft.api.enums.EnumLaserTableType;
import buildcraft.api.mj.ILaserTargetBlock;

import buildcraft.lib.block.BlockBCTile_Neptune;
import buildcraft.lib.tile.TileBC_Neptune;

import buildcraft.silicon.BCSiliconGuis;
import buildcraft.silicon.tile.TileAdvancedCraftingTable;
import buildcraft.silicon.tile.TileAssemblyTable;
import buildcraft.silicon.tile.TileChargingTable;
import buildcraft.silicon.tile.TileIntegrationTable;
import buildcraft.silicon.tile.TileProgrammingTable_Neptune;

/** <b>Porting note:</b> {@code isFullCube}/{@code isOpaqueCube} (1.12) have no modern equivalent at all -
 * occlusion is computed from the block's {@code VoxelShape} now (matches the same conclusion already reached for
 * the sibling {@code BlockLaser}/{@code BlockDynamoMJ}) - dropped rather than reimplemented.
 * {@code getBlockLayer()} (per-block static render-layer assignment) also has no Block-method equivalent any
 * more - the modern replacement, {@code ItemBlockRenderTypes.setRenderLayer(Block, RenderType)}, is a client-only
 * call made once at model-registration time, not a Block override; dropped here with this note rather than
 * wired up unprompted, since no client-model-registration class exists yet for this module to host it in (the
 * same gap tracked for {@code RenderZonePlanner}'s registration in buildcraft.robotics). {@code getBoundingBox}
 * (returning a plain {@code AABB}) -&gt; {@code getShape} (returning a {@code VoxelShape} via {@code Block.box}).
 * {@code onBlockActivated} (1.12) -&gt; vanilla's modern {@code useItemOn}, mirroring the same pattern already
 * used by {@code BlockArchitectTable}/{@code BlockZonePlanner}. */
public class BlockLaserTable extends BlockBCTile_Neptune implements ILaserTargetBlock {
    private final EnumLaserTableType type;

    public BlockLaserTable(EnumLaserTableType type, BlockBehaviour.Properties properties, String id) {
        super(properties.noOcclusion(), id);
        this.type = type;
    }

    @Override
    public TileBC_Neptune createTileEntity(BlockPos pos, BlockState state) {
        switch(type) {
            case ASSEMBLY_TABLE:
                return new TileAssemblyTable(pos, state);
            case ADVANCED_CRAFTING_TABLE:
                return new TileAdvancedCraftingTable(pos, state);
            case INTEGRATION_TABLE:
                return new TileIntegrationTable(pos, state);
            case CHARGING_TABLE:
                return new TileChargingTable(pos, state);
            case PROGRAMMING_TABLE:
                return new TileProgrammingTable_Neptune(pos, state);
        }
        return null;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter source, BlockPos pos, CollisionContext context) {
        return Block.box(0, 0, 0, 16, 9, 16);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level world, BlockPos pos, Player player,
        InteractionHand hand, BlockHitResult hitResult) {
        switch (type) {
            case ASSEMBLY_TABLE:
                if (!world.isClientSide()) {
                    BCSiliconGuis.ASSEMBLY_TABLE.openGUI(player, pos);
                }
                return InteractionResult.SUCCESS;
            case ADVANCED_CRAFTING_TABLE:
                if (!world.isClientSide()) {
                    BCSiliconGuis.ADVANCED_CRAFTING_TABLE.openGUI(player, pos);
                }
                return InteractionResult.SUCCESS;
            case INTEGRATION_TABLE:
                if (!world.isClientSide()) {
                    BCSiliconGuis.INTEGRATION_TABLE.openGUI(player, pos);
                }
                return InteractionResult.SUCCESS;
            case CHARGING_TABLE:
            case PROGRAMMING_TABLE:
        }
        return InteractionResult.PASS;
    }
}
