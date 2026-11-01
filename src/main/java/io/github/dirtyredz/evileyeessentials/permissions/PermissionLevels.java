package io.github.dirtyredz.evileyeessentials.permissions;

import net.minecraft.commands.CommandSourceStack;

import java.util.function.Predicate;

/**
 * Vanilla operator levels used by the commands, matching FTB Essentials: most player commands need none,
 * operator utilities need level 2 (game master), the import command level 3.
 */
public final class PermissionLevels {
    public static final int ALL = 0;
    public static final int GAMEMASTER = 2;
    public static final int ADMIN = 3;

    private PermissionLevels() {
    }

    public static Predicate<CommandSourceStack> atLeast(int level) {
        return source -> source.hasPermission(level);
    }

    public static boolean isGamemaster(CommandSourceStack source) {
        return source.hasPermission(GAMEMASTER);
    }
}
