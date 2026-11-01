package io.github.dirtyredz.evileyeessentials.migration.ftb;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.dirtyredz.evileyeessentials.storage.PlayerRecord;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * What an FTB Essentials import found and did: source files and checksums, record counts, unknown fields,
 * malformed records, blocking problems, merge conflicts and the settings that differ. Written as
 * {@code report.json} next to each import's backup and summarised in the log and the import command.
 */
public final class ImportReport {
    public enum Status {
        /** No {@code <world>/ftbessentials} directory. */
        NO_SOURCE,
        /** Checked only; nothing written. */
        DRY_RUN,
        /** Merged and saved. */
        IMPORTED,
        /** These exact files were imported before; nothing to do. */
        ALREADY_IMPORTED,
        /** Missing dimensions, unreadable files or unsupported kit items; nothing written. */
        BLOCKED,
        /** An I/O error stopped the import before the state was replaced; nothing changed. */
        FAILED
    }

    public static final int IMPORTER_VERSION = 1;

    private Status status = Status.NO_SOURCE;
    private final String sourceDir;
    @Nullable
    private FtbSource source;
    @Nullable
    private FtbConversion.ImportBatch batch;
    private final List<String> blocking = new ArrayList<>();
    @Nullable
    private ImportMerge.Result merge;
    @Nullable
    private FtbSettings.Comparison settings;
    @Nullable
    private String settingsError;
    @Nullable
    private String backup;
    @Nullable
    private String error;

    public ImportReport(String sourceDir) {
        this.sourceDir = sourceDir;
    }

    public Status status() {
        return status;
    }

    void status(Status status) {
        this.status = status;
    }

    void source(FtbSource source) {
        this.source = source;
    }

    void batch(FtbConversion.ImportBatch batch) {
        this.batch = batch;
    }

    void blocking(List<String> problems) {
        blocking.addAll(problems);
    }

    public List<String> blocking() {
        return List.copyOf(blocking);
    }

    void merge(ImportMerge.Result merge) {
        this.merge = merge;
    }

    @Nullable
    public ImportMerge.Result merge() {
        return merge;
    }

    void settings(@Nullable FtbSettings.Comparison settings, @Nullable String error) {
        this.settings = settings;
        this.settingsError = error;
    }

    void backup(String backup) {
        this.backup = backup;
    }

    void error(String error) {
        this.error = error;
    }

    @Nullable
    public String checksum() {
        return source == null ? null : source.checksum();
    }

    /** Source record counts: players, homes, warps, /back entries, kits, kit items, timed mutes. */
    public Counts counts() {
        if (batch == null) {
            return new Counts(0, 0, 0, 0, 0, 0, 0);
        }
        int homes = 0;
        int history = 0;
        for (PlayerRecord record : batch.players().values()) {
            homes += record.homes().size();
            history += record.history().size();
        }
        int items = batch.kits().values().stream().mapToInt(kit -> kit.items().size()).sum();
        return new Counts(batch.players().size(), homes, batch.warps().size(), history, batch.kits().size(), items,
                batch.muteUntil().size());
    }

    public record Counts(int players, int homes, int warps, int backEntries, int kits, int kitItems, int timedMutes) {
    }

    public List<FtbConversion.UnknownField> unknownFields() {
        return batch == null ? List.of() : batch.unknown();
    }

    /** Short human-readable lines for the log and chat. */
    public List<String> summary() {
        List<String> lines = new ArrayList<>();
        lines.add("FTB Essentials import: " + status + " (" + sourceDir + ")");
        if (source != null) {
            Counts c = counts();
            lines.add("source " + source.files().size() + " file(s), checksum " + source.checksum());
            lines.add(c.players() + " player(s), " + c.homes() + " home(s), " + c.warps() + " warp(s), " + c.backEntries()
                    + " /back entr(ies), " + c.kits() + " kit(s) with " + c.kitItems() + " item(s), " + c.timedMutes() + " timed mute(s)");
        }
        if (batch != null && !batch.unknown().isEmpty()) {
            lines.add(batch.unknown().size() + " unknown field(s) archived, e.g. " + batch.unknown().get(0).path());
        }
        if (batch != null) {
            batch.malformed().forEach(m -> lines.add("malformed: " + m));
        }
        blocking.forEach(b -> lines.add("blocked: " + b));
        if (merge != null) {
            lines.add("merge: +" + merge.playersAdded() + " player(s) (" + merge.playersMerged() + " already known), +"
                    + merge.homesAdded() + " home(s), +" + merge.warpsAdded() + " warp(s), +" + merge.historyAdded()
                    + " /back entr(ies), +" + merge.kitsAdded() + " kit(s), +" + merge.mutesAdded() + " mute(s), "
                    + merge.conflicts().size() + " conflict(s)");
            merge.conflicts().forEach(c -> lines.add("conflict: " + c));
        }
        if (settings != null) {
            lines.add(settings.differences().size() + " setting(s) differ from " + settings.file());
        }
        if (backup != null) {
            lines.add("backup: " + backup);
        }
        if (error != null) {
            lines.add("error: " + error);
        }
        return lines;
    }

    public String toJson() {
        JsonObject root = new JsonObject();
        root.addProperty("importerVersion", IMPORTER_VERSION);
        root.addProperty("status", status.name());
        root.addProperty("sourceDir", sourceDir);
        if (source != null) {
            root.addProperty("checksum", source.checksum());
            JsonArray files = new JsonArray();
            for (FtbSource.SourceFile file : source.files()) {
                JsonObject f = new JsonObject();
                f.addProperty("path", file.path());
                f.addProperty("sha256", file.sha256());
                f.addProperty("bytes", file.size());
                files.add(f);
            }
            root.add("files", files);
            root.add("unreadable", strings(source.unreadable()));
        }
        Counts c = counts();
        JsonObject counts = new JsonObject();
        counts.addProperty("players", c.players());
        counts.addProperty("homes", c.homes());
        counts.addProperty("warps", c.warps());
        counts.addProperty("backEntries", c.backEntries());
        counts.addProperty("kits", c.kits());
        counts.addProperty("kitItems", c.kitItems());
        counts.addProperty("timedMutes", c.timedMutes());
        if (batch != null) {
            counts.addProperty("mutedPlayers", batch.players().values().stream().filter(PlayerRecord::muted).count());
            counts.addProperty("flyPlayers", batch.players().values().stream().filter(PlayerRecord::fly).count());
            counts.addProperty("godPlayers", batch.players().values().stream().filter(PlayerRecord::god).count());
            counts.addProperty("nicknames", batch.players().values().stream().filter(p -> !p.nick().isEmpty()).count());
            counts.addProperty("lastSeen", batch.players().values().stream().filter(p -> p.lastSeen() != null).count());
            counts.addProperty("kitUses", batch.players().values().stream().mapToInt(p -> p.kitUses().size()).sum());
            JsonArray unknown = new JsonArray();
            for (FtbConversion.UnknownField field : batch.unknown()) {
                JsonObject u = new JsonObject();
                u.addProperty("path", field.path());
                u.addProperty("value", field.value());
                unknown.add(u);
            }
            root.add("unknownFields", unknown);
            root.add("malformed", strings(batch.malformed()));
        }
        root.add("counts", counts);
        root.add("blocking", strings(blocking));
        if (merge != null) {
            JsonObject m = new JsonObject();
            m.addProperty("playersAdded", merge.playersAdded());
            m.addProperty("playersMerged", merge.playersMerged());
            m.addProperty("homesAdded", merge.homesAdded());
            m.addProperty("warpsAdded", merge.warpsAdded());
            m.addProperty("historyAdded", merge.historyAdded());
            m.addProperty("kitsAdded", merge.kitsAdded());
            m.addProperty("mutesAdded", merge.mutesAdded());
            m.add("conflicts", strings(merge.conflicts()));
            root.add("merge", m);
        }
        if (settings != null) {
            JsonObject s = new JsonObject();
            s.addProperty("file", settings.file().toString());
            s.add("differences", strings(settings.differences()));
            s.add("notPorted", strings(settings.notPorted()));
            root.add("settings", s);
        } else if (settingsError != null) {
            root.addProperty("settingsError", settingsError);
        }
        if (backup != null) {
            root.addProperty("backup", backup);
        }
        if (error != null) {
            root.addProperty("error", error);
        }
        return new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(root) + "\n";
    }

    private static JsonArray strings(List<String> values) {
        JsonArray array = new JsonArray();
        values.forEach(array::add);
        return array;
    }
}
