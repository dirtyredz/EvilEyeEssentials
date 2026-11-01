package io.github.dirtyredz.evileyeessentials.migration.ftb;

import io.github.dirtyredz.evileyeessentials.EvilEyeEssentials;
import io.github.dirtyredz.evileyeessentials.storage.EssentialsStorage;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static io.github.dirtyredz.evileyeessentials.GameTestFixtures.EMPTY;
import static io.github.dirtyredz.evileyeessentials.GameTestFixtures.check;

/**
 * The import against the live server's dimensions and item registries, on a throwaway world folder holding the
 * real trial files: a 1.21.1 kit item is accepted, an item no installed mod provides blocks everything.
 */
@GameTestHolder(EvilEyeEssentials.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ServerImportGameTests {
    private static final List<String> PLAYER_FILES = List.of("90486bf9-1855-4113-8ab9-35ef878c5a5c.snbt",
            "b876a5c7-bc50-4975-8c9f-5773949ae72b.snbt");

    private ServerImportGameTests() {
    }

    private static Path world(String kitItem) throws IOException {
        Path world = Files.createTempDirectory("evileye-essentials-import");
        Path players = Files.createDirectories(world.resolve("ftbessentials/playerdata"));
        for (String file : PLAYER_FILES) {
            try (InputStream in = ServerImportGameTests.class.getClassLoader()
                    .getResourceAsStream("ftb/trial/ftbessentials/playerdata/" + file)) {
                check(in != null, "missing fixture " + file);
                Files.copy(in, players.resolve(file));
            }
        }
        Files.writeString(world.resolve("ftbessentials/data.snbt"), "{\n\tkits: { starter: { items: [ " + kitItem
                + " ], cooldown: -1L } }\n}\n", StandardCharsets.UTF_8);
        return world;
    }

    private static ImportReport importInto(GameTestHelper helper, Path world) {
        EssentialsStorage storage = EssentialsStorage.open(world.resolve("evileye_essentials"));
        return FtbImporter.run(world, storage, ServerImport.context(helper.getLevel().getServer()), false);
    }

    @GameTest(template = EMPTY)
    public static void trialFilesImportWithARegisteredKitItem(GameTestHelper helper) throws IOException {
        Path world = world("{ id: \"minecraft:bread\", count: 8 }");
        ImportReport report = importInto(helper, world);
        check(report.status() == ImportReport.Status.IMPORTED, String.join(" | ", report.summary()));
        check(report.counts().equals(new ImportReport.Counts(2, 1, 0, 20, 1, 1, 0)), "counts: " + report.counts());
        EssentialsStorage reopened = EssentialsStorage.open(world.resolve("evileye_essentials"));
        check(reopened.state().kit("starter") != null, "the kit should be saved");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void anItemNoModProvidesBlocksTheImport(GameTestHelper helper) throws IOException {
        Path world = world("{ id: \"evileye_missing:thing\", count: 1 }");
        ImportReport report = importInto(helper, world);
        check(report.status() == ImportReport.Status.BLOCKED, String.join(" | ", report.summary()));
        check(report.blocking().size() == 1 && report.blocking().get(0).contains("is not an item this server can load"),
                "blocking: " + report.blocking());
        check(!Files.exists(world.resolve("evileye_essentials/state.dat")), "a blocked import writes no state");
        helper.succeed();
    }
}
