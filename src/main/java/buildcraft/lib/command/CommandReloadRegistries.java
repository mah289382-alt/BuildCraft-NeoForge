package buildcraft.lib.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

import buildcraft.lib.script.ReloadableRegistryManager;

/**
 * {@code /buildcraft reload} — triggers a reload of BuildCraft's reloadable registries.
 *
 * <p><b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b>
 * {@code CommandBase} → Brigadier {@code LiteralArgumentBuilder<CommandSourceStack>}.
 * Permission level 2 (ops) required - {@code src.hasPermission(int)} is gone, replaced by
 * {@code Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)} (matching vanilla's own op-level commands, e.g.
 * {@code GameRuleCommand}), the modern equivalent of the old level 2.
 */
public class CommandReloadRegistries {

    public static LiteralArgumentBuilder<CommandSourceStack> register() {
        return Commands.literal("reload")
            .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)) // op-level required
            .executes(CommandReloadRegistries::execute);
    }

    private static int execute(CommandContext<CommandSourceStack> ctx) {
        ReloadableRegistryManager.DATA_PACKS.reloadAll();
        ctx.getSource().sendSuccess(() -> Component.literal("BuildCraft registries reloaded."), true);
        return 1;
    }
}
