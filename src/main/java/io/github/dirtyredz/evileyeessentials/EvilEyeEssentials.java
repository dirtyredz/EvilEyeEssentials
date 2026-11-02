package io.github.dirtyredz.evileyeessentials;

import io.github.dirtyredz.evileyeessentials.commands.EssentialsCommands;
import io.github.dirtyredz.evileyeessentials.config.EssentialsConfig;
import io.github.dirtyredz.evileyeessentials.migration.ftb.ServerImport;
import io.github.dirtyredz.evileyeessentials.permissions.EssentialsPermissions;
import io.github.dirtyredz.evileyeessentials.players.AbilityFlags;
import io.github.dirtyredz.evileyeessentials.players.ChatMutes;
import io.github.dirtyredz.evileyeessentials.players.DisplayNames;
import io.github.dirtyredz.evileyeessentials.players.PlayerSessions;
import io.github.dirtyredz.evileyeessentials.storage.EssentialsStorage;
import io.github.dirtyredz.evileyeessentials.teleport.TeleportEvents;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;

/** Registration only: configuration and each package's listeners. Behaviour lives in the packages. */
@Mod(EvilEyeEssentials.MOD_ID)
public final class EvilEyeEssentials {
    public static final String MOD_ID = "evileye_essentials";

    public EvilEyeEssentials(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, EssentialsConfig.SPEC);
        modBus.addListener(ModConfigEvent.Loading.class, EssentialsConfig::onConfigEvent);
        modBus.addListener(ModConfigEvent.Reloading.class, EssentialsConfig::onConfigEvent);

        io.github.dirtyredz.evileyeessentials.integration.settings.EssentialsSettingsProvider.register(modBus);
        EssentialsStorage.register();
        ServerImport.register();
        EssentialsPermissions.register();
        EssentialsCommands.register();
        TeleportEvents.register();
        PlayerSessions.register();
        DisplayNames.register();
        AbilityFlags.register();
        ChatMutes.register();
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
