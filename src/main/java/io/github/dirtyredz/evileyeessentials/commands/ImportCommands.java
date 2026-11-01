package io.github.dirtyredz.evileyeessentials.commands;

import com.mojang.brigadier.CommandDispatcher;
import io.github.dirtyredz.evileyeessentials.migration.ftb.ImportReport;
import io.github.dirtyredz.evileyeessentials.migration.ftb.ServerImport;
import io.github.dirtyredz.evileyeessentials.permissions.PermissionLevels;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * {@code /evileye_essentials import ftb [dry_run]} (level 3): check or run the FTB Essentials import by hand,
 * for example after restoring a missing dimension's mod. The server also runs it on every start.
 */
public final class ImportCommands {
    private ImportCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("evileye_essentials")
                .requires(PermissionLevels.atLeast(PermissionLevels.ADMIN))
                .then(Commands.literal("import").then(Commands.literal("ftb")
                        .executes(ctx -> run(ctx.getSource(), false))
                        .then(Commands.literal("dry_run").executes(ctx -> run(ctx.getSource(), true))))));
    }

    private static int run(CommandSourceStack source, boolean dryRun) {
        ImportReport report = ServerImport.run(source.getServer(), dryRun);
        boolean ok = switch (report.status()) {
            case BLOCKED, FAILED -> false;
            default -> true;
        };
        for (String line : report.summary()) {
            source.sendSuccess(() -> Component.literal(line).withStyle(ok ? ChatFormatting.GRAY : ChatFormatting.RED), true);
        }
        return ok ? 1 : 0;
    }
}
