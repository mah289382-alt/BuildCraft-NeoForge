/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.lib.net;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import io.netty.buffer.Unpooled;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import net.neoforged.fml.util.thread.EffectiveSide;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import buildcraft.api.IBuildCraftMod;
import buildcraft.api.core.BCDebugging;
import buildcraft.api.core.BCLog;

/**
 * Manages BuildCraft network messages.
 *
 * <p><b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b> {@code SimpleNetworkWrapper} +
 * {@code IMessage}/{@code IMessageHandler} are gone. Rather than rewriting all 15 BC message classes as
 * individual {@code CustomPacketPayload} records, this keeps the 1.12 architecture intact behind a single
 * wrapper payload ({@link BCMessagePayload}, id {@code buildcraftlib:message}) that carries a message-key
 * string plus the message's own {@code toBytes} bytes. On receipt the key is looked up in the registration
 * map (populated by the same {@code registerMessageClass}/{@code setHandler} calls the modules already make),
 * the message is reconstructed via its no-arg constructor + {@code fromBytes}, and the registered
 * {@link IMessageHandler} runs on the main thread ({@code IPayloadContext.enqueueWork}). A non-null reply
 * from the handler is sent back via {@code IPayloadContext.reply}.
 *
 * <p>Keys are class simple-names — stable across sides because both sides register the same classes. The
 * payload is registered {@code playBidirectional} in {@link #onRegisterPayloads}, which BCLib wires to the
 * mod event bus.
 */
public class MessageManager {
    public static final boolean DEBUG = BCDebugging.shouldDebugLog("lib.messages");

    private static final class Entry {
        final Class<? extends IMessage> clazz;
        IMessageHandler<IMessage, IMessage> handler;

        Entry(Class<? extends IMessage> clazz) {
            this.clazz = clazz;
        }
    }

    private static final Map<String, Entry> BY_KEY = new ConcurrentHashMap<>();
    private static final Map<Class<?>, String> KEY_BY_CLASS = new ConcurrentHashMap<>();

    private static String keyOf(Class<?> clazz) {
        return clazz.getSimpleName();
    }

    // -------------------------------------------------------------------------
    // The single wrapper payload
    // -------------------------------------------------------------------------

    /** Wrapper payload: {@code key} identifies the registered {@link IMessage} class, {@code data} is that
     * message's own serialized bytes. */
    public record BCMessagePayload(String key, byte[] data) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<BCMessagePayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("buildcraftlib", "message"));

        public static final StreamCodec<RegistryFriendlyByteBuf, BCMessagePayload> STREAM_CODEC =
            StreamCodec.of(BCMessagePayload::write, BCMessagePayload::read);

        private static void write(RegistryFriendlyByteBuf buf, BCMessagePayload payload) {
            buf.writeUtf(payload.key);
            buf.writeByteArray(payload.data);
        }

        private static BCMessagePayload read(RegistryFriendlyByteBuf buf) {
            String key = buf.readUtf();
            byte[] data = buf.readByteArray();
            return new BCMessagePayload(key, data);
        }

        @Override
        public CustomPacketPayload.Type<BCMessagePayload> type() {
            return TYPE;
        }
    }

    static BCMessagePayload toPayload(IMessage message) {
        String key = KEY_BY_CLASS.get(message.getClass());
        if (key == null) {
            // Auto-register send-only messages that were never explicitly registered.
            key = keyOf(message.getClass());
            BY_KEY.putIfAbsent(key, new Entry(message.getClass()));
            KEY_BY_CLASS.putIfAbsent(message.getClass(), key);
        }
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            message.toBytes(buf);
            byte[] data = new byte[buf.readableBytes()];
            buf.readBytes(data);
            return new BCMessagePayload(key, data);
        } finally {
            buf.release();
        }
    }

    private static void handle(BCMessagePayload payload, IPayloadContext context) {
        Entry entry = BY_KEY.get(payload.key());
        if (entry == null) {
            BCLog.logger.warn("[lib.messages] Received unknown message key " + payload.key());
            return;
        }
        final IMessage message;
        try {
            message = entry.clazz.getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException e) {
            BCLog.logger.warn("[lib.messages] Failed to construct " + entry.clazz, e);
            return;
        }
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.wrappedBuffer(payload.data()));
        try {
            message.fromBytes(buf);
        } finally {
            buf.release();
        }
        if (entry.handler == null) {
            if (DEBUG) {
                BCLog.logger.info("[lib.messages] No handler for " + payload.key() + " - dropped");
            }
            return;
        }
        // Handlers ran on the netty thread in 1.12 but every BC handler immediately hopped to the main
        // thread itself or was thread-safe; running on the main thread here is the modern-safe superset.
        // Wrap in the legacy MessageContext shim - BC handlers cast their context parameter to it.
        MessageContext wrapped = new MessageContext(context);
        context.enqueueWork(() -> {
            IMessage reply = entry.handler.onMessage(message, wrapped);
            if (reply != null) {
                context.reply(toPayload(reply));
            }
        });
    }

    /** Mod-bus event hook - wired from {@code BCLib}'s constructor.
     *
     * <p><b>Porting note:</b> in NeoForge 26 the serverbound handler is given here, but the <i>clientbound</i>
     * handler must be registered separately via {@code RegisterClientPayloadHandlersEvent} (see
     * {@link #onRegisterClientPayloads}) - passing a single handler to {@code playBidirectional} only covers
     * the server side, and startup validation fails with "Some clientbound payloads are missing client-side
     * handlers" if the client half is missing. */
    public static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playBidirectional(BCMessagePayload.TYPE, BCMessagePayload.STREAM_CODEC,
            MessageManager::handle);
    }

    /** Client-side mod-bus event hook - wired from {@code BCLib}'s constructor (client dist only). */
    public static void onRegisterClientPayloads(
        net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent event) {
        event.register(BCMessagePayload.TYPE, MessageManager::handle);
    }

    // -------------------------------------------------------------------------
    // Registration - same API the modules already call
    // -------------------------------------------------------------------------

    /** Registers a message class for sending (no handler - send-only from this side's perspective). */
    public static <I extends IMessage> void registerMessageClass(IBuildCraftMod module, Class<I> clazz) {
        registerMessageClass(module, clazz, null);
    }

    @SuppressWarnings("unchecked")
    public static <I extends IMessage> void registerMessageClass(IBuildCraftMod module, Class<I> messageClass,
        IMessageHandler<I, ?> messageHandler) {
        String key = keyOf(messageClass);
        Entry entry = BY_KEY.computeIfAbsent(key, k -> new Entry(messageClass));
        if (entry.clazz != messageClass) {
            throw new IllegalStateException("Duplicate message key " + key + ": " + entry.clazz + " vs " + messageClass);
        }
        KEY_BY_CLASS.putIfAbsent(messageClass, key);
        if (messageHandler != null) {
            entry.handler = (IMessageHandler<IMessage, IMessage>) messageHandler;
        }
        if (DEBUG) {
            BCLog.logger.info("[lib.messages] Registered " + key + (messageHandler != null ? " (with handler)" : ""));
        }
    }

    /** Sets a handler for an already-registered message class. */
    @SuppressWarnings("unchecked")
    public static <I extends IMessage> void setHandler(Class<I> messageClass, IMessageHandler<I, ?> messageHandler) {
        Entry entry = BY_KEY.get(keyOf(messageClass));
        if (entry == null) {
            registerMessageClass(null, messageClass, messageHandler);
            return;
        }
        entry.handler = (IMessageHandler<IMessage, IMessage>) messageHandler;
    }

    /** Called during post-init in 1.12 to seal registration - nothing left to do now (payload type is
     * registered up-front in {@link #onRegisterPayloads}); kept for source compatibility. */
    public static void fmlPostInit() {
        if (DEBUG) {
            BCLog.logger.info("[lib.messages] fmlPostInit - " + BY_KEY.size() + " message classes registered");
        }
    }

    // -------------------------------------------------------------------------
    // Sending
    // -------------------------------------------------------------------------

    /** Send to all players. */
    public static void sendToAll(IMessage message) {
        PacketDistributor.sendToAllPlayers(toPayload(message));
    }

    /** Send to a specific player. */
    public static void sendTo(IMessage message, ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, toPayload(message));
    }

    /** Send to all players in a dimension. */
    public static void sendToDimension(IMessage message, ResourceKey<Level> dimensionKey) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        ServerLevel level = server.getLevel(dimensionKey);
        if (level == null) return;
        PacketDistributor.sendToPlayersInDimension(level, toPayload(message));
    }

    /** Send to the server (client-side only; no-ops on the dedicated server). */
    public static void sendToServer(IMessage message) {
        if (EffectiveSide.get().isClient()) {
            ClientPacketDistributor.sendToServer(toPayload(message));
        }
    }
}
