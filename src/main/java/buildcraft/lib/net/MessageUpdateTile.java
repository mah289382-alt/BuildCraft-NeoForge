/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.net;

import java.io.IOException;

import io.netty.buffer.ByteBuf;

import net.minecraft.world.entity.player.Player;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.BlockPos;

import buildcraft.api.core.BCLog;

import buildcraft.lib.BCLibProxy;
import buildcraft.lib.misc.MessageUtil;

public class MessageUpdateTile implements IMessage {
    private BlockPos pos;
    private PacketBufferBC payload;

    @SuppressWarnings("unused")
    public MessageUpdateTile() {}

    public MessageUpdateTile(BlockPos pos, PacketBufferBC payload) {
        this.pos = pos;
        this.payload = payload;
        if (getPayloadSize() > 1 << 24) {
            throw new IllegalStateException("Can't write out " + getPayloadSize() + "bytes!");
        }
    }

    public int getPayloadSize() {
        return payload == null ? 0 : payload.readableBytes();
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.pos = MessageUtil.readBlockPos(new FriendlyByteBuf(buf));
        int size = buf.readUnsignedMedium();
        payload = new PacketBufferBC(buf.readBytes(size));
    }

    @Override
    public void toBytes(ByteBuf buf) {
        MessageUtil.writeBlockPos(new FriendlyByteBuf(buf), pos);
        int length = payload.readableBytes();
        buf.writeMedium(length);
        buf.writeBytes(payload, 0, length);
    }

    // Level implements AutoCloseable purely as a server-internal lifecycle detail (closed on unload) - calling
    // code reading player.level() should never close it itself, so the "resource not used in try-with-resources"
    // inspection is a false positive here, same as elsewhere in this port (e.g. Tank#transferStackToTank).
    @SuppressWarnings("resource")
    public static final IMessageHandler<MessageUpdateTile, IMessage> HANDLER = (message, ctx) -> {
        try {
            Player player = BCLibProxy.getProxy().getPlayerForContext(ctx);
            if (player == null) {
                return null;
            }
            BlockEntity tile = player.level().getBlockEntity(message.pos);
            if (tile instanceof IPayloadReceiver) {
                return ((IPayloadReceiver) tile).receivePayload((MessageContext) ctx, message.payload);
            } else {
                BCLog.logger.warn("Dropped message for player {} for tile at {} (found {})", player.getName(),
                    message.pos, tile);
            }
            return null;
        } catch (IOException io) {
            throw new RuntimeException(io);
        } finally {
            message.payload.release();
        }
    };
}
