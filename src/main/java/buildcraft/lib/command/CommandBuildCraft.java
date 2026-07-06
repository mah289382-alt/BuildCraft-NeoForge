package buildcraft.lib.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

/**
 * Root BuildCraft command ({@code /buildcraft ...}).
 *
 * <p><b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b>
 * {@code CommandTreeBase}, {@code CommandBase}, and {@code ICommandSender} are all gone.
 * Modern Minecraft (1.13+) uses Brigadier for commands:
 * <ul>
 *   <li>{@code Commands.literal(name)} — creates a literal argument node.</li>
 *   <li>{@code CommandSourceStack} — replaces {@code ICommandSender} / {@code MinecraftServer}.</li>
 *   <li>{@code RegisterCommandsEvent} — event to register commands (see {@link buildcraft.lib.BCLib}).</li>
 *   <li>{@code .requires(Commands.hasPermission(Commands.LEVEL_*))} — replaces {@code getRequiredPermissionLevel()};
 *       {@code CommandSourceStack#hasPermission(int)} itself is gone too, it's backed by a {@code PermissionSet}
 *       now rather than a numeric level (see e.g. {@link CommandVersion}/{@link CommandReloadRegistries}).</li>
 * </ul>
 *
 * <p>Sub-command classes now expose a static {@code register()} method returning a
 * {@code LiteralArgumentBuilder<CommandSourceStack>} instead of being full {@code ICommand} implementations.
 */
public class CommandBuildCraft {

    /**
     * Returns the Brigadier literal argument builder for {@code /buildcraft}.
     * Register via {@code dispatcher.register(CommandBuildCraft.register())} in {@code RegisterCommandsEvent}.
     */
    public static LiteralArgumentBuilder<CommandSourceStack> register() {
        return Commands.literal("buildcraft")
            .then(CommandVersion.register())
            .then(CommandChangelog.register())
            .then(CommandReloadRegistries.register());
    }
}
