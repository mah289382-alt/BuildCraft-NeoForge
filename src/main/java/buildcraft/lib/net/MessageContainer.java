/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.net;

import io.netty.buffer.ByteBuf;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import buildcraft.lib.BCLibProxy;
import buildcraft.lib.gui.ContainerBC_Neptune;
import buildcraft.lib.misc.MessageUtil;

public class MessageContainer implements IMessage {

    private int windowId;
    private int msgId;
    private PacketBufferBC payload;

    @SuppressWarnings("unused")
    public MessageContainer() {}

    public MessageContainer(int windowId, int msgId, PacketBufferBC payload) {
        this.windowId = windowId;
        this.msgId = msgId;
        this.payload = payload;
    }

    // Packet breakdown:
    // INT - WindowId
    // USHORT - PAYLOAD_SIZE->"size"
    // BYTE[size] - PAYLOAD

    @Override
    public void fromBytes(ByteBuf buf) {
        windowId = buf.readInt();
        msgId = buf.readUnsignedShort();
        int payloadSize = buf.readUnsignedShort();
        ByteBuf read = buf.readBytes(payloadSize);
        payload = new PacketBufferBC(read);
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(windowId);
        buf.writeShort(msgId);
        int length = payload.readableBytes();
        buf.writeShort(length);
        buf.writeBytes(payload, 0, length);
    }

    public static final IMessageHandler<MessageContainer, IMessage> HANDLER = (message, ctx) -> {
        try {
            int id = message.windowId;
            MessageContext context = (MessageContext) ctx;
            Player player = BCLibProxy.getProxy().getPlayerForContext(context);
            if (player != null && player.containerMenu instanceof ContainerBC_Neptune container
                && player.containerMenu.containerId == id) {
                // Porting note: ContainerBC_Neptune#readMessage(int, PacketBufferBC, Side, MessageContext) had
                // its signature changed to (int, PacketBufferBC, boolean isClientSide, @Nullable ServerPlayer
                // sender) - MessageContext itself no longer carries a player reference (see its own class
                // Javadoc), so the sender is read off the same player resolved above; it's only a real
                // ServerPlayer when this code is running server-side (a client receiving its own outgoing
                // packet doesn't have one). It also no longer declares throws IOException, hence the catch
                // below being removed - nothing in this block can throw it any more.
                ServerPlayer sender = player instanceof ServerPlayer serverPlayer ? serverPlayer : null;
                container.readMessage(message.msgId, message.payload, context.side == Side.CLIENT, sender);

                // error checking
                String extra = container.getClass() + ", id = " + container.getIdAllocator().getNameFor(message.msgId);
                MessageUtil.ensureEmpty(message.payload, context.side == Side.CLIENT, extra);
            }
            return null;
        } finally {
            message.payload.release();
        }
    };
}
