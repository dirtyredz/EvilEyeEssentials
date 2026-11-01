package io.github.dirtyredz.evileyeessentials.migration.ftb;

import io.github.dirtyredz.evileyeessentials.config.EssentialsSettings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The FTB config comparison shown in the import report. */
class FtbSettingsTest {
    @TempDir
    Path temp;

    @Test
    void reportsAChangedValueWithBothSides() throws IOException {
        int ours = EssentialsSettings.DEFAULT.maxHomes();
        Path file = temp.resolve("ftbessentials.snbt");
        Files.writeString(file, "{\n\tteleportation: {\n\t\thome: { max: " + (ours + 4) + " }\n\t}\n}\n");
        FtbSettings.Comparison comparison = FtbSettings.compare(file, EssentialsSettings.DEFAULT);
        assertTrue(comparison.differences().contains("teleportation.home.max: FTB " + (ours + 4) + " -> Essentials " + ours),
                comparison.differences().toString());
        assertEquals(4, comparison.notPorted().size());
    }

    @Test
    void comparesTheRealTrialConfig() throws IOException {
        FtbSettings.Comparison comparison = FtbSettings.compare(FtbFixtures.resource("config/ftbessentials-trial.snbt"),
                EssentialsSettings.DEFAULT);
        assertFalse(comparison.notPorted().isEmpty());
        assertTrue(comparison.differences().stream().allMatch(line -> line.contains(": FTB ") && line.contains(" -> Essentials ")));
    }
}
