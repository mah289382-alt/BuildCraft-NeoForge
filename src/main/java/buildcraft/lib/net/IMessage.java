/*
 * Copyright (c) 2016 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */
package buildcraft.lib.net;

import io.netty.buffer.ByteBuf;

/**
 * BC-internal replacement for the removed {@code net.minecraftforge.fml.common.network.simpleimpl.IMessage}.
 *
 * <p><b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b>
 * {@code net.minecraftforge.fml.common.network.simpleimpl.IMessage} and
 * {@code SimpleNetworkWrapper} are gone from NeoForge. The new system uses:
 * <ul>
 *   <li>{@code CustomPacketPayload} — each message type is a record/class implementing this interface,
 *       with a {@code TYPE} field of type {@code CustomPacketPayload.Type<T>} and a
 *       {@code StreamCodec<? super FriendlyByteBuf, T>} codec.</li>
 *   <li>{@code RegisterPayloadsEvent} — one-time registration of all payload types.</li>
 *   <li>{@code PacketDistributor} — for sending packets (replaces {@code SimpleNetworkWrapper.sendTo} etc.).</li>
 * </ul>
 *
 * <p>This interface is a <b>temporary shim</b> so that existing BC message classes ({@link MessageMarker},
 * {@link MessageUpdateTile}, etc.) can still compile while the full network port is pending.
 * When the network system is ported, each BC message class should be converted to implement
 * {@code CustomPacketPayload} instead.
 *
 * <p>TODO: remove this shim when each message class is ported to {@code CustomPacketPayload}.
 */
public interface IMessage {
    /** Deserialize from buffer (server→client or client→server). */
    void fromBytes(ByteBuf buf);

    /** Serialize to buffer. */
    void toBytes(ByteBuf buf);
}
