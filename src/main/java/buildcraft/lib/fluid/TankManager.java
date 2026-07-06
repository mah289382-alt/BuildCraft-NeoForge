/*
 * Copyright (c) 2016 SpaceToad and the BuildCraft team
 * 
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package buildcraft.lib.fluid;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import com.google.common.collect.ForwardingList;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.core.NonNullList;
import net.minecraft.core.BlockPos;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import buildcraft.api.core.IFluidFilter;
import buildcraft.api.core.IFluidHandlerAdv;
import buildcraft.api.items.FluidItemDrops;

import buildcraft.lib.misc.FluidUtilBC;
import buildcraft.lib.net.PacketBufferBC;

/** Provides a simple way to save+load and send+receive data for any number of tanks. This also attempts to fill all of
 * the tanks one by one via the {@link #fill(FluidStack, boolean)} and {@link #drain(FluidStack, boolean)} methods.
 *
 * <p><b>Porting note (Forge 1.12.2 -> NeoForge 1.21+):</b> {@code INBTSerializable} and {@code IFluidTankProperties}
 * no longer exist. {@code FluidStack} is now non-null ({@code FluidStack.EMPTY} instead of {@code null}), and
 * {@code FluidStack.amount}/{@code isFluidEqual} -> {@code getAmount()}/{@code FluidStack.isSameFluidSameComponents}.
 * <p>
 * <b>Porting note (transfer API):</b> {@code IFluidHandler}'s old shape ({@code getTanks()}/{@code
 * getFluidInTank(int)}/{@code getTankCapacity(int)}/{@code isFluidValid(int, FluidStack)}/{@code fill(FluidStack,
 * FluidAction)}/{@code drain(...)}) is gone - {@code IFluidHandlerAdv} now extends {@code
 * ResourceHandler<FluidResource>}, a per-index (one index per wrapped {@link Tank}) transactional interface.
 * Each index just delegates straight to the {@link Tank} at that index, since every {@code Tank} is itself
 * already a single-index {@code ResourceHandler<FluidResource>}. */
public class TankManager extends ForwardingList<Tank> implements IFluidHandlerAdv {

    private final List<Tank> tanks = new ArrayList<>();

    public TankManager() {}

    public TankManager(Tank... tanks) {
        addAll(Arrays.asList(tanks));
    }

    @Override
    protected List<Tank> delegate() {
        return tanks;
    }

    public void addAll(Tank... values) {
        Collections.addAll(this, values);
    }

    public void addDrops(NonNullList<ItemStack> toDrop) {
        FluidItemDrops.addFluidDrops(toDrop, toArray(new Tank[0]));
    }

    public boolean onActivated(Player player, BlockPos pos, InteractionHand hand) {
        return FluidUtilBC.onTankActivated(player, pos, hand, this);
    }

    private List<Tank> getFillOrderTanks() {
        List<Tank> list = new ArrayList<>();
        for (Tank t : tanks) {
            if (t.canFill() && !t.canDrain()) {
                list.add(t);
            }
        }
        for (Tank t : tanks) {
            if (t.canFill() && t.canDrain()) {
                list.add(t);
            }
        }
        return list;
    }

    private List<Tank> getDrainOrderTanks() {
        List<Tank> list = new ArrayList<>();
        for (Tank t : tanks) {
            if (!t.canFill() && t.canDrain()) {
                list.add(t);
            }
        }
        for (Tank t : tanks) {
            if (t.canFill() && t.canDrain()) {
                list.add(t);
            }
        }
        return list;
    }

    // ResourceHandler<FluidResource>
    // size() is satisfied by the inherited ForwardingList#size() - "number of indices" and "number of tanks"
    // are exactly the same thing here (one index per wrapped Tank), so no override is needed.

    @Override
    public FluidResource getResource(int index) {
        return FluidResource.of(get(index).getFluid());
    }

    @Override
    public long getAmountAsLong(int index) {
        return get(index).getFluidAmount();
    }

    @Override
    public long getCapacityAsLong(int index, FluidResource resource) {
        return get(index).getCapacity();
    }

    @Override
    public boolean isValid(int index, FluidResource resource) {
        return get(index).isValid(0, resource);
    }

    @Override
    public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
        return get(index).insert(0, resource, amount, transaction);
    }

    @Override
    public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
        return get(index).extract(0, resource, amount, transaction);
    }

    public int fill(FluidStack resource, boolean doFill) {
        if (resource.isEmpty()) {
            return 0;
        }
        int filled = 0;
        FluidStack remaining = resource;
        for (Tank tank : getFillOrderTanks()) {
            int used = tank.fill(remaining, doFill);
            if (used > 0) {
                remaining = remaining.copyWithAmount(remaining.getAmount() - used);
                filled += used;
                if (remaining.getAmount() <= 0) {
                    return filled;
                }
            }
        }
        return filled;
    }

    public FluidStack drain(FluidStack resource, boolean doDrain) {
        if (resource.isEmpty()) {
            return FluidStack.EMPTY;
        }
        int drainedTotal = 0;
        int left = resource.getAmount();
        for (Tank tank : getDrainOrderTanks()) {
            if (!FluidStack.isSameFluidSameComponents(resource, tank.getFluid())) {
                continue;
            }
            FluidStack drained = tank.drain(left, doDrain);
            if (!drained.isEmpty() && drained.getAmount() > 0) {
                drainedTotal += drained.getAmount();
                left -= drained.getAmount();
            }
        }
        return drainedTotal <= 0 ? FluidStack.EMPTY : resource.copyWithAmount(drainedTotal);
    }

    public FluidStack drain(int maxDrain, boolean doDrain) {
        FluidStack draining = FluidStack.EMPTY;
        for (Tank tank : getDrainOrderTanks()) {
            if (draining.isEmpty()) {
                FluidStack drained = tank.drain(maxDrain, doDrain);
                if (!drained.isEmpty() && drained.getAmount() > 0) {
                    draining = drained;
                    maxDrain -= drained.getAmount();
                }
            } else if (FluidStack.isSameFluidSameComponents(draining, tank.getFluid())) {
                FluidStack drained = tank.drain(maxDrain, doDrain);
                if (!drained.isEmpty() && drained.getAmount() > 0) {
                    draining.grow(drained.getAmount());
                    maxDrain -= drained.getAmount();
                }
            }
        }
        return draining;
    }

    @Override
    public FluidStack drain(IFluidFilter filter, int maxDrain, boolean doDrain) {
        if (filter == null) {
            return FluidStack.EMPTY;
        }
        FluidStack draining = FluidStack.EMPTY;
        for (Tank tank : getDrainOrderTanks()) {
            if (!filter.matches(tank.getFluid())) {
                continue;
            }
            if (draining.isEmpty()) {
                FluidStack drained = tank.drain(maxDrain, doDrain);
                if (!drained.isEmpty() && drained.getAmount() > 0) {
                    draining = drained;
                    maxDrain -= drained.getAmount();
                }
            } else if (FluidStack.isSameFluidSameComponents(draining, tank.getFluid())) {
                FluidStack drained = tank.drain(maxDrain, doDrain);
                if (!drained.isEmpty() && drained.getAmount() > 0) {
                    draining.grow(drained.getAmount());
                    maxDrain -= drained.getAmount();
                }
            }
        }
        return draining;
    }

    public CompoundTag serializeNBT() {
        CompoundTag nbt = new CompoundTag();
        for (Tank t : tanks) {
            nbt.put(t.getTankName(), t.serializeNBT());
        }
        return nbt;
    }

    public void deserializeNBT(CompoundTag nbt) {
        for (Tank t : tanks) {
            t.readFromNBT(nbt.getCompoundOrEmpty(t.getTankName()));
        }
    }

    public void writeData(PacketBufferBC buffer) {
        for (Tank tank : tanks) {
            tank.writeToBuffer(buffer);
        }
    }


    public void readData(PacketBufferBC buffer) {
        for (Tank tank : tanks) {
            tank.readFromBuffer(buffer);
        }
    }
}
