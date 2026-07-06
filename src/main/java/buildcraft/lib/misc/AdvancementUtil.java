package buildcraft.lib.misc;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import net.neoforged.neoforge.server.ServerLifecycleHooks;

import buildcraft.api.core.BCLog;

public class AdvancementUtil {
    private static final Set<Identifier> UNKNOWN_ADVANCEMENTS = new HashSet<>();

    /** All BC advancement JSONs were merged into the single {@code buildcraft} datapack namespace during the
     * port (the per-module {@code buildcraftbuilders:}/{@code buildcraftcore:}/... namespaces no longer exist
     * as data), but the code-side trigger constants still use the 1.12 module ids - remap them here rather
     * than editing ~20 call sites. */
    private static Identifier remap(Identifier advancementName) {
        String ns = advancementName.getNamespace();
        if (ns.startsWith("buildcraft") && !"buildcraft".equals(ns)) {
            return Identifier.fromNamespaceAndPath("buildcraft", advancementName.getPath());
        }
        return advancementName;
    }

    public static void unlockAdvancement(Player player, Identifier advancementName) {
        advancementName = remap(advancementName);
        if (player instanceof ServerPlayer serverPlayer) {
            // Porting note: ServerPlayer#server is a private field now (no public getter) - read the current
            // server through ServerLifecycleHooks instead, matching the other overload below.
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server == null) return;
            AdvancementHolder holder = server.getAdvancements().get(advancementName);
            if (holder != null) {
                PlayerAdvancements tracker = serverPlayer.getAdvancements();
                tracker.award(holder, "code_trigger");
            } else if (UNKNOWN_ADVANCEMENTS.add(advancementName)) {
                BCLog.logger.warn("[lib.advancement] Attempted to trigger undefined advancement: {}", advancementName);
            }
        }
    }

    public static boolean unlockAdvancement(UUID playerId, Identifier advancementName) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return false;
        ServerPlayer player = server.getPlayerList().getPlayer(playerId);
        if (player != null) {
            unlockAdvancement(player, advancementName);
            return true;
        }
        return false;
    }
}
