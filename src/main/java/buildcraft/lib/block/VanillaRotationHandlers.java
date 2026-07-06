/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.lib.block;

import net.minecraft.core.Direction;

import buildcraft.lib.misc.collect.OrderedEnumMap;

/**
 * Registers BuildCraft rotation handlers for vanilla block types.
 *
 * <p><b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b>
 * This file used 40+ old block class imports ({@code BlockAnvil}, {@code BlockBanner}, {@code BlockChest},
 * {@code BlockHorizontal}, {@code BlockDirectional}, etc.) plus {@code BlockState},
 * {@code Property<Direction>}, {@code BlockFaceShape}, and {@code Direction}.
 * <ul>
 *   <li>All old block classes moved to {@code net.minecraft.world.level.block.*}.</li>
 *   <li>{@code BlockState} → {@code BlockState} ({@code net.minecraft.world.level.block.state.BlockState}).</li>
 *   <li>{@code Property<Direction>} → {@code DirectionProperty} ({@code net.minecraft.world.level.block.state.properties.DirectionProperty}).</li>
 *   <li>{@code Direction} → {@code Direction} ({@code net.minecraft.core.Direction}).</li>
 *   <li>{@code BlockFaceShape} was removed in MC 1.13+.</li>
 *   <li>{@code BlockLever.EnumOrientation} — Lever block was redesigned; this property no longer exists.</li>
 *   <li>{@code BlockSkull} / {@code TileEntitySkull} — skull blocks were redesigned (now separate blocks per skull type).</li>
 *   <li>{@code InteractionResult} → {@code InteractionResult}.</li>
 *   <li>The rotation handler API ({@code IRotationHandler} / {@code RotationHelper}) is BC-internal
 *       and the handlers themselves need rewriting.</li>
 * </ul>
 *
 * <p><b>Status:</b> stubbed — {@code fmlInit()} is a no-op pending a full rewrite for modern block APIs.
 */
public class VanillaRotationHandlers {

    /** Cycling order used by {@code TileEngineBase_BC8} and other tiles to rotate their facing direction. */
    public static final OrderedEnumMap<Direction> ROTATE_HORIZONTAL;
    public static final OrderedEnumMap<Direction> ROTATE_FACING;
    public static final OrderedEnumMap<Direction> ROTATE_TORCH;
    public static final OrderedEnumMap<Direction> ROTATE_HOPPER;

    static {
        Direction e = Direction.EAST, w = Direction.WEST;
        Direction u = Direction.UP, d = Direction.DOWN;
        Direction n = Direction.NORTH, s = Direction.SOUTH;
        ROTATE_HORIZONTAL = new OrderedEnumMap<>(Direction.class, e, s, w, n);
        ROTATE_FACING = new OrderedEnumMap<>(Direction.class, e, s, d, w, n, u);
        ROTATE_TORCH = new OrderedEnumMap<>(Direction.class, e, s, w, n, u);
        ROTATE_HOPPER = new OrderedEnumMap<>(Direction.class, e, s, w, n, d);
    }

    public static void fmlInit() {
        // TODO: rewrite for modern MC block API. Key changes:
        // - BlockState → BlockState; access via level.getBlockState(pos)
        // - Property<Direction> → DirectionProperty
        // - BlockHorizontal / BlockDirectional abstract classes removed; use BlockStateProperties directly
        //   (BlockStateProperties.FACING, BlockStateProperties.HORIZONTAL_FACING, etc.)
        // - BlockLever.EnumOrientation removed; lever now uses FACING + FACE properties
        // - TileEntitySkull → SkullBlockEntity
        // - BlockFaceShape removed (no equivalent; use VoxelShape)
    }
}
