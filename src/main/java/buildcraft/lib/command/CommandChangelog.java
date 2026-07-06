package buildcraft.lib.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * {@code /buildcraft changelog} — shows the BuildCraft changelog.
 *
 * <p><b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b>
 * {@code CommandBase} → Brigadier {@code LiteralArgumentBuilder<CommandSourceStack>}.
 * {@code TextComponentString} → {@code Component.literal()}.
 * {@code sender.sendMessage()} → {@code source.sendSuccess(() -> ..., false)}.
 * {@code src.hasPermission(int)} is gone - {@code CommandSourceStack} no longer carries a numeric permission
 * level directly, it's backed by a {@code PermissionSet} now. {@code Commands.hasPermission(PermissionCheck)}
 * with the named {@code Commands.LEVEL_*} constants (matching vanilla's own commands, e.g. {@code
 * GameRuleCommand}) is the modern equivalent - {@code LEVEL_ALL} for the old level 0.
 */
public class CommandChangelog {

    public static LiteralArgumentBuilder<CommandSourceStack> register() {
        return Commands.literal("changelog")
            .requires(Commands.hasPermission(Commands.LEVEL_ALL))
            .executes(CommandChangelog::execute);
    }

    private static int execute(CommandContext<CommandSourceStack> ctx) {
        ctx.getSource().sendSuccess(() -> Component.literal("TODO: Implement this!"), false);
        return 1;
    }
}
