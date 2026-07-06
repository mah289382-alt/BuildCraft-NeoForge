# Commands & Chunk Loading — Porting Notes

## Files covered
- `buildcraft/lib/command/CommandBuildCraft.java`
- `buildcraft/lib/command/CommandVersion.java`
- `buildcraft/lib/command/CommandChangelog.java`
- `buildcraft/lib/command/CommandReloadRegistries.java`
- `buildcraft/lib/chunkload/IChunkLoadingTile.java`
- `buildcraft/lib/chunkload/ChunkLoaderManager.java`
- `buildcraft/lib/misc/ExpressionCompat.java`

---

## Commands — Brigadier rewrite

Minecraft 1.13 introduced the Brigadier command framework. Old Forge command APIs
(`ICommand`, `CommandBase`, `CommandTreeBase`, `ICommandSender`, `FMLServerStartingEvent`)
are all gone.

### Old vs New

| Old | New |
|-----|-----|
| `extends CommandBase` / `CommandTreeBase` | Static `register()` method returning `LiteralArgumentBuilder<CommandSourceStack>` |
| `ICommandSender sender` | `CommandSourceStack source` (from `CommandContext`) |
| `MinecraftServer server` parameter | `source.getServer()` |
| `event.registerServerCommand(cmd)` in `FMLServerStartingEvent` | `dispatcher.register(...)` in `RegisterCommandsEvent` |
| `sender.sendMessage(component)` | `source.sendSuccess(() -> component, false)` |
| `getRequiredPermissionLevel()` override | `.requires(src -> src.hasPermission(level))` |
| `TextComponentTranslation("key", args)` | `Component.translatable("key", args)` |
| `TextComponentString("text")` | `Component.literal("text")` |
| `new Style().setColor(TextFormatting.RED)` | `Component.withStyle(ChatFormatting.RED)` |
| Sub-command: implement `ICommand` | Sub-command: static `register()` returning `LiteralArgumentBuilder` |

### Registration wiring

Register in `BCLib` (or equivalent):
```java
@SubscribeEvent
static void onRegisterCommands(RegisterCommandsEvent event) {
    event.getDispatcher().register(CommandBuildCraft.register());
}
```
Subscribe via `NeoForge.EVENT_BUS.addListener(...)` or `@Mod.EventBusSubscriber`.

### `ForgeVersion.getResult()` removal

NeoForge removed the public update-check API (`ForgeVersion`).
`CommandVersion` now shows only the installed BC version; the update check status is stubbed out.
A custom update checker using HTTP could be added later if desired.

---

## Chunk Loading — TicketController system

### Old API (Forge 1.12.2)

```java
ForgeChunkManager.Ticket ticket = ForgeChunkManager.requestTicket(BCLib.INSTANCE, world, Type.NORMAL);
ForgeChunkManager.forceChunk(ticket, chunkPos);
ForgeChunkManager.unforceChunk(ticket, chunkPos);
ForgeChunkManager.releaseTicket(ticket);
ForgeChunkManager.setForcedChunkLoadingCallback(BCLib.INSTANCE, ChunkLoaderManager::rebindTickets);
```

### New API (NeoForge 1.21+)

```java
// 1. Create a TicketController (register via RegisterTicketControllersEvent on mod bus)
TicketController controller = new TicketController(
    Identifier.fromNamespaceAndPath("buildcraftlib", "chunkload"),
    (level, ticketHelper) -> { /* validation callback */ }
);

// 2. Force/unforce chunks
controller.forceChunk(serverLevel, ownerBlockPos, chunkX, chunkZ, /*add=*/true, /*forceNaturalSpawning=*/false);
controller.forceChunk(serverLevel, ownerBlockPos, chunkX, chunkZ, /*add=*/false, false);
```

### Key differences

| Old | New |
|-----|-----|
| Per-tile `Ticket` objects stored in map | Per-controller ticket system (owner=`BlockPos`) |
| `ticket.getModData().setTag("location", ...)` to persist | Persistence handled automatically by NeoForge |
| `rebindTickets(tickets, world)` callback | `LoadingValidationCallback` on `TicketController` |
| Ticket has max-chunk limit (`maximumChunksPerTicket` config) | No explicit limit in new API |
| `ForgeChunkManager.getConfig()` / `syncConfigDefaults()` | Gone |
| `world.getTileEntity(pos)` | `level.getBlockEntity(pos)` |
| `tile.getWorld()` | `tile.getLevel()` |
| `tile.getPos()` | `tile.getBlockPos()` |
| `EnumFacing.HORIZONTALS` | `Direction.Plane.HORIZONTAL` |
| `pos.offset(face)` | `pos.relative(face)` |

### Wiring in BCLib mod constructor

```java
// In BCLib (or @EventBusSubscriber class):
modBus.addListener(ChunkLoaderManager::onRegisterTicketControllers);
```

---

## ExpressionCompat

| Old | New |
|-----|-----|
| `net.minecraft.item.EnumDyeColor` | `net.minecraft.world.item.DyeColor` |
| `net.minecraft.util.EnumFacing` | `net.minecraft.core.Direction` |
| `net.minecraft.util.EnumFacing.Axis` | `net.minecraft.core.Direction.Axis` |
| `EnumFacing::getName` | `Direction::getName` (same method name) |
| `EnumDyeColor::getName` | `DyeColor::getName` (same method name) |
| `Axis.X` (same) | `Axis.X` (same) |
