/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.factory.tile;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.resources.Identifier;
import net.minecraft.core.BlockPos;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import buildcraft.lib.net.MessageContext;
import buildcraft.lib.net.Side;

import buildcraft.api.core.EnumPipePart;
import buildcraft.api.core.IFluidFilter;
import buildcraft.api.core.IFluidHandlerAdv;
import buildcraft.api.tiles.IDebuggable;

import buildcraft.lib.fluid.FluidSmoother;
import buildcraft.lib.fluid.FluidSmoother.FluidStackInterp;
import buildcraft.lib.fluid.Tank;
import buildcraft.lib.misc.AdvancementUtil;
import buildcraft.lib.misc.CapUtil;
import buildcraft.lib.misc.FluidUtilBC;
import buildcraft.lib.misc.data.IdAllocator;
import buildcraft.lib.net.PacketBufferBC;
import buildcraft.lib.tile.TileBC_Neptune;

import buildcraft.factory.BCFactoryBlocks;
import buildcraft.factory.BCFactoryGuis;

public class TileTank extends TileBC_Neptune implements IDebuggable, IFluidHandlerAdv {
    public static final IdAllocator IDS = TileBC_Neptune.IDS.makeChild("tank");
    public static final int NET_FLUID_DELTA = IDS.allocId("FLUID_DELTA");

    private static final Identifier ADVANCEMENT_STORE_FLUIDS = Identifier.parse("buildcraftfactory:fluid_storage");

    private static boolean isPlayerInteracting = false;

    public final Tank tank;
    public final FluidSmoother smoothedTank;

    private int lastComparatorLevel;

    public TileTank(BlockPos pos, BlockState state) {
        this(BCFactoryBlocks.TILE_TANK.get(), pos, state);
    }

    public TileTank(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        this(type, pos, state, 16 * FluidType.BUCKET_VOLUME);
    }

    protected TileTank(BlockEntityType<?> type, BlockPos pos, BlockState state, int capacity) {
        this(type, pos, state, new Tank("tank", capacity, null));
    }

    protected TileTank(BlockEntityType<?> type, BlockPos pos, BlockState state, Tank tank) {
        super(type, pos, state);
        tank.setTileEntity(this);
        this.tank = tank;
        tankManager.add(tank);
        caps.addCapabilityInstance(CapUtil.CAP_FLUIDS, this, EnumPipePart.VALUES);
        smoothedTank = new FluidSmoother(w -> createAndSendMessage(NET_FLUID_DELTA, w), tank);
    }

    @Override
    public IdAllocator getIdAllocator() {
        return IDS;
    }

    public int getComparatorLevel() {
        int amount = tank.getFluidAmount();
        int cap = tank.getCapacity();
        return amount * 14 / cap + (amount > 0 ? 1 : 0);
    }

    // ITickable

    public void update() {
        smoothedTank.tick(level);

        if (!level.isClientSide()) {
            int compLevel = getComparatorLevel();
            if (compLevel != lastComparatorLevel) {
                lastComparatorLevel = compLevel;
                setChanged();
            }
        }
    }

    // BlockEntity

    @Override
    public void onPlacedBy(LivingEntity placer, ItemStack stack) {
        super.onPlacedBy(placer, stack);
        if (!placer.level().isClientSide()) {
            isPlayerInteracting = true;
            balanceTankFluids();
            isPlayerInteracting = false;
        }
    }

    /** Moves fluids around to their preferred positions. (For gaseous fluids this will move everything as high as
     * possible, for liquid fluids this will move everything as low as possible.) */
    public void balanceTankFluids() {
        List<TileTank> tanks = getConnectedTanks();
        FluidStack fluid = FluidStack.EMPTY;
        for (TileTank tile : tanks) {
            FluidStack held = tile.tank.getFluid();
            if (held.isEmpty()) {
                continue;
            }
            if (fluid.isEmpty()) {
                fluid = held;
            } else if (!FluidStack.isSameFluidSameComponents(fluid, held)) {
                return;
            }
        }
        if (fluid.isEmpty()) {
            return;
        }
        if (fluid.getFluid().getFluidType().isLighterThanAir()) {
            Collections.reverse(tanks);
        }
        TileTank prev = null;
        for (TileTank tile : tanks) {
            if (prev != null) {
                FluidUtilBC.move(tile.tank, prev.tank);
            }
            prev = tile;
        }
    }

    @Override
    public boolean onActivated(Player player, InteractionHand hand, Direction facing, float hitX, float hitY,
        float hitZ) {
        int amountBefore = tank.getFluidAmount();
        isPlayerInteracting = true;
        boolean didChange = FluidUtilBC.onTankActivated(player, getBlockPos(), hand, this);
        isPlayerInteracting = false;
        if (didChange && !player.level().isClientSide() && amountBefore < tank.getFluidAmount()) {
            AdvancementUtil.unlockAdvancement(player, ADVANCEMENT_STORE_FLUIDS);
        }
        if (!didChange) {
            if (!level.isClientSide()) {
                BCFactoryGuis.TANK.openGUI(player, getBlockPos());
            }
        }
        return true;
    }

    // Networking

    @Override
    public void writePayload(int id, PacketBufferBC buffer, Side side) {
        super.writePayload(id, buffer, side);
        if (side == Side.SERVER) {
            if (id == NET_RENDER_DATA) {
                writePayload(NET_FLUID_DELTA, buffer, side);
            } else if (id == NET_FLUID_DELTA) {
                smoothedTank.writeInit(buffer);
            } else if (id == NET_GUI_DATA || id == NET_GUI_TICK) {
                tankManager.writeData(buffer);
            }
        }
    }

    @Override
    public void readPayload(int id, PacketBufferBC buffer, Side side, MessageContext ctx) throws IOException {
        super.readPayload(id, buffer, side, ctx);
        if (side == Side.CLIENT) {
            if (id == NET_RENDER_DATA) {
                readPayload(NET_FLUID_DELTA, buffer, side, ctx);
                smoothedTank.resetSmoothing(getLevel());
            } else if (id == NET_FLUID_DELTA) {
                smoothedTank.handleMessage(getLevel(), buffer);
            } else if (id == NET_GUI_DATA || id == NET_GUI_TICK) {
                tankManager.readData(buffer);
            }
        }
    }

    // IDebuggable

    @Override
    public void getDebugInfo(List<String> left, List<String> right, Direction side) {
        left.add("fluid = " + tank.getDebugString());
        smoothedTank.getDebugInfo(left, right, side);
    }

    // Rendering

    public FluidStackInterp getFluidForRender(float partialTicks) {
        return smoothedTank.getFluidForRender(partialTicks);
    }

    // Tank helper methods

    /** Tests to see if this tank can connect to the other one, in the given direction. BuildCraft itself only calls
     * with {@link Direction#UP} or {@link Direction#DOWN}, however addons are free to call with any of the other 4
     * non-null faces. (Although an addon calling from other faces must provide some way of transferring fluids around).
     *
     * @param other The other tank.
     * @param direction The direction that the other tank is, from this tank.
     * @return True if this can connect, false otherwise. */
    public boolean canConnectTo(TileTank other, Direction direction) {
        return true;
    }

    /** Helper for {@link #canConnectTo(TileTank, Direction)} that only returns true if both tanks can connect to each
     * other.
     *
     * @param from
     * @param to
     * @param direction The direction from the "from" tank, to the "to" tank, such that
     *            {@link Objects#equals(Object, Object) Objects.equals(}{@link TileTank#getBlockPos()
     *            from.getBlockPos()}.{@link BlockPos#relative(Direction) relative(direction)}, {@link TileTank#getBlockPos()
     *            to.getBlockPos()}) returns true.
     * @return True if both could connect, false otherwise. */
    public static boolean canTanksConnect(TileTank from, TileTank to, Direction direction) {
        return from.canConnectTo(to, direction) && to.canConnectTo(from, direction.getOpposite());
    }

    /** @return A list of all connected tanks around this block, ordered by position from bottom to top. */
    private List<TileTank> getConnectedTanks() {
        // double-ended queue rather than array list to avoid
        // the copy operation when we search downwards
        Deque<TileTank> tanks = new ArrayDeque<>();
        tanks.add(this);
        TileTank prevTank = this;
        while (true) {
            BlockEntity tileAbove = prevTank.getNeighbourTile(Direction.UP);
            if (!(tileAbove instanceof TileTank)) {
                break;
            }
            TileTank tankUp = (TileTank) tileAbove;
            if (tankUp != null && canTanksConnect(prevTank, tankUp, Direction.UP)) {
                tanks.addLast(tankUp);
            } else {
                break;
            }
            prevTank = tankUp;
        }
        prevTank = this;
        while (true) {
            BlockEntity tileBelow = prevTank.getNeighbourTile(Direction.DOWN);
            if (!(tileBelow instanceof TileTank)) {
                break;
            }
            TileTank tankBelow = (TileTank) tileBelow;
            if (tankBelow != null && canTanksConnect(prevTank, tankBelow, Direction.DOWN)) {
                tanks.addFirst(tankBelow);
            } else {
                break;
            }
            prevTank = tankBelow;
        }
        return new ArrayList<>(tanks);
    }

    private FluidStack computeTotalFluid() {
        List<TileTank> tanks = getConnectedTanks();
        FluidStack bottom = tanks.get(0).tank.getFluid();
        FluidStack top = tanks.get(tanks.size() - 1).tank.getFluid();
        FluidStack total = !bottom.isEmpty() ? bottom : top;
        if (total.isEmpty()) {
            return FluidStack.EMPTY;
        }
        int amount = 0;
        for (TileTank t : tanks) {
            FluidStack other = t.tank.getFluid();
            if (!other.isEmpty()) {
                amount += other.getAmount();
            }
        }
        return total.copyWithAmount(amount);
    }

    private int computeTotalCapacity() {
        int capacity = 0;
        for (TileTank t : getConnectedTanks()) {
            capacity += t.tank.getCapacity();
        }
        return capacity;
    }

    // ResourceHandler<FluidResource>

    @Override
    public int size() {
        return 1;
    }

    @Override
    public FluidResource getResource(int index) {
        return FluidResource.of(computeTotalFluid());
    }

    @Override
    public long getAmountAsLong(int index) {
        return computeTotalFluid().getAmount();
    }

    @Override
    public long getCapacityAsLong(int index, FluidResource resource) {
        return computeTotalCapacity();
    }

    @Override
    public boolean isValid(int index, FluidResource resource) {
        return true;
    }

    @Override
    public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
        if (resource.isEmpty()) {
            return 0;
        }
        FluidStack toFill = resource.toStack(amount);
        List<TileTank> tanks = getConnectedTanks();
        for (TileTank t : tanks) {
            FluidStack current = t.tank.getFluid();
            if (!current.isEmpty() && !FluidStack.isSameFluidSameComponents(current, toFill)) {
                return 0;
            }
        }
        boolean gas = toFill.getFluid().getFluidType().isLighterThanAir();
        if (gas) {
            Collections.reverse(tanks);
        }
        int filled = 0;
        for (TileTank t : tanks) {
            int tankFilled = t.tank.insert(0, resource, amount - filled, transaction);
            if (tankFilled > 0) {
                if (isPlayerInteracting) {
                    t.sendNetworkUpdate(NET_RENDER_DATA);
                }
                filled += tankFilled;
                if (filled >= amount) {
                    break;
                }
            }
        }
        return filled;
    }

    @Override
    public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
        return extractFiltered(stack -> resource.matches(stack), amount, transaction);
    }

    /** Real implementation backing both {@link #extract} and {@link #drain(IFluidFilter, int, boolean)} - drains
     * up to {@code maxDrain} from whichever connected tank(s) match {@code filter}, in gas-aware order. */
    private int extractFiltered(Predicate<FluidStack> filter, int maxDrain, TransactionContext transaction) {
        if (maxDrain <= 0) {
            return 0;
        }
        List<TileTank> tanks = getConnectedTanks();
        boolean gas = false;
        for (TileTank tile : tanks) {
            FluidStack fluid = tile.tank.getFluid();
            if (!fluid.isEmpty()) {
                gas = fluid.getFluid().getFluidType().isLighterThanAir();
                break;
            }
        }
        if (!gas) {
            Collections.reverse(tanks);
        }
        int totalDrained = 0;
        for (TileTank t : tanks) {
            int realMax = maxDrain - totalDrained;
            if (realMax <= 0) {
                break;
            }
            FluidResource resource = t.tank.getResource(0);
            if (resource.isEmpty() || !filter.test(resource.toStack(1))) {
                continue;
            }
            int drained = t.tank.extract(0, resource, realMax, transaction);
            if (drained <= 0) {
                continue;
            }
            if (isPlayerInteracting) {
                t.sendNetworkUpdate(NET_RENDER_DATA);
            }
            totalDrained += drained;
        }
        return totalDrained;
    }

    // IFluidHandlerAdv

    @Override
    public FluidStack drain(IFluidFilter filter, int maxDrain, boolean doDrain) {
        try (Transaction tx = Transaction.openRoot()) {
            // Reading the resource before extraction (the extracted amount alone doesn't tell us which fluid
            // was drained, and the connected tanks could in theory hold different fluids).
            FluidResource resource = FluidResource.EMPTY;
            for (TileTank t : getConnectedTanks()) {
                FluidResource candidate = t.tank.getResource(0);
                if (!candidate.isEmpty() && filter.matches(candidate.toStack(1))) {
                    resource = candidate;
                    break;
                }
            }
            int extracted = extractFiltered(stack -> filter.matches(stack), maxDrain, tx);
            if (doDrain) {
                tx.commit();
            }
            return resource.toStack(extracted);
        }
    }
}
