package buildcraft.transport.net;

import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.WeakHashMap;

import javax.annotation.Nullable;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;

import buildcraft.lib.net.MessageManager;

/** <b>Porting note:</b> {@code ServerLevel#getPlayerChunkMap()}/{@code PlayerChunkMapEntry}/{@code
 * hasPlayerMatchingInRange} (a callback-based "iterate players watching this chunk" API) don't exist any more -
 * confirmed the real modern equivalent is {@code ChunkMap#getPlayers(ChunkPos, boolean)} (accessed via {@code
 * ServerLevel#getChunkSource().chunkMap}), which returns the watching players directly as a {@code
 * List<ServerPlayer>} - no callback indirection needed at all, a genuine simplification. */
public class PipeItemMessageQueue {

    private static final Map<ServerPlayer, MessageMultiPipeItem> cachedPlayerPackets = new WeakHashMap<>();

    public static void serverTick() {
        for (Entry<ServerPlayer, MessageMultiPipeItem> entry : cachedPlayerPackets.entrySet()) {
            MessageManager.sendTo(entry.getValue(), entry.getKey());
        }
        cachedPlayerPackets.clear();
    }

    public static void appendTravellingItem(Level world, BlockPos pos, int stackId, byte stackCount, boolean toCenter,
        Direction side, @Nullable DyeColor colour, byte timeToDest) {
        ServerLevel server = (ServerLevel) world;
        ChunkPos chunkPos = new ChunkPos(pos.getX() >> 4, pos.getZ() >> 4);
        List<ServerPlayer> players = server.getChunkSource().chunkMap.getPlayers(chunkPos, false);
        for (ServerPlayer player : players) {
            cachedPlayerPackets.computeIfAbsent(player, pl -> new MessageMultiPipeItem()).append(pos, stackId,
                stackCount, toCenter, side, colour, timeToDest);
        }
    }
}
