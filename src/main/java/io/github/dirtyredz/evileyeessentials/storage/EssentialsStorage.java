package io.github.dirtyredz.evileyeessentials.storage;

import com.mojang.logging.LogUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Owns {@code <world>/evileye_essentials/state.dat}: loads it when the server starts, saves it with the world
 * and on shutdown, and swaps in a staged state only after it is safely on disk ({@link #commit}).
 */
public final class EssentialsStorage {
    public static final LevelResource ROOT = new LevelResource("evileye_essentials");
    public static final String STATE_FILE = "state.dat";
    private static final Logger LOGGER = LogUtils.getLogger();

    private static EssentialsStorage current;

    private final Path dir;
    private EssentialsState state;
    private boolean dirty;
    private final boolean writable;

    private EssentialsStorage(Path dir, EssentialsState state, boolean writable) {
        this.dir = dir;
        this.state = state;
        this.writable = writable;
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ServerStartingEvent.class, e -> start(e.getServer()));
        NeoForge.EVENT_BUS.addListener(LevelEvent.Save.class, EssentialsStorage::onLevelSave);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ServerStoppedEvent.class, e -> stop());
    }

    /** Opens the state in {@code dir}; an unreadable or newer file opens read-only so it is never overwritten. */
    public static EssentialsStorage open(Path dir) {
        Path file = dir.resolve(STATE_FILE);
        if (!Files.exists(file)) {
            return new EssentialsStorage(dir, new EssentialsState(), true);
        }
        try {
            return new EssentialsStorage(dir, EssentialsState.read(AtomicFiles.readCompressed(file)), true);
        } catch (IOException | RuntimeException e) {
            LOGGER.error("Evil Eye Essentials could not read {}; running read-only so it is not overwritten", file, e);
            return new EssentialsStorage(dir, new EssentialsState(), false);
        }
    }

    public static EssentialsStorage get() {
        if (current == null) {
            throw new IllegalStateException("Evil Eye Essentials storage is not loaded (no server running)");
        }
        return current;
    }

    public static boolean isLoaded() {
        return current != null;
    }

    public static Path directory(MinecraftServer server) {
        return server.getWorldPath(ROOT);
    }

    private static void start(MinecraftServer server) {
        current = open(directory(server));
    }

    private static void onLevelSave(LevelEvent.Save event) {
        if (current != null && event.getLevel() instanceof net.minecraft.server.level.ServerLevel level
                && level.dimension() == Level.OVERWORLD) {
            current.save();
        }
    }

    private static void stop() {
        if (current != null) {
            current.save();
            current = null;
        }
    }

    public Path dir() {
        return dir;
    }

    public boolean writable() {
        return writable;
    }

    public EssentialsState state() {
        return state;
    }

    /** The record for {@code player}, created on first use; refreshes the stored name. */
    public PlayerRecord player(ServerPlayer player) {
        PlayerRecord record = state.playerOrCreate(player.getUUID());
        String name = player.getGameProfile().getName();
        if (!name.equals(record.name())) {
            record.setName(name);
            dirty = true;
        }
        return record;
    }

    public void markDirty() {
        dirty = true;
    }

    /** Writes pending changes; failures are logged and retried at the next save. */
    public void save() {
        if (!dirty || !writable) {
            return;
        }
        try {
            AtomicFiles.writeCompressed(dir.resolve(STATE_FILE), state.write());
            dirty = false;
        } catch (IOException e) {
            LOGGER.error("Evil Eye Essentials could not save {}", dir.resolve(STATE_FILE), e);
        }
    }

    /**
     * Writes {@code staged} to disk and only then makes it the live state, so a failed write leaves both the
     * file and the running server unchanged.
     */
    public void commit(EssentialsState staged) throws IOException {
        if (!writable) {
            throw new IOException("Evil Eye Essentials state is read-only (unreadable or newer state.dat)");
        }
        AtomicFiles.writeCompressed(dir.resolve(STATE_FILE), staged.write());
        state = staged;
        dirty = false;
    }
}
