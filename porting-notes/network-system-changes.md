# Network System — Porting Notes

## Files covered
- `buildcraft/lib/net/IMessage.java` (new — BC-internal shim)
- `buildcraft/lib/net/IMessageHandler.java` (new — BC-internal shim)
- `buildcraft/lib/net/MessageManager.java`

---

## Overview

The entire Forge networking stack was replaced in NeoForge. Everything below is
**completely removed**:

| Old (Forge 1.12.2) | Status |
|--------------------|--------|
| `net.minecraftforge.fml.common.network.simpleimpl.IMessage` | Gone |
| `net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler` | Gone |
| `net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper` | Gone |
| `net.minecraftforge.fml.common.network.NetworkRegistry` | Gone |
| `NetworkRegistry.INSTANCE.newSimpleChannel(modId)` | Gone |
| `FMLCommonHandler.instance().getSide()` | Gone |
| `context.getServerHandler().player` (IMessageHandler context) | Gone |

---

## New NeoForge API

### 1. Packet definition

Each packet type is now a class/record implementing `CustomPacketPayload`:

```java
public record MyPacket(int value) implements CustomPacketPayload {
    public static final Type<MyPacket> TYPE =
        new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("buildcraftlib", "my_packet"));
    public static final StreamCodec<FriendlyByteBuf, MyPacket> STREAM_CODEC =
        StreamCodec.composite(ByteBufCodecs.INT, MyPacket::value, MyPacket::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
```

### 2. Registration

Register during `RegisterPayloadsEvent` (mod event bus):

```java
@SubscribeEvent
static void onRegisterPayloads(RegisterPayloadsEvent event) {
    // .play() = normal game channels; .configuration() for config phase
    event.registrar().play(MyPacket.TYPE, MyPacket.STREAM_CODEC, handler -> handler
        .client((payload, ctx) -> ctx.enqueueWork(() -> handleOnClient(payload)))
        .server((payload, ctx) -> ctx.enqueueWork(() -> handleOnServer(payload, ctx.player())))
    );
}
```

### 3. Sending

```java
// Server → specific player
PacketDistributor.sendToPlayer(serverPlayer, new MyPacket(42));

// Server → all players
PacketDistributor.sendToAllPlayers(new MyPacket(42));

// Server → all players in dimension
PacketDistributor.sendToPlayersInDimension(serverLevel, new MyPacket(42));

// Client → server
PacketDistributor.sendToServer(new MyPacket(42));
```

---

## Current State (Stubs)

### `IMessage` / `IMessageHandler`

BC-internal shim interfaces created in `buildcraft.lib.net` so that all existing message classes
(`MessageMarker`, `MessageUpdateTile`, etc.) can still compile while the full port is pending.
These shims must be **removed** when each message class is converted to `CustomPacketPayload`.

### `MessageManager`

All public methods are no-ops/stubs:

| Method | Status |
|--------|--------|
| `registerMessageClass(module, class)` | No-op |
| `registerMessageClass(module, class, handler)` | No-op |
| `setHandler(class, handler)` | No-op |
| `fmlPostInit()` | No-op + debug log |
| `sendToAll(IMessage)` | No-op |
| `sendTo(IMessage, ServerPlayer)` | No-op |
| `sendToDimension(IMessage, ResourceKey<Level>)` | No-op |
| `sendToServer(IMessage)` | No-op |

Note: `sendToDimension` signature changed from `(IMessage, int)` to `(IMessage, ResourceKey<Level>)`.
All callers in `MarkerSubCache` were already updated.

---

## Migration TODO

For each BC message class (`MessageMarker`, `MessageUpdateTile`, `MessageDebugRequest`,
`MessageDebugResponse`, `MessageContainer`):

1. Convert to a record/class implementing `CustomPacketPayload`
2. Add `TYPE` constant and `STREAM_CODEC`
3. Replace `fromBytes`/`toBytes` with the `StreamCodec`
4. Register in `RegisterPayloadsEvent`
5. Replace `MessageManager.sendTo/sendToServer/etc.` calls with `PacketDistributor.*`
6. Replace handler logic with `IPayloadHandler` lambdas (use `ctx.enqueueWork` for thread safety)
7. Once all message classes are ported, delete `IMessage.java`, `IMessageHandler.java`, and `MessageManager.java`
