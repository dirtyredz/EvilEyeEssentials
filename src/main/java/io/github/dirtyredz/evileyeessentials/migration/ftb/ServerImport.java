package io.github.dirtyredz.evileyeessentials.migration.ftb;

import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import io.github.dirtyredz.evileyeessentials.config.EssentialsConfig;
import io.github.dirtyredz.evileyeessentials.storage.EssentialsStorage;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Runs the FTB Essentials import against the live server: automatically on every start (a no-op once the
 * files are imported) and on demand from {@code /evileye_essentials import ftb}. Dimensions, item registries
 * and profile names come from the running server.
 */
public final class ServerImport {
    private static final Logger LOGGER = LogUtils.getLogger();

    private ServerImport() {
    }

    public static void register() {
        // After EssentialsStorage (HIGHEST) has loaded the state; before players can join.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, ServerStartingEvent.class, event -> onStart(event.getServer()));
    }

    private static void onStart(MinecraftServer server) {
        if (!EssentialsConfig.settings().importFtbOnStart()) {
            return;
        }
        ImportReport report = run(server, false);
        switch (report.status()) {
            case NO_SOURCE -> {
            }
            case ALREADY_IMPORTED -> LOGGER.info("FTB Essentials data already imported (checksum {})", report.checksum());
            case IMPORTED -> report.summary().forEach(line -> LOGGER.info("{}", line));
            default -> report.summary().forEach(line -> LOGGER.warn("{}", line));
        }
    }

    public static ImportReport run(MinecraftServer server, boolean dryRun) {
        Path world = server.getWorldPath(LevelResource.ROOT);
        return FtbImporter.run(world, EssentialsStorage.get(), context(server), dryRun);
    }

    public static FtbImporter.Context context(MinecraftServer server) {
        Set<ResourceLocation> dimensions = server.levelKeys().stream().map(key -> key.location()).collect(Collectors.toSet());
        FtbValidation.ItemCheck items = item -> itemProblem(server, item);
        return new FtbImporter.Context(dimensions, items, id -> name(server, id), ftbConfig(server),
                EssentialsConfig.settings(), System.currentTimeMillis());
    }

    @Nullable
    private static String itemProblem(MinecraftServer server, CompoundTag item) {
        String structural = FtbValidation.structuralProblem(item);
        if (structural != null) {
            return structural;
        }
        return ItemStack.parse(server.registryAccess(), (Tag) item).isEmpty() ? "is not an item this server can load" : null;
    }

    private static Optional<String> name(MinecraftServer server, UUID id) {
        return server.getProfileCache() == null ? Optional.empty() : server.getProfileCache().get(id).map(GameProfile::getName);
    }

    /** {@code config/ftbessentials.snbt} (2101.x), else the world's {@code serverconfig} copy (2001.x). */
    @Nullable
    private static Path ftbConfig(MinecraftServer server) {
        Path instance = FMLPaths.CONFIGDIR.get().resolve("ftbessentials.snbt");
        if (Files.isRegularFile(instance)) {
            return instance;
        }
        Path world = server.getWorldPath(LevelResource.ROOT).resolve("serverconfig").resolve("ftbessentials.snbt");
        return Files.isRegularFile(world) ? world : null;
    }
}
