package io.github.dirtyredz.evileyeessentials.migration.ftb;

import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * FTB Essentials' saved files as found in {@code <world>/ftbessentials}: {@code data.snbt} (warps, timed mutes,
 * kits) and every {@code playerdata/<uuid>.snbt}, online or not. Reading never changes them. The checksum
 * covers every file's path and bytes, so it identifies exactly this set of files.
 *
 * @param root       the {@code ftbessentials} directory
 * @param files      every file read, sorted by path, with its SHA-256
 * @param world      {@code data.snbt}, or null when absent
 * @param players    parsed player files by UUID
 * @param unreadable files that could not be read or parsed, with the reason (these block an import)
 * @param checksum   SHA-256 over the sorted paths and file hashes
 */
public record FtbSource(Path root, List<SourceFile> files, @Nullable CompoundTag world, Map<UUID, CompoundTag> players,
                        List<String> unreadable, String checksum) {

    public static final String DIRECTORY = "ftbessentials";
    public static final String WORLD_FILE = "data.snbt";
    public static final String PLAYER_DIR = "playerdata";

    /** One source file: path relative to {@link #root}, SHA-256 and size. */
    public record SourceFile(String path, String sha256, long size) {
    }

    public static boolean exists(Path worldDir) {
        return Files.isDirectory(worldDir.resolve(DIRECTORY));
    }

    /** Reads {@code <worldDir>/ftbessentials}. */
    public static FtbSource read(Path worldDir) throws IOException {
        Path root = worldDir.resolve(DIRECTORY);
        List<Path> paths = new ArrayList<>();
        Path world = root.resolve(WORLD_FILE);
        if (Files.isRegularFile(world)) {
            paths.add(world);
        }
        Path playerDir = root.resolve(PLAYER_DIR);
        if (Files.isDirectory(playerDir)) {
            try (Stream<Path> listing = Files.list(playerDir)) {
                listing.filter(Files::isRegularFile).filter(p -> p.getFileName().toString().endsWith(".snbt"))
                        .sorted().forEach(paths::add);
            }
        }
        List<SourceFile> files = new ArrayList<>();
        List<String> unreadable = new ArrayList<>();
        CompoundTag worldTag = null;
        Map<UUID, CompoundTag> players = new TreeMap<>();
        MessageDigest all = sha256();
        for (Path path : paths) {
            String relative = root.relativize(path).toString().replace('\\', '/');
            byte[] bytes = Files.readAllBytes(path);
            String hash = HexFormat.of().formatHex(sha256().digest(bytes));
            files.add(new SourceFile(relative, hash, bytes.length));
            all.update((relative + "\n" + hash + "\n").getBytes(StandardCharsets.UTF_8));
            CompoundTag tag;
            try {
                tag = FtbSnbt.parse(new String(bytes, StandardCharsets.UTF_8));
            } catch (IllegalArgumentException e) {
                unreadable.add(relative + ": " + e.getMessage());
                continue;
            }
            if (path.equals(world)) {
                worldTag = tag;
                continue;
            }
            String name = path.getFileName().toString();
            UUID id = uuid(name.substring(0, name.length() - ".snbt".length()));
            if (id == null) {
                unreadable.add(relative + ": the file name is not a player UUID");
            } else {
                players.put(id, tag);
            }
        }
        return new FtbSource(root, Collections.unmodifiableList(files), worldTag, Collections.unmodifiableMap(players),
                Collections.unmodifiableList(unreadable), HexFormat.of().formatHex(all.digest()));
    }

    @Nullable
    private static UUID uuid(String text) {
        try {
            UUID id = UUID.fromString(text);
            return id.toString().equalsIgnoreCase(text) ? id : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
