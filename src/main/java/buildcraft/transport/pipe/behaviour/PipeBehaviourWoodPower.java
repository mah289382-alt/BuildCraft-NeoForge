/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.transport.pipe.behaviour;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.Direction;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;

import net.minecraftforge.common.capabilities.ICapabilityProvider;

import buildcraft.api.mj.IMjReceiver;
import buildcraft.api.mj.MjAPI;
import buildcraft.api.transport.pipe.IPipe;
import buildcraft.api.transport.pipe.PipeBehaviour;
import buildcraft.api.transport.pipe.PipeFaceTex;

import buildcraft.transport.pipe.flow.PipeFlowRedstoneFlux;

/** <b>Porting note:</b> mirrors {@code PipeFlowRedstoneFlux}'s class javadoc - {@code
 * net.minecraftforge.energy.IEnergyStorage}/{@code CapabilityEnergy}/{@code BlockEntity#getCapability} don't
 * exist; the energy half is queried via the real, dispatched {@code Level#getCapability(Capabilities.Energy
 * .BLOCK, BlockPos, Direction)} (a neighbour tile from any mod may be queried here, so this can't use BC's own
 * non-dispatched {@code Capability<T>} shim). {@code IEnergyStorage#canReceive()} has no {@code EnergyHandler}
 * equivalent (confirmed via its real source, which itself only "best guesses" via capacity) - approximated the
 * same way, since this value purely drives a cosmetic texture choice (lit vs unlit pipe end), not real transfer
 * logic. The MJ half ({@code MjAPI.CAP_RECEIVER}) is BC's own capability with no NeoForge equivalent at all - it
 * stays on the local shim, but since {@code BlockEntity} itself was never a {@code ICapabilityProvider} (that
 * was only ever true for BuildCraft's own tiles, which do implement the shim), the neighbour must be checked
 * via {@code instanceof} first rather than called on the bare {@code BlockEntity} reference. */
public class PipeBehaviourWoodPower extends PipeBehaviour {

    public PipeBehaviourWoodPower(IPipe pipe) {
        super(pipe);
    }

    public PipeBehaviourWoodPower(IPipe pipe, CompoundTag nbt) {
        super(pipe, nbt);
    }

    @Override
    public boolean canConnect(Direction face, PipeBehaviour other) {
        return !(other instanceof PipeBehaviourWoodPower);
    }

    // Porting note: PipeBehaviour#getTextureIndex(Direction) is deprecated, replaced by getTextureData(Direction)
    // - the int-computing logic itself is unchanged, just wrapped into a PipeFaceTex at the end.
    @Override
    public PipeFaceTex getTextureData(Direction face) {
        return PipeFaceTex.get(computeTextureIndex(face));
    }

    private int computeTextureIndex(Direction face) {
        if (face == null) {
            return 0;
        }
        if (pipe.getConnectedPipe(face) != null) {
            return 0;
        }
        BlockEntity tile = pipe.getConnectedTile(face);
        if (tile == null) {
            return 0;
        }
        if (pipe.getFlow() instanceof PipeFlowRedstoneFlux) {
            if (tile.getLevel() == null) {
                return 1;
            }
            EnergyHandler recv = tile.getLevel().getCapability(Capabilities.Energy.BLOCK, tile.getBlockPos(),
                face.getOpposite());
            return recv == null ? 1 : recv.getCapacityAsLong() > 0 ? 0 : 1;
        } else {
            if (!(tile instanceof ICapabilityProvider provider)) {
                return 1;
            }
            IMjReceiver recv = provider.getCapability(MjAPI.CAP_RECEIVER, face.getOpposite());
            return recv == null ? 1 : recv.canReceive() ? 0 : 1;
        }
    }
}
