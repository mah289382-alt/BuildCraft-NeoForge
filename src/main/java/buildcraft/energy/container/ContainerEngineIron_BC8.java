/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.energy.container;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import buildcraft.lib.gui.ContainerBCTile;
import buildcraft.lib.gui.widget.WidgetFluidTank;

import buildcraft.energy.tile.TileEngineIron_BC8;

public class ContainerEngineIron_BC8 extends ContainerBCTile<TileEngineIron_BC8> {
    public final WidgetFluidTank widgetTankFuel;
    public final WidgetFluidTank widgetTankCoolant;
    public final WidgetFluidTank widgetTankResidue;

    public ContainerEngineIron_BC8(int windowId, Player player, TileEngineIron_BC8 engine) {
        super(windowId, player, engine);

        addFullPlayerInventory(95);

        widgetTankFuel = addWidget(new WidgetFluidTank(this, engine.tankFuel));
        widgetTankCoolant = addWidget(new WidgetFluidTank(this, engine.tankCoolant));
        widgetTankResidue = addWidget(new WidgetFluidTank(this, engine.tankResidue));
    }

    /** <b>Porting note:</b> {@code Container#transferStackInSlot(Player, int)} (1.12.2) was renamed to {@code
     * AbstractContainerMenu#quickMoveStack(Player, int)}. {@code Player#world} -&gt; {@code Player#level()}.
     * {@code Container#inventorySlots} -&gt; {@code AbstractContainerMenu#slots}. {@code Slot#getStack()}/{@code
     * putStack(ItemStack)} -&gt; {@code Slot#getItem()}/{@code set(ItemStack)}. {@code
     * ItemStack.areItemStacksEqual(a, b)} -&gt; {@code ItemStack.matches(a, b)} (full equality - type, count, and
     * data components). {@code detectAndSendChanges()} -&gt; {@code broadcastChanges()} (renamed, same fix
     * already made on {@code ContainerBCTile} itself).
     * <p>
     * {@code net.minecraft.world.inventory} is {@code @NullMarked} (JSpecify) upstream, but this codebase
     * doesn't use JSpecify annotations elsewhere - adopting it project-wide is out of scope for this port, so
     * the resulting "override doesn't repeat the @NullMarked contract" nag is suppressed here rather than mixing
     * annotation systems for just this one class (same choice already made for {@code ContainerBC_Neptune}).
     * {@code Level} implements {@code AutoCloseable} now (closed by the server on unload), but that's purely an
     * internal lifecycle detail - calling code reading {@code player.level()} should never try to close it
     * itself, so the "resource not used in try-with-resources" inspection is a false positive too (same as
     * elsewhere in this port, e.g. {@code Tank#transferStackToTank}). */
    @SuppressWarnings({"NullableProblems", "resource"})
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        // The only slots are player slots -- try to interact with all the tanks

        if (!player.level().isClientSide()) {
            Slot slot = slots.get(index);
            ItemStack stack = slot.getItem();
            ItemStack original = stack.copy();
            stack = tile.tankFuel.transferStackToTank(this, stack);
            if (!ItemStack.matches(stack, original)) {
                slot.set(stack);
                broadcastChanges();
                return ItemStack.EMPTY;
            }
            stack = tile.tankCoolant.transferStackToTank(this, stack);
            if (!ItemStack.matches(stack, original)) {
                slot.set(stack);
                broadcastChanges();
                return ItemStack.EMPTY;
            }
            stack = tile.tankResidue.transferStackToTank(this, stack);
            if (!ItemStack.matches(stack, original)) {
                slot.set(stack);
                broadcastChanges();
                return ItemStack.EMPTY;
            }
        }

        return super.quickMoveStack(player, index);
    }
}
