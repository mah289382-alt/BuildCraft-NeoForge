/*
 * Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package buildcraft.lib.fluid;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.resource.ResourceStack;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import buildcraft.api.core.IFluidFilter;
import buildcraft.api.core.IFluidHandlerAdv;

import buildcraft.lib.gui.ContainerBC_Neptune;
import buildcraft.lib.gui.elem.ToolTip;
import buildcraft.lib.gui.help.ElementHelpInfo;
import buildcraft.lib.misc.LocaleUtil;
import buildcraft.lib.misc.SoundUtil;
import buildcraft.lib.net.PacketBufferBC;
import buildcraft.lib.net.cache.BuildCraftObjectCaches;
import buildcraft.lib.net.cache.NetworkedFluidStackCache;
import buildcraft.lib.tile.TileBC_Neptune;

/** Provides a useful implementation of a fluid tank that can save + load, and has a few helper functions. Can
 * optionally specify a filter to only allow a limited types of fluids in the tank.
 *
 * <p><b>Porting note (Forge 1.12.2 -> NeoForge 1.21+):</b> {@code FluidStack} is now a non-null type --
 * {@code null}/no-fluid is represented by {@code FluidStack.EMPTY} and {@link FluidStack#isEmpty()}.
 * {@code FluidStack.amount} (a public field) -> {@link FluidStack#getAmount()}/{@link FluidStack#setAmount(int)}.
 * {@code FluidStack.isFluidEqual(other)} -> {@code FluidStack.isSameFluidSameComponents(this, other)}.
 * {@code net.minecraftforge.fluids.Fluid} -> {@code net.minecraft.world.level.material.Fluid}.
 * <p>
 * <b>Porting note (transfer API):</b> the base {@code FluidTank} (capability templates) is deprecated for
 * removal in favour of {@link FluidStacksResourceHandler} (a single-tank {@code ResourceHandler<FluidResource>}
 * with size 1), which this class now extends instead. {@code FluidTank}'s own {@code getFluid}/{@code
 * setFluid}/{@code getCapacity}/{@code fill}/{@code drain}/{@code isFluidValid}/{@code onContentsChanged}
 * convenience methods don't exist on the leaner {@code FluidStacksResourceHandler} base, so they're
 * re-implemented here directly on top of the real {@code ResourceHandler} primitives ({@code
 * getResource}/{@code getAmountAsInt}/{@code set}/transactional {@code insert}/{@code extract}). Bucket
 * &lt;-&gt; tank interaction ({@code transferStackToTank}) used to hand-roll fill/drain logic against the old
 * {@code IFluidHandlerItem}; now delegates to {@code FluidUtil}'s own {@code interactWithFluidHandler}-style
 * pattern (built on {@link ItemAccess}/{@code Capabilities.Fluid.ITEM}/{@code ResourceHandlerUtil.moveFirst}),
 * just pointed at the container's cursor stack (via {@link ItemAccess#forPlayerCursor}) instead of a held item,
 * since this is GUI-click interaction rather than right-click-in-world interaction.
 * <p>
 * <b>Porting note:</b> {@code net.neoforged.neoforge.transfer}/{@code transfer.fluid} are {@code @NullMarked}
 * (JSpecify) upstream, but this codebase doesn't use JSpecify annotations elsewhere - adopting it package-wide
 * is out of scope for this port, so the resulting "override doesn't repeat the @NullMarked contract" nags are
 * suppressed here rather than mixing annotation systems for just this one class (same choice already made for
 * {@code ContainerBC_Neptune}). */
@SuppressWarnings("NullableProblems")
public class Tank extends FluidStacksResourceHandler implements IFluidHandlerAdv {
    public static final String DEFAULT_HELP_KEY = "buildcraft.help.tank.generic";

    public int colorRenderCache = 0xFFFFFF;

    protected final ToolTip toolTip = new ToolTip() {
        @Override
        public void refresh() {
            refreshTooltip();
        }
    };

    @Nonnull
    private final String name;

    protected BlockEntity tile;

    private boolean canFill = true, canDrain = true;

    @Nonnull
    private Predicate<FluidStack> filter;

    NetworkedFluidStackCache.Link clientFluid = null;
    int clientAmount = 0;

    public ElementHelpInfo helpInfo;

    protected static Map<Fluid, Integer> fluidColors = new HashMap<>();

    /** Creates a tank with the given name and capacity (in milli buckets) with no filter set (so any fluid can go into
     * the tank) */
    public Tank(@Nonnull String name, int capacity, BlockEntity tile) {
        this(name, capacity, tile, null);
    }

    /** Creates a tank with the given name and capacity (in milli buckets) with the specified filter set.
     * <p>
     * If the filter returns true for a given {@link FluidStack} then it will be allowed in the tank. The given
     * stack will never be {@code null}. */
    public Tank(@Nonnull String name, int capacity, BlockEntity tile, @Nullable Predicate<FluidStack> filter) {
        super(1, capacity);
        this.name = name;
        this.tile = tile;
        this.filter = filter == null ? (anyFluid -> true) : filter;
        helpInfo = new ElementHelpInfo("buildcraft.help.tank.title." + name, 0xFF_00_00_00 | name.hashCode(),
            DEFAULT_HELP_KEY);
    }

    /** <b>Porting note:</b> the old Forge 1.12.2 {@code FluidTank} kept a mutable reference to its owning tile, with
     * this setter used to re-home a tank when it's moved between tile instances (e.g. {@code TileHeatExchange}'s
     * section merging/rotation). */
    public void setTileEntity(BlockEntity tile) {
        this.tile = tile;
    }

    public void setFilter(Predicate<FluidStack> filter) {
        if (filter == null) {
            throw new NullPointerException("filter");
        }
        this.filter = filter;
    }

    /** <b>Porting note:</b> The old Forge 1.12.2 {@code FluidTank} had {@code canFill}/{@code canDrain} fields with
     * {@code setCanFill}/{@code setCanDrain} setters. The new NeoForge {@code FluidTank} no longer has these, so
     * they're re-implemented here as plain fields. */
    public Tank setCanFill(boolean canFill) {
        this.canFill = canFill;
        return this;
    }

    public Tank setCanDrain(boolean canDrain) {
        this.canDrain = canDrain;
        return this;
    }

    public boolean canFill() {
        return canFill;
    }

    public boolean canDrain() {
        return canDrain;
    }

    @Nonnull
    public String getTankName() {
        return name;
    }

    /** @return The current contents of this tank - never {@code null}, use {@link FluidStack#isEmpty()}. */
    @Nonnull
    public FluidStack getFluid() {
        return getResource(0).toStack(getAmountAsInt(0));
    }

    /** Directly overwrites this tank's contents, bypassing {@link #isFluidValid}/capacity checks - matches the
     * old {@code FluidTank#setFluid}'s unconditional-overwrite semantics. */
    public void setFluid(@Nonnull FluidStack stack) {
        set(0, FluidResource.of(stack), stack.getAmount());
    }

    public int getFluidAmount() {
        return getAmountAsInt(0);
    }

    /** @return The capacity of this tank, in milli-buckets. */
    public int getCapacity() {
        return capacity;
    }

    public boolean isEmpty() {
        return getFluid().isEmpty();
    }

    public boolean isFull() {
        FluidStack fluidStack = getFluid();
        return !fluidStack.isEmpty() && fluidStack.getAmount() >= getCapacity();
    }

    public Fluid getFluidType() {
        FluidStack fluidStack = getFluid();
        return fluidStack.isEmpty() ? null : fluidStack.getFluid();
    }

    public CompoundTag serializeNBT() {
        return writeToNBT(new CompoundTag());
    }

    public final CompoundTag writeToNBT(CompoundTag nbt) {
        FluidStack stack = getFluid();
        if (!stack.isEmpty()) {
            nbt.putString("FluidName", BuiltInRegistries.FLUID.getKey(stack.getFluid()).toString());
            nbt.putInt("Amount", stack.getAmount());
        }
        writeTankToNBT(nbt);
        return nbt;
    }

    public final Tank readFromNBT(CompoundTag nbt) {
        if (nbt.contains(name)) {
            // Old style of saving + loading
            CompoundTag tankData = nbt.getCompoundOrEmpty(name);
            readFluidFromNBT(tankData);
            readTankFromNBT(tankData);
        } else {
            readFluidFromNBT(nbt);
            readTankFromNBT(nbt);
        }
        return this;
    }

    /** <b>Porting note:</b> {@code BuiltInRegistries.FLUID} is a {@code DefaultedRegistry<Fluid>} (registered
     * with {@code Fluids.EMPTY} as its fallback) - {@code getValue(Identifier)} is {@code @NonNull} and never
     * actually returns {@code null} any more for an unknown/invalid key, it falls back to {@code Fluids.EMPTY}
     * instead. The old {@code != null} check is checked against {@code Fluids.EMPTY} now instead, to correctly
     * detect "unknown fluid name" the same way the original 1.12 {@code null} check did. */
    private void readFluidFromNBT(CompoundTag nbt) {
        if (nbt.contains("FluidName")) {
            Fluid fluidType = BuiltInRegistries.FLUID.getValue(Identifier.parse(nbt.getStringOr("FluidName", "")));
            int amount = nbt.getIntOr("Amount", 0);
            if (fluidType != Fluids.EMPTY && amount > 0) {
                setFluid(new FluidStack(fluidType, amount));
                return;
            }
        }
        setFluid(FluidStack.EMPTY);
    }

    /** Writes some additional information to the nbt, for example {@link SingleUseTank} will write out the filtering
     * fluid. */
    protected void writeTankToNBT(CompoundTag nbt) {}

    /** Reads some additional information to the nbt, for example {@link SingleUseTank} will read in the filtering
     * fluid. */
    protected void readTankFromNBT(CompoundTag nbt) {}

    public ToolTip getToolTip() {
        return toolTip;
    }

    protected void refreshTooltip() {
        toolTip.clear();
        int amount = clientAmount;
        FluidStack fluidStack = clientFluid == null ? null : clientFluid.get().copy();
        if (fluidStack != null && !fluidStack.isEmpty() && amount > 0) {
            toolTip.add(fluidStack.getHoverName().getString());
        }
        toolTip.add(ChatFormatting.GRAY + LocaleUtil.localizeFluidStaticAmount(amount, getCapacity()));
        FluidStack serverFluid = getFluid();
        if (!serverFluid.isEmpty() && serverFluid.getAmount() > 0) {
            toolTip.add(ChatFormatting.RED + "BUG: Server-side fluid on client!");
            toolTip.add(serverFluid.getHoverName().getString());
            toolTip.add(LocaleUtil.localizeFluidStaticAmount(serverFluid.getAmount(), getCapacity()));
        }
    }

    /** @deprecated {@code canFillFluidType} was an {@code @Override} of the old Forge 1.12.2 {@code FluidTank}. The
     *             real override point in modern NeoForge is {@link #isFluidValid(FluidStack)}; this method is kept as a
     *             thin wrapper since other classes (e.g. {@code TankProperties}) call it by this name. */
    @Deprecated
    public boolean canFillFluidType(FluidStack fluid) {
        return isFluidValid(fluid);
    }

    /** @return {@code true} if this tank's filter (and base validity) would allow the given stack - matches the
     *          old {@code FluidTank#isFluidValid}'s real override point. */
    public boolean isFluidValid(FluidStack stack) {
        return !stack.isEmpty() && isValid(0, FluidResource.of(stack)) && filter.test(stack);
    }

    @Override
    public boolean isValid(int index, FluidResource resource) {
        return !resource.isEmpty() && filter.test(resource.toStack(1));
    }

    /** {@code boolean}-based convenience wrapper around the transactional {@link #insert}. */
    public int fill(FluidStack resource, boolean doFill) {
        if (resource.isEmpty() || !canFill) {
            return 0;
        }
        try (Transaction tx = Transaction.openRoot()) {
            int inserted = insert(0, FluidResource.of(resource), resource.getAmount(), tx);
            if (doFill) {
                tx.commit();
            }
            return inserted;
        }
    }

    /** {@code boolean}-based convenience wrapper around the transactional {@link #extract}. */
    public FluidStack drain(int maxDrain, boolean doDrain) {
        if (maxDrain <= 0 || !canDrain) {
            return FluidStack.EMPTY;
        }
        FluidResource resource = getResource(0);
        if (resource.isEmpty()) {
            return FluidStack.EMPTY;
        }
        try (Transaction tx = Transaction.openRoot()) {
            int extracted = extract(0, resource, maxDrain, tx);
            if (doDrain) {
                tx.commit();
            }
            return resource.toStack(extracted);
        }
    }

    /** {@code boolean}-based convenience wrapper around the transactional {@link #extract}. */
    public FluidStack drain(FluidStack resource, boolean doDrain) {
        if (resource.isEmpty() || !canDrain) {
            return FluidStack.EMPTY;
        }
        try (Transaction tx = Transaction.openRoot()) {
            int extracted = extract(0, FluidResource.of(resource), resource.getAmount(), tx);
            if (doDrain) {
                tx.commit();
            }
            return resource.copyWithAmount(extracted);
        }
    }

    /** {@code boolean}-based convenience wrapper, equivalent to {@link #fill(FluidStack, boolean)}. Kept for source
     * compatibility with code ported from the Forge 1.12.2 {@code FluidTank}, which had a separate
     * non-capability-checked {@code fillInternal}. */
    public int fillInternal(FluidStack resource, boolean doFill) {
        return fill(resource, doFill);
    }

    /** {@code boolean}-based convenience wrapper, equivalent to {@link #drain(int, boolean)}. Kept for source
     * compatibility with code ported from the Forge 1.12.2 {@code FluidTank}, which had a separate
     * non-capability-checked {@code drainInternal}. */
    public FluidStack drainInternal(int maxDrain, boolean doDrain) {
        return drain(maxDrain, doDrain);
    }

    @Override
    public FluidStack drain(IFluidFilter drainFilter, int maxDrain, boolean doDrain) {
        if (drainFilter == null) {
            return FluidStack.EMPTY;
        }
        FluidStack currentFluid = getFluid();
        if (!currentFluid.isEmpty() && drainFilter.matches(currentFluid)) {
            return drain(maxDrain, doDrain);
        }
        return FluidStack.EMPTY;
    }

    @Override
    protected void onContentsChanged(int index, FluidStack previousContents) {
        if (tile instanceof TileBC_Neptune) {
            ((TileBC_Neptune) tile).markChunkDirty();
        }
    }

    @Override
    public String toString() {
        return "Tank [" + getContentsString() + "]";
    }

    public String getContentsString() {
        FluidStack stack = getFluid();
        if (!stack.isEmpty()) {
            return stack.getHoverName().getString() + LocaleUtil.localizeFluidStaticAmount(this);
        }
        return LocaleUtil.localizeFluidStaticAmount(0, getCapacity());
    }

    public void writeToBuffer(PacketBufferBC buffer) {
        FluidStack stack = getFluid();
        if (stack.isEmpty()) {
            buffer.writeBoolean(false);
        } else {
            buffer.writeBoolean(true);
            buffer.writeInt(BuildCraftObjectCaches.CACHE_FLUIDS.server().store(stack));
        }
        buffer.writeInt(getFluidAmount());
    }


    public void readFromBuffer(PacketBufferBC buffer) {
        if (buffer.readBoolean()) {
            clientFluid = BuildCraftObjectCaches.CACHE_FLUIDS.client().retrieve(buffer.readInt());
        } else {
            clientFluid = null;
        }
        clientAmount = buffer.readInt();
    }

    public FluidStack getFluidForRender() {
        if (clientFluid == null) {
            return null;
        } else {
            FluidStack stackBase = clientFluid.get();
            return stackBase.copyWithAmount(clientAmount);
        }
    }

    public int getClientAmount() {
        return clientAmount;
    }

    public String getDebugString() {
        FluidStack f = getFluidForRender();
        if (f == null || f.isEmpty()) f = getFluid();
        return f.getAmount() + " / " + capacity + " mB of "
            + (!f.isEmpty() ? BuiltInRegistries.FLUID.getKey(f.getFluid()) : "n/a");
    }

    public void onGuiClicked(ContainerBC_Neptune container) {
        Player player = container.player;
        ItemStack held = player.containerMenu.getCarried();
        if (held.isEmpty()) {
            return;
        }
        ItemStack stack = transferStackToTank(container, held);
        player.containerMenu.setCarried(stack);
        player.inventoryMenu.broadcastChanges();
        if (player.containerMenu != player.inventoryMenu) {
            player.containerMenu.broadcastChanges();
        }
    }

    /** Override point for tanks that should accept solid (non-fluid-container) items directly as a fluid
     * source - e.g. a "solid coolant" block/item that has no {@code Capabilities.Fluid.ITEM} capability of its
     * own, but should still be consumable by inserting it into this tank.
     * <p>
     * <b>Porting note:</b> replaces the 1.12.2 {@code FluidTank#map(ItemStack, int)}/{@code FluidGetResult}
     * hook, which doesn't exist on the new {@code FluidStacksResourceHandler}-based {@link Tank} at all (that
     * whole item-insertion-mapping concept was dropped when {@link Tank} was migrated off the old fluid-handler
     * capability system - it's a pure {@code ResourceHandler<FluidResource>} now, with no item-handling
     * awareness of its own). This is the real replacement extension point: called from {@link
     * #transferStackToTank} before the normal fluid-container-based transfer is attempted, so subclasses that
     * need this (e.g. {@code TileEngineIron_BC8}'s coolant tank) can hook in without {@link Tank} itself needing
     * to know about fuel/coolant registries.
     *
     * @param stack A single-count view of the item being inserted - never mutate it; the caller decides how much
     *              of the original stack to consume based on the returned amount.
     * @param space The remaining capacity of this tank, in mB, available for this fill.
     * @return The fluid equivalent of consuming one {@code stack} item, or {@code null}/empty if this stack
     *         isn't a special case for this tank (the caller then falls through to the normal fluid-container
     *         transfer logic). */
    @Nullable
    protected FluidStack mapItemToFluid(ItemStack stack, int space) {
        return null;
    }

    /** Attempts to transfer the cursor stack held in {@code container} to/from this tank - first tries {@link
     * #mapItemToFluid} for a solid-item-to-fluid conversion, then tries to fill this tank from the item (as a
     * fluid container), then tries to drain this tank into the item.
     * <p>
     * <b>Porting note:</b> previously hand-rolled this fill/drain logic against the old {@code
     * IFluidHandlerItem}/{@code FluidUtil.getFluidHandler(ItemStack)}. Now uses {@link
     * ItemAccess#forPlayerCursor}/{@code Capabilities.Fluid.ITEM} to get a {@code ResourceHandler<FluidResource>}
     * view of the cursor stack (which can mutate the stack in place, including swapping a filled bucket in for
     * an empty one), and {@code FluidUtil.triggerSoundAndGameEvent} for the fill/empty sound - the same pieces
     * {@code FluidUtil#interactWithFluidHandler} itself is built from, just pointed at the GUI cursor instead of
     * a held item, since this is a GUI click rather than a right-click-in-world interaction.
 * <p>
 * {@code Level} implements {@code AutoCloseable} now (closed by the server on unload), but that's purely an
 * internal lifecycle detail - calling code reading {@code player.level()} should never try to close it itself,
 * so the "resource not used in try-with-resources" inspection is a false positive here (same as elsewhere in
 * this port, e.g. {@code ContainerBC_Neptune#sendMessage}). */
    @SuppressWarnings("resource")
    public ItemStack transferStackToTank(ContainerBC_Neptune container, ItemStack stack) {
        Player player = container.player;

        if (player.level().isClientSide()) {
            return stack;
        }
        if (stack.isEmpty()) {
            return stack;
        }

        FluidStack mapped = mapItemToFluid(stack.copyWithCount(1), getCapacity() - getFluidAmount());
        if (mapped != null && !mapped.isEmpty()) {
            try (Transaction tx = Transaction.openRoot()) {
                int inserted = insert(0, FluidResource.of(mapped), mapped.getAmount(), tx);
                if (inserted > 0) {
                    tx.commit();
                    SoundUtil.playBucketEmpty(player.level(), player.blockPosition(), mapped.copyWithAmount(inserted));
                    ItemStack leftover = stack.copy();
                    leftover.shrink(1);
                    return leftover;
                }
            }
            return stack;
        }

        ItemAccess cursorAccess = ItemAccess.forPlayerCursor(player, container).oneByOne();
        var cursorFluidHandler = cursorAccess.getCapability(Capabilities.Fluid.ITEM);
        if (cursorFluidHandler == null) {
            return stack;
        }

        try (Transaction tx = Transaction.openRoot()) {
            // First try to fill this tank from the item.
            ResourceStack<FluidResource> moved = ResourceHandlerUtil.moveFirst(
                cursorFluidHandler, this, resource -> isValid(0, resource), getCapacity() - getFluidAmount(), tx);
            if (moved == null) {
                // Otherwise try to drain this tank into the item.
                moved = ResourceHandlerUtil.moveFirst(
                    this, cursorFluidHandler, anyResource -> true, Integer.MAX_VALUE, tx);
                if (moved == null) {
                    return stack;
                }
                tx.commit();
                SoundUtil.playBucketFill(player.level(), player.blockPosition(),
                    moved.resource().toStack(moved.amount()));
            } else {
                tx.commit();
                SoundUtil.playBucketEmpty(player.level(), player.blockPosition(),
                    moved.resource().toStack(moved.amount()));
            }
        }

        return container.player.containerMenu.getCarried();
    }
}