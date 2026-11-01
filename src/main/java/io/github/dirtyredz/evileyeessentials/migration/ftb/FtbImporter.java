package io.github.dirtyredz.evileyeessentials.migration.ftb;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.dirtyredz.evileyeessentials.config.EssentialsSettings;
import io.github.dirtyredz.evileyeessentials.storage.AtomicFiles;
import io.github.dirtyredz.evileyeessentials.storage.EssentialsState;
import io.github.dirtyredz.evileyeessentials.storage.EssentialsStorage;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * The FTB Essentials import, end to end: read {@code <world>/ftbessentials}, convert, validate against the
 * server, then (unless dry-running) back up the source and current state, merge into a staged copy, write it
 * atomically together with its import marker, and record the run in {@code imports/ftb/manifest.json}.
 * The same files are never imported twice; a blocked or failed run changes nothing.
 */
public final class FtbImporter {
    public static final String SOURCE_ID = "ftbessentials";
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC);

    private FtbImporter() {
    }

    /**
     * What the importer checks against.
     *
     * @param dimensions dimensions the server has
     * @param items      kit item check (registries in game, structural only offline)
     * @param names      profile names for imported players, when known
     * @param ftbConfig  FTB Essentials' effective config file to compare, if present
     * @param settings   Evil Eye Essentials' settings
     * @param nowMillis  the time stamped on backups and markers
     */
    public record Context(Set<ResourceLocation> dimensions, FtbValidation.ItemCheck items,
                          Function<UUID, Optional<String>> names, @Nullable Path ftbConfig, EssentialsSettings settings,
                          long nowMillis) {
    }

    public static Path importsDir(EssentialsStorage storage) {
        return storage.dir().resolve("imports").resolve("ftb");
    }

    public static ImportReport run(Path worldDir, EssentialsStorage storage, Context context, boolean dryRun) {
        ImportReport report = new ImportReport(worldDir.resolve(FtbSource.DIRECTORY).toString());
        if (!FtbSource.exists(worldDir)) {
            return report;
        }
        try {
            FtbSource source = FtbSource.read(worldDir);
            report.source(source);
            compareSettings(report, context);
            FtbConversion.ImportBatch batch = FtbConversion.convert(source);
            report.batch(batch);
            EssentialsState preview = storage.state().copy();
            report.merge(ImportMerge.merge(preview, batch, context.names()));
            if (storage.state().hasImport(SOURCE_ID, source.checksum())) {
                report.status(ImportReport.Status.ALREADY_IMPORTED);
                if (!dryRun) {
                    recoverManifest(storage, source.checksum(), report);
                }
                return report;
            }
            report.blocking(source.unreadable().stream().map(u -> "unreadable " + u).toList());
            report.blocking(batch.malformed().stream().map(m -> "malformed " + m).toList());
            report.blocking(FtbValidation.blockingProblems(batch, context.dimensions(), context.items()));
            if (!report.blocking().isEmpty()) {
                report.status(ImportReport.Status.BLOCKED);
                if (!dryRun) {
                    writeLastReport(storage, report);
                }
                return report;
            }
            if (dryRun) {
                report.status(ImportReport.Status.DRY_RUN);
                return report;
            }
            apply(storage, source, batch, context, report);
        } catch (IOException | RuntimeException e) {
            report.status(ImportReport.Status.FAILED);
            report.error(e.toString());
            if (!dryRun) {
                try {
                    writeLastReport(storage, report);
                } catch (IOException ignored) {
                    // The log line from the caller still carries the error.
                }
            }
        }
        return report;
    }

    private static void apply(EssentialsStorage storage, FtbSource source, FtbConversion.ImportBatch batch, Context context,
                              ImportReport report) throws IOException {
        if (!storage.writable()) {
            throw new IOException("the Evil Eye Essentials state is read-only (unreadable or newer state.dat)");
        }
        String name = STAMP.format(Instant.ofEpochMilli(context.nowMillis())) + "-" + source.checksum().substring(0, 12);
        Path backup = importsDir(storage).resolve(name);
        copySource(source.root(), backup.resolve("source"));
        Path stateFile = storage.dir().resolve(EssentialsStorage.STATE_FILE);
        if (Files.exists(stateFile)) {
            Files.copy(stateFile, backup.resolve("state-before.dat"));
        } else {
            AtomicFiles.writeCompressed(backup.resolve("state-before.dat"), storage.state().write());
        }
        EssentialsState staged = storage.state().copy();
        report.merge(ImportMerge.merge(staged, batch, context.names()));
        String relative = storage.dir().relativize(backup).toString().replace('\\', '/');
        staged.recordImport(new EssentialsState.AppliedImport(SOURCE_ID, source.checksum(), context.nowMillis(), relative));
        report.backup(relative);
        storage.commit(staged);
        report.status(ImportReport.Status.IMPORTED);
        AtomicFiles.writeString(backup.resolve("report.json"), report.toJson());
        appendManifest(storage, source.checksum(), relative, report, context.nowMillis());
        writeLastReport(storage, report);
    }

    /** Copies the source tree and marks the copies read-only (the backup must stay as found). */
    private static void copySource(Path from, Path to) throws IOException {
        try (Stream<Path> walk = Files.walk(from)) {
            for (Path path : walk.sorted().toList()) {
                Path target = to.resolve(from.relativize(path).toString());
                if (Files.isDirectory(path)) {
                    Files.createDirectories(target);
                } else {
                    Files.createDirectories(target.getParent());
                    Files.copy(path, target);
                    target.toFile().setReadOnly();
                }
            }
        }
    }

    private static void compareSettings(ImportReport report, Context context) {
        if (context.ftbConfig() == null || !Files.isRegularFile(context.ftbConfig())) {
            report.settings(null, "no FTB Essentials config found to compare");
            return;
        }
        try {
            report.settings(FtbSettings.compare(context.ftbConfig(), context.settings()), null);
        } catch (IOException | RuntimeException e) {
            report.settings(null, context.ftbConfig() + ": " + e.getMessage());
        }
    }

    private static void appendManifest(EssentialsStorage storage, String checksum, String backup, ImportReport report,
                                       long nowMillis) throws IOException {
        Path file = importsDir(storage).resolve("manifest.json");
        JsonObject manifest = Files.exists(file)
                ? JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject() : new JsonObject();
        if (!manifest.has("imports")) {
            manifest.addProperty("source", "FTB Essentials (<world>/ftbessentials)");
            manifest.addProperty("schema", EssentialsState.SCHEMA_VERSION);
            manifest.add("imports", new JsonArray());
        }
        JsonObject entry = new JsonObject();
        entry.addProperty("at", Instant.ofEpochMilli(nowMillis).toString());
        entry.addProperty("checksum", checksum);
        entry.addProperty("backup", backup);
        entry.addProperty("importerVersion", ImportReport.IMPORTER_VERSION);
        ImportReport.Counts counts = report.counts();
        entry.addProperty("players", counts.players());
        entry.addProperty("homes", counts.homes());
        entry.addProperty("warps", counts.warps());
        entry.addProperty("backEntries", counts.backEntries());
        entry.addProperty("kits", counts.kits());
        entry.addProperty("conflicts", report.merge() == null ? 0 : report.merge().conflicts().size());
        manifest.getAsJsonArray("imports").add(entry);
        AtomicFiles.writeString(file, new GsonBuilder().setPrettyPrinting().create().toJson(manifest) + "\n");
    }

    /** A crash between the state write and the manifest write leaves the marker without an entry; add it. */
    private static void recoverManifest(EssentialsStorage storage, String checksum, ImportReport report) throws IOException {
        Path file = importsDir(storage).resolve("manifest.json");
        if (Files.exists(file) && Files.readString(file, StandardCharsets.UTF_8).contains(checksum)) {
            return;
        }
        List<EssentialsState.AppliedImport> applied = storage.state().imports().stream()
                .filter(i -> i.source().equals(SOURCE_ID) && i.checksum().equals(checksum)).toList();
        if (!applied.isEmpty()) {
            appendManifest(storage, checksum, applied.get(0).backup(), report, applied.get(0).epochMillis());
        }
    }

    private static void writeLastReport(EssentialsStorage storage, ImportReport report) throws IOException {
        AtomicFiles.writeString(importsDir(storage).resolve("last-report.json"), report.toJson());
    }
}
