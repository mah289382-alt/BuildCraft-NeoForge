/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.gui.slot;

/** Implemented by {@link net.minecraft.world.inventory.Slot} subclasses that support being toggled
 * active/inactive after construction (hidden/disabled, rather than interactable).
 * <p>
 * <b>Porting note:</b> {@code Slot.x}/{@code Slot.y} became {@code public final} in 1.21, so the 1.12 trick of
 * "hiding" a slot by moving it off-screen ({@code slot.xPos = 9999}) no longer works. {@link
 * net.minecraft.world.inventory.Slot#isActive()} (which the screen/container code already consults to skip
 * rendering and interaction) is the correct modern replacement - this interface just exposes a setter for it. */
public interface IActivatableSlot {
    void setActive(boolean active);
}
