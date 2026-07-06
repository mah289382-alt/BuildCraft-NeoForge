/*
 * Copyright (c) 2016 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */
package buildcraft.lib.net;

import javax.annotation.Nullable;

/**
 * BC-internal replacement for the removed
 * {@code net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler}.
 *
 * <p><b>Porting note:</b> see {@link IMessage} for the full migration story.
 * When the network system is ported to NeoForge {@code CustomPacketPayload} / {@code IPayloadHandler},
 * remove this shim.
 */
@FunctionalInterface
public interface IMessageHandler<I extends IMessage, O extends IMessage> {
    @Nullable
    O onMessage(I message, Object context);
}
