/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.gui.slot;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;

/** <b>Porting note:</b> {@code Slot.x}/{@code Slot.y} are {@code public final} in 1.21, so this can no longer hide
 * itself by moving off-screen ({@code xPos = 9999}) like the 1.12 version did - {@link Slot#isActive()} (which the
 * container screen already consults to skip rendering/interaction for inactive slots) is the correct modern
 * replacement. */
public class SlotHidden extends Slot implements IActivatableSlot {

    private boolean active = true;

    public SlotHidden(Container inv, int index, int x, int y) {
        super(inv, index, x, y);
    }

    @Override
    public boolean isActive() {
        return active;
    }

    @Override
    public void setActive(boolean active) {
        this.active = active;
    }

    public void show() {
        setActive(true);
    }

    public void hide() {
        setActive(false);
    }
}
