/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.transport.stripes;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import buildcraft.api.transport.IStripesActivator;
import buildcraft.api.transport.IStripesHandlerItem;
import buildcraft.api.transport.pipe.IPipeHolder;
import buildcraft.api.transport.pipe.PipeApi;

import net.minecraftforge.common.capabilities.ICapabilityProvider;

// Porting note: this method's real per-pipe logic (wireSet/signalStrength manipulation) has been commented out
// since at least the original 1.12 BuildCraft source (confirmed against upstream) - this handler only ever
// walked the pipe chain and bailed on the first non-pipe neighbour, never actually doing anything. The dead
// EnumDyeColor/ItemStack#getMetadata() colour computation and the dead IPipeHolder capability lookup (both
// unused outside that already-commented block) are kept minimal rather than invented further: tile.hasCapability/
// getCapability (1.12 direct BlockEntity methods) don't exist any more - capability lookup now goes through the
// local ICapabilityProvider shim (see CapUtil's own porting note) that BuildCraft's own tiles implement.
public class StripesHandlerPipeWires implements IStripesHandlerItem {

    private static final int PIPES_TO_TRY = 8;

    @Override
    public boolean handle(Level world, BlockPos pos, Direction direction, ItemStack stack, Player player, IStripesActivator activator) {
        for (int i = PIPES_TO_TRY; i > 0; i--) {
            // Porting note: BlockPos#offset(Vec3i) doesn't accept a Direction directly - relative(Direction)
            // is the real modern equivalent.
            pos = pos.relative(direction.getOpposite());

            BlockEntity tile = world.getBlockEntity(pos);
            IPipeHolder pipeHolder = tile instanceof ICapabilityProvider provider
                ? provider.getCapability(PipeApi.CAP_PIPE_HOLDER, null) : null;
            if (pipeHolder == null) {
                // Not a pipe, don't follow chain
                return false;
            }
        }

        return false;
    }
}
