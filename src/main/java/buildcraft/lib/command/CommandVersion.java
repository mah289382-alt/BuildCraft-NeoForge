package buildcraft.lib.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

import buildcraft.api.core.BCLog;

import buildcraft.lib.BCLib;

/**
 * {@code /buildcraft version} — shows the installed BuildCraft version.
 *
 * <p><b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b>
 * <ul>
 *   <li>{@code CommandBase} / {@code ICommandSender} / {@code MinecraftServer} params gone → Brigadier
 *       {@code CommandSourceStack}.</li>
 *   <li>{@code ForgeVersion.getResult()} (update check API) removed from NeoForge — update check is
 *       now handled internally by NeoForge's update checker; no public API to query. Stubbed out.</li>
 *   <li>{@code TextComponentTranslation} → {@code Component.translatable()}.</li>
 *   <li>{@code Style.setColor(ChatFormatting)} → {@code Component.withStyle(ChatFormatting)}.</li>
 *   <li>{@code sender.sendMessage(component)} → {@code source.sendSuccess(() -> component, false)}.</li>
 *   <li>{@code src.hasPermission(int)} is gone - {@code Commands.hasPermission(Commands.LEVEL_ALL)} (matching
 *       vanilla's own commands) is the modern equivalent of the old level 0.</li>
 * </ul>
 */
public class CommandVersion {

    public static LiteralArgumentBuilder<CommandSourceStack> register() {
        return Commands.literal("version")
            .requires(Commands.hasPermission(Commands.LEVEL_ALL)) // everyone can run /buildcraft version
            .executes(CommandVersion::execute);
    }

    private static int execute(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();

        String currentVersion = BCLib.VERSION;
        ChatFormatting colour;
        if (currentVersion.startsWith("$")) {
            currentVersion = "?.??.??";
            colour = ChatFormatting.GRAY;
        } else {
            colour = ChatFormatting.GREEN;
        }

        BCLog.logger.info("[lib.command.version] BuildCraft version = " + BCLib.VERSION);

        Component versionMsg = Component.translatable("command.buildcraft.version",
            currentVersion, BCLib.MC_VERSION, "unknown")
            .withStyle(colour);
        source.sendSuccess(() -> versionMsg, false);

        if (currentVersion.contains("-pre")) {
            source.sendSuccess(() -> Component.translatable("command.buildcraft.version.prerelease"), false);
        }

        // TODO: NeoForge removed ForgeVersion.getResult() — the update-check API is now internal.
        // If needed, BC could implement its own update checker via a background HTTP request.

        return 1; // success
    }
}
