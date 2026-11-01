package io.github.dirtyredz.evileyeessentials.migration.ftb;

import io.github.dirtyredz.evileyeessentials.storage.Destination;
import io.github.dirtyredz.evileyeessentials.storage.EssentialsStorage;
import io.github.dirtyredz.evileyeessentials.storage.PlayerRecord;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The import end to end on copies of the real trial-world files. */
class FtbImporterTest {
    @TempDir
    Path temp;

    private static ImportReport run(Path world, Set<ResourceLocation> dimensions, boolean dryRun) {
        EssentialsStorage storage = EssentialsStorage.open(world.resolve("evileye_essentials"));
        return FtbImporter.run(world, storage, FtbFixtures.context(dimensions), dryRun);
    }

    @Test
    void worldWithoutFtbFilesHasNothingToImport() throws IOException {
        Path world = Files.createDirectories(temp.resolve("empty"));
        ImportReport report = run(world, FtbFixtures.VANILLA, false);
        assertEquals(ImportReport.Status.NO_SOURCE, report.status());
        assertFalse(Files.exists(world.resolve("evileye_essentials")));
    }

    @Test
    void dryRunCountsTheTrialRecordsAndWritesNothing() throws IOException {
        Path world = FtbFixtures.world(temp, "trial");
        ImportReport report = run(world, FtbFixtures.VANILLA, true);
        assertEquals(ImportReport.Status.DRY_RUN, report.status(), report.summary().toString());
        assertEquals(new ImportReport.Counts(2, 1, 0, 20, 0, 0, 0), report.counts());
        assertTrue(report.blocking().isEmpty());
        assertEquals(2, report.merge().playersAdded());
        assertFalse(Files.exists(world.resolve("evileye_essentials")));
    }

    @Test
    void importMergesBacksUpAndRecordsTheTrialFiles() throws IOException {
        Path world = FtbFixtures.world(temp, "trial");
        ImportReport report = run(world, FtbFixtures.VANILLA, false);
        assertEquals(ImportReport.Status.IMPORTED, report.status(), report.summary().toString());

        EssentialsStorage reopened = EssentialsStorage.open(world.resolve("evileye_essentials"));
        PlayerRecord owner = reopened.state().player(FtbFixtures.HOME_OWNER);
        assertNotNull(owner);
        assertEquals("Redz", owner.name());
        assertEquals(new Destination(ResourceLocation.withDefaultNamespace("overworld"), 102, 65, -60, 91.515625f, 47.10017f),
                owner.homes().get("home"));
        assertEquals(10, owner.history().size());
        assertEquals(-186, owner.history().get(0).x(), "history keeps file order, oldest first");
        PlayerRecord nether = reopened.state().player(FtbFixtures.NETHER_PLAYER);
        assertEquals(ResourceLocation.withDefaultNamespace("the_nether"), nether.latestHistory().dimension());
        assertTrue(reopened.state().hasImport(FtbImporter.SOURCE_ID, report.checksum()));

        Path imports = FtbImporter.importsDir(reopened);
        Path backup = world.resolve("evileye_essentials").resolve(reopened.state().imports().get(0).backup());
        Path copied = backup.resolve("source/playerdata/" + FtbFixtures.HOME_OWNER + ".snbt");
        assertArrayEquals(Files.readAllBytes(world.resolve("ftbessentials/playerdata/" + FtbFixtures.HOME_OWNER + ".snbt")),
                Files.readAllBytes(copied));
        assertFalse(Files.isWritable(copied), "the source backup is read-only");
        assertTrue(Files.exists(backup.resolve("state-before.dat")));
        assertTrue(Files.exists(backup.resolve("report.json")));
        assertTrue(Files.readString(imports.resolve("manifest.json"), StandardCharsets.UTF_8).contains(report.checksum()));
        assertTrue(Files.exists(imports.resolve("last-report.json")));
        assertTrue(Files.exists(world.resolve("ftbessentials/playerdata/" + FtbFixtures.HOME_OWNER + ".snbt")),
                "the FTB files are left where they were");
    }

    @Test
    void theSameFilesAreNeverImportedTwice() throws IOException {
        Path world = FtbFixtures.world(temp, "trial");
        assertEquals(ImportReport.Status.IMPORTED, run(world, FtbFixtures.VANILLA, false).status());
        Path state = world.resolve("evileye_essentials").resolve(EssentialsStorage.STATE_FILE);
        byte[] before = Files.readAllBytes(state);

        ImportReport again = run(world, FtbFixtures.VANILLA, false);
        assertEquals(ImportReport.Status.ALREADY_IMPORTED, again.status());
        assertFalse(again.merge().changedAnything());
        assertArrayEquals(before, Files.readAllBytes(state));
        try (Stream<Path> backups = Files.list(FtbImporter.importsDir(EssentialsStorage.open(state.getParent())))) {
            assertEquals(1, backups.filter(Files::isDirectory).count());
        }
    }

    @Test
    void aMissingDimensionBlocksTheWholeImport() throws IOException {
        Path world = FtbFixtures.world(temp, "trial");
        ImportReport report = run(world, Set.of(ResourceLocation.withDefaultNamespace("overworld")), false);
        assertEquals(ImportReport.Status.BLOCKED, report.status());
        assertEquals(1, report.blocking().size(), report.blocking().toString());
        assertTrue(report.blocking().get(0).startsWith("missing dimension minecraft:the_nether (10 record(s): "),
                report.blocking().get(0));
        Path dir = world.resolve("evileye_essentials");
        assertFalse(Files.exists(dir.resolve(EssentialsStorage.STATE_FILE)), "a blocked import writes no state");
        assertTrue(Files.exists(dir.resolve("imports/ftb/last-report.json")), "but it leaves its report");
    }

    @Test
    void anUnreadableFileBlocksTheImport() throws IOException {
        Path world = FtbFixtures.world(temp, "trial");
        FtbFixtures.write(world, "playerdata/00000000-0000-0000-0000-000000000001.snbt", "{ homes: { a: ");
        ImportReport report = run(world, FtbFixtures.VANILLA, true);
        assertEquals(ImportReport.Status.BLOCKED, report.status());
        assertTrue(report.blocking().get(0).startsWith("unreadable playerdata/00000000-0000-0000-0000-000000000001.snbt"),
                report.blocking().toString());
    }

    @Test
    void kitItemsInThe120LayoutBlockTheImport() throws IOException {
        Path world = FtbFixtures.world(temp, "trial");
        FtbFixtures.write(world, "data.snbt", """
                {
                \twarps: { Spawn: { dim: "minecraft:overworld", x: 0, y: 70, z: 0 } }
                \tkits: { starter: { items: [ { id: "minecraft:bread", Count: 8b } ], cooldown: -1L } }
                }
                """);
        ImportReport report = run(world, FtbFixtures.VANILLA, true);
        assertEquals(ImportReport.Status.BLOCKED, report.status());
        assertTrue(report.blocking().get(0).startsWith("kit starter item 1 uses the 1.20 item layout"), report.blocking().toString());
    }

    @Test
    void worldDataImportsWarpsKitsAndTimedMutes() throws IOException {
        Path world = FtbFixtures.world(temp, "trial");
        FtbFixtures.write(world, "data.snbt", """
                {
                \twarps: { Spawn: { dim: "minecraft:overworld", x: 0, y: 70, z: 0, yRot: 90.0f } }
                \tmute_timeouts: { "b876a5c7-bc50-4975-8c9f-5773949ae72b": 1900000000000L }
                \tkits: { starter: { items: [ { id: "minecraft:bread", count: 8 } ], cooldown: -1L, auto_grant: true } }
                }
                """);
        ImportReport report = run(world, FtbFixtures.VANILLA, false);
        assertEquals(ImportReport.Status.IMPORTED, report.status(), report.summary().toString());
        assertEquals(new ImportReport.Counts(2, 1, 1, 20, 1, 1, 1), report.counts());
        EssentialsStorage storage = EssentialsStorage.open(world.resolve("evileye_essentials"));
        assertEquals(0, storage.state().warps().get("spawn").x(), "warp names are case-insensitive");
        assertEquals(1_900_000_000_000L, storage.state().muteUntil().get(FtbFixtures.NETHER_PLAYER));
        assertTrue(storage.state().kit("starter").oneTimeOnly());
        assertTrue(storage.state().kit("starter").autoGrant());
    }

    @Test
    void the1201SnapshotTimeStampsAreArchivedNotDropped() throws IOException {
        Path world = FtbFixtures.world(temp, "snapshot-1.20.1");
        ImportReport report = run(world, FtbFixtures.VANILLA, true);
        assertEquals(ImportReport.Status.DRY_RUN, report.status(), report.summary().toString());
        List<FtbConversion.UnknownField> unknown = report.unknownFields();
        assertEquals(23, unknown.size(), "one time stamp per home, history entry and last_seen: " + unknown);
        assertTrue(unknown.stream().allMatch(field -> field.path().endsWith(" time")), unknown.toString());
    }

    @Test
    void checksumIdentifiesTheExactFiles() throws IOException {
        Path first = FtbFixtures.world(temp, "trial");
        Path second = FtbFixtures.world(temp.resolve("other"), "trial");
        String checksum = FtbSource.read(first).checksum();
        assertEquals(checksum, FtbSource.read(second).checksum());
        FtbFixtures.write(second, "data.snbt", "{ }");
        assertNotEquals(checksum, FtbSource.read(second).checksum());
    }
}
