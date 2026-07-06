/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.gui;

import javax.annotation.Nullable;

import net.minecraft.server.level.ServerPlayer;


import buildcraft.lib.net.IPayloadWriter;
import buildcraft.lib.net.PacketBufferBC;

/** Defines some sort of separate element that exists on both the server and client. Doesn't draw directly.
 * <p>
 * <b>Porting note:</b> dispatch used to go through {@code IPayloadReceiver#receivePayload(MessageContext,
 * PacketBufferBC)} (a single entry point shared with tiles), forwarding to
 * {@code handleWidgetDataServer}/{@code handleWidgetDataClient} based on {@code ctx.side}. {@link
 * ContainerBC_Neptune#readMessage} already knows which side it's running on and who the sender is (it's only
 * ever non-null on the server) by the time it reaches a widget, so it now calls these two methods directly
 * with already-unwrapped arguments instead of routing through a shared {@code MessageContext}-based interface
 * - there's no other caller that needs widgets to implement {@code IPayloadReceiver}. */
public abstract class Widget_Neptune<C extends ContainerBC_Neptune> {
    public final C container;

    public Widget_Neptune(C container) {
        this.container = container;
    }

    public boolean isRemote() {
        return container.player.level().isClientSide();
    }

    // Net updating

    protected final void sendWidgetData(IPayloadWriter writer) {
        container.sendWidgetData(this, writer);
    }

    /** @param sender the player that sent this update - only called on the logical server, where the caller's
     *                sender is always non-null, but kept {@code @Nullable} since it shares
     *                {@link ContainerBC_Neptune#readMessage}'s parameter type, which also covers the client
     *                branch (where it would be null). */
    public void handleWidgetDataServer(@Nullable ServerPlayer sender, PacketBufferBC buffer) {}


    public void handleWidgetDataClient(PacketBufferBC buffer) {}
}
