/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.misc;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

import com.mojang.authlib.GameProfile;

import io.netty.buffer.ByteBuf;
import io.netty.util.internal.StringUtil;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.Vec3;

import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

import buildcraft.api.core.BCLog;

import buildcraft.lib.BCLibProxy;
import buildcraft.lib.misc.data.DelayedList;
import buildcraft.lib.net.IMessage;
import buildcraft.lib.net.MessageManager;
import buildcraft.lib.net.PacketBufferBC;

/** <b>Porting note:</b> {@code Level} -> {@code Level}, {@code ServerLevel} -> {@code ServerLevel},
 * {@code Player}/{@code ServerPlayer} -> {@code Player}/{@code ServerPlayer}, {@code Vec3} -> {@code Vec3},
 * {@code BlockPos} -> {@code net.minecraft.core.BlockPos}, {@code BlockState}/{@code Property} ->
 * {@code BlockState}/{@code Property}, {@code Block.REGISTRY.getIDForObject}/{@code getObjectById} ->
 * {@code BuiltInRegistries.BLOCK.getId}/{@code byId}. {@code FriendlyByteBuf#writeUniqueId}/{@code readUniqueId} ->
 * {@code writeUUID}/{@code readUUID}. {@code net.minecraftforge.fml.common.network.simpleimpl.IMessage} ->
 * {@code buildcraft.lib.net.IMessage}.
 *
 * <p><b>Porting note:</b> {@link #sendToAllWatching(Level, BlockPos, IMessage)} previously used
 * {@code ServerLevel#getPlayerChunkMap()} / {@code PlayerChunkMapEntry#hasPlayerMatchingInRange}, both of which were
 * removed. It is now implemented using {@code ServerLevel#getChunkSource()#chunkMap#getPlayers(ChunkPos, boolean)}.
 *
 * <p><b>Porting note:</b> {@link #writeBlockState(FriendlyByteBuf, BlockState)}/{@link #readBlockState(FriendlyByteBuf)}
 * previously used the 1.12.2 metadata system ({@code getMetaFromState}/{@code getStateFromMeta}), which no longer
 * exists. They are now implemented by writing the block's registry id followed by every property name/value pair. */
public class MessageUtil {
    private static final DelayedList<Runnable> DELAYED_SERVER_TASKS = DelayedList.createConcurrent();
    private static final DelayedList<Runnable> DELAYED_CLIENT_TASKS = DelayedList.createConcurrent();

    public static void doDelayedServer(Runnable task) {
        doDelayedServer(1, task);
    }

    public static void doDelayedServer(int delay, Runnable task) {
        DELAYED_SERVER_TASKS.add(delay, task);
    }

    public static void doDelayedClient(Runnable task) {
        doDelayedClient(1, task);
    }

    public static void doDelayedClient(int delay, Runnable task) {
        DELAYED_CLIENT_TASKS.add(delay, task);
    }

    public static void postServerTick() {
        for (Runnable runnable : DELAYED_SERVER_TASKS.advance()) {
            runnable.run();
        }
    }

    public static void postClientTick() {
        for (Runnable runnable : DELAYED_CLIENT_TASKS.advance()) {
            runnable.run();
        }
    }

    public static void sendToAllWatching(Level worldObj, BlockPos pos, IMessage message) {
        if (worldObj instanceof ServerLevel) {
            ServerLevel server = (ServerLevel) worldObj;
            for (ServerPlayer player : server.getChunkSource().chunkMap.getPlayers(ChunkPos.containing(pos), false)) {
                MessageManager.sendTo(message, player);
            }
        }
    }

    public static void sendToPlayers(Iterable<Player> players, IMessage message) {
        for (Player player : players) {
            if (player instanceof ServerPlayer) {
                MessageManager.sendTo(message, (ServerPlayer) player);
            }
        }
    }

    public static void writeBooleanArray(FriendlyByteBuf buf, boolean[] bool) {
        PacketBufferBC bufBc = PacketBufferBC.asPacketBufferBc(buf);
        for (boolean b : bool) {
            bufBc.writeBoolean(b);
        }
    }

    public static boolean[] readBooleanArray(FriendlyByteBuf buf, int length) {
        boolean[] total = new boolean[length];
        readBooleanArray(buf, total);
        return total;
    }

    public static void readBooleanArray(FriendlyByteBuf buf, boolean[] into) {
        PacketBufferBC bufBc = PacketBufferBC.asPacketBufferBc(buf);
        for (int i = 0; i < into.length; i++) {
            into[i] = bufBc.readBoolean();
        }
    }

    public static void writeBlockPosArray(FriendlyByteBuf buffer, BlockPos[] arr) {
        boolean[] existsArray = new boolean[arr.length];
        for (int i = 0; i < arr.length; i++) {
            existsArray[i] = arr[i] != null;
        }
        writeBooleanArray(buffer, existsArray);
        for (BlockPos pos : arr) {
            if (pos != null) {
                MessageUtil.writeBlockPos(buffer, pos);
            }
        }
    }

    public static BlockPos[] readBlockPosArray(FriendlyByteBuf buffer, int length) {
        BlockPos[] arr = new BlockPos[length];
        boolean[] existsArray = readBooleanArray(buffer, length);
        for (int i = 0; i < length; i++) {
            if (existsArray[i]) {
                arr[i] = MessageUtil.readBlockPos(buffer);
            }
        }
        return arr;
    }

    public static void writeBlockPos(FriendlyByteBuf buffer, BlockPos pos) {
        buffer.writeVarInt(pos.getX());
        buffer.writeVarInt(pos.getY());
        buffer.writeVarInt(pos.getZ());
    }

    public static BlockPos readBlockPos(FriendlyByteBuf buffer) {
        return new BlockPos(buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt());
    }

    public static void writeVec3d(FriendlyByteBuf buffer, Vec3 vec) {
        buffer.writeDouble(vec.x);
        buffer.writeDouble(vec.y);
        buffer.writeDouble(vec.z);
    }

    public static Vec3 readVec3d(FriendlyByteBuf buffer) {
        return new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
    }

    public static void writeGameProfile(FriendlyByteBuf buffer, GameProfile profile) {
        if (profile != null && profile.id() != null && profile.name() != null && !profile.name().isEmpty()) {
            buffer.writeBoolean(true);
            buffer.writeUUID(profile.id());
            buffer.writeUtf(profile.name());
        } else {
            buffer.writeBoolean(false);
        }
    }

    public static GameProfile readGameProfile(FriendlyByteBuf buffer) {
        if (buffer.readBoolean()) {
            UUID uuid = buffer.readUUID();
            String name = buffer.readUtf(256);
            if (!name.isEmpty()) {
                return new GameProfile(uuid, name);
            }
        }
        return null;
    }

    /** Writes a block state by writing the block's registry id followed by every property name/value pair. Not
     * suitable for full states with complex (non-string-representable) property values. */
    public static void writeBlockState(FriendlyByteBuf buf, BlockState state) {
        Block block = state.getBlock();
        buf.writeVarInt(BuiltInRegistries.BLOCK.getId(block));
        java.util.List<Property.Value<?>> properties = state.getValues().collect(java.util.stream.Collectors.toList());
        buf.writeByte(properties.size());
        for (Property.Value<?> propValue : properties) {
            buf.writeUtf(propValue.property().getName());
            buf.writeUtf(propertyWriteHelper(propValue));
        }
    }

    private static <T extends Comparable<T>> String propertyWriteHelper(Property.Value<T> propValue) {
        return propValue.property().getName(propValue.value());
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    public static BlockState readBlockState(FriendlyByteBuf buf) {
        int id = buf.readVarInt();
        BlockState state = BuiltInRegistries.BLOCK.byId(id).defaultBlockState();
        int count = buf.readUnsignedByte();
        for (int p = 0; p < count; p++) {
            String name = buf.readUtf(256);
            String value = buf.readUtf(256);
            Property prop = state.getBlock().getStateDefinition().getProperty(name);
            if (prop != null) {
                state = propertyReadHelper(state, value, prop);
            }
        }
        return state;
    }

    private static <T extends Comparable<T>> BlockState propertyReadHelper(BlockState state, String value,
        Property<T> prop) {
        return prop.getValue(value).map(v -> state.setValue(prop, v)).orElse(state);
    }

    /** {@link PacketBufferBC#writeEnumValue(Enum)} can only write *actual* enum values - so not null. This method allows
     * for writing an enum value, or null. */
    public static void writeEnumOrNull(ByteBuf buffer, Enum<?> value) {
        PacketBufferBC buf = PacketBufferBC.asPacketBufferBc(buffer);
        if (value == null) {
            buf.writeBoolean(false);
        } else {
            buf.writeBoolean(true);
            buf.writeEnumValue(value);
        }
    }

    /** {@link PacketBufferBC#readEnumValue(Class)} can only read *actual* enum values - so not null. This method allows
     * for reading an enum value, or null. */
    public static <E extends Enum<E>> E readEnumOrNull(ByteBuf buffer, Class<E> clazz) {
        PacketBufferBC buf = PacketBufferBC.asPacketBufferBc(buffer);
        if (buf.readBoolean()) {
            return buf.readEnumValue(clazz);
        } else {
            return null;
        }
    }

    public static <E extends Enum<E>> void writeEnumSet(ByteBuf buffer, Set<E> set, Class<E> clazz) {
        PacketBufferBC buf = PacketBufferBC.asPacketBufferBc(buffer);
        E[] constants = clazz.getEnumConstants();
        if (constants == null) throw new IllegalArgumentException("Not an enum type " + clazz);
        for (E e : constants) {
            buf.writeBoolean(set.contains(e));
        }
    }

    public static <E extends Enum<E>> EnumSet<E> readEnumSet(ByteBuf buffer, Class<E> clazz) {
        PacketBufferBC buf = PacketBufferBC.asPacketBufferBc(buffer);
        E[] constants = clazz.getEnumConstants();
        if (constants == null) throw new IllegalArgumentException("Not an enum type " + clazz);
        EnumSet<E> set = EnumSet.noneOf(clazz);
        for (E e : constants) {
            if (buf.readBoolean()) {
                set.add(e);
            }
        }
        return set;
    }

    public static void sendReturnMessage(MessageContext context, IMessage reply) {
        Player player = BCLibProxy.getProxy().getPlayerForContext(context);
        if (player instanceof ServerPlayer) {
            ServerPlayer playerMP = (ServerPlayer) player;
            MessageManager.sendTo(reply, playerMP);
        } else if (player != null) {
            MessageManager.sendToServer(reply);
        }
    }

    public static FriendlyByteBuf asPacketBuffer(ByteBuf buf) {
        if (buf instanceof FriendlyByteBuf) {
            return (FriendlyByteBuf) buf;
        }
        return new FriendlyByteBuf(buf);
    }

    /** Checks to make sure that this buffer has been *completely* read (so that there are no readable bytes left
     * over */
    public static void ensureEmpty(ByteBuf buf, boolean throwError, String extra) {
        int readableBytes = buf.readableBytes();
        int rb = readableBytes;

        if (buf instanceof PacketBufferBC) {
            // TODO: Find a way of checking if the partial bits have been fully read!
        }

        if (readableBytes > 0) {
            int ri = buf.readerIndex();
            // Get a (small) bit of the data
            byte[] selection = new byte[buf.writerIndex()];
            buf.getBytes(0, selection);
            StringBuilder sb = new StringBuilder("\n");

            for (int i = 0; true; i++) {
                int from = i * 20;
                int to = Math.min(from + 20, selection.length);
                if (from >= to) break;
                byte[] part = Arrays.copyOfRange(selection, from, to);
                for (int j = 0; j < part.length; j++) {
                    byte b = part[j];
                    sb.append(StringUtil.byteToHexStringPadded(b));
                    if (from + j + 1 == ri) {
                        sb.append('#');
                    } else {
                        sb.append(' ');
                    }
                }
                int leftOver = from - to + 20;
                for (int j = 0; j < leftOver; j++) {
                    sb.append("   ");
                }

                sb.append("| ");
                for (byte b : part) {
                    char c = (char) b;
                    if (c < 32 || c > 127) {
                        c = ' ';
                    }
                    sb.append(c);
                }
                sb.append('\n');
            }
            sb.append("-- " + rb);

            IllegalStateException ex = new IllegalStateException("Did not fully read the data! [" + extra + "]" + sb);
            if (throwError) {
                throw ex;
            } else {
                BCLog.logger.warn(ex);
            }
            buf.clear();
        }
    }
}
