package io.github.dirtyredz.evileyeessentials.commands;

import com.mojang.brigadier.CommandDispatcher;
import io.github.dirtyredz.evileyeessentials.config.EssentialsConfig;
import io.github.dirtyredz.evileyeessentials.config.EssentialsSettings;
import io.github.dirtyredz.evileyeessentials.commands.teleport.AdminTeleportCommands;
import io.github.dirtyredz.evileyeessentials.commands.teleport.HomeCommands;
import io.github.dirtyredz.evileyeessentials.commands.teleport.TeleportCommands;
import io.github.dirtyredz.evileyeessentials.commands.teleport.TpaCommands;
import io.github.dirtyredz.evileyeessentials.commands.teleport.WarpCommands;
import net.minecraft.commands.CommandSourceStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Registers every enabled command group under its own root name (no namespace, as the pack ran FTB
 * Essentials). Disabled groups register nothing, so their names stay free for other mods.
 */
public final class EssentialsCommands {
    private EssentialsCommands() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, event -> register(event.getDispatcher()));
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        io.github.dirtyredz.evileyeessentials.integration.settings.EssentialsSettingsProvider.captureCommands();
        EssentialsSettings settings = EssentialsConfig.settings();
        HomeCommands.register(dispatcher, settings);
        WarpCommands.register(dispatcher, settings);
        TeleportCommands.register(dispatcher, settings);
        TpaCommands.register(dispatcher, settings);
        AdminTeleportCommands.register(dispatcher, settings);
        CheatCommands.register(dispatcher, settings);
        MenuCommands.register(dispatcher, settings);
        ChatCommands.register(dispatcher, settings);
        MiscCommands.register(dispatcher, settings);
        KitCommands.register(dispatcher, settings);
        ImportCommands.register(dispatcher);
    }
}
