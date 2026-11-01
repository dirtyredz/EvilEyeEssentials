package io.github.dirtyredz.evileyeessentials.storage;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** state.dat round trip, schema guard and the read-only fallback. */
class EssentialsStateTest {
    private static final UUID PLAYER = UUID.fromString("90486bf9-1855-4113-8ab9-35ef878c5a5c");
    private static final ResourceLocation NETHER = ResourceLocation.withDefaultNamespace("the_nether");

    @TempDir
    Path temp;

    private static EssentialsState sample() {
        EssentialsState state = new EssentialsState();
        PlayerRecord record = state.playerOrCreate(PLAYER);
        record.setName("Redz");
        record.setNick("Red");
        record.setFly(true);
        record.homes().put("Base", new Destination(NETHER, 1, 2, 3, 90f, null));
        record.appendHistory(new Destination(NETHER, 4, 5, 6, null, null));
        record.setLastKitUse("starter", 42L);
        record.setRecording(PlayerRecord.Recording.STREAMING);
        state.warps().put("Spawn", new Destination(ResourceLocation.withDefaultNamespace("overworld"), 0, 70, 0, null, null));
        state.setMuteUntil(PLAYER, 99L);
        CompoundTag bread = new CompoundTag();
        bread.putString("id", "minecraft:bread");
        state.putKit(new KitDefinition("starter", List.of(bread), -1, true));
        state.recordImport(new EssentialsState.AppliedImport("ftbessentials", "abc", 7L, "imports/ftb/x"));
        return state;
    }

    @Test
    void writeAndReadKeepEverything() {
        EssentialsState state = sample();
        CompoundTag written = state.write();
        EssentialsState read = EssentialsState.read(written);
        assertEquals(written, read.write());
        PlayerRecord record = read.player(PLAYER);
        assertEquals("Red", record.nick());
        assertTrue(record.fly());
        assertEquals(90f, record.homes().get("base").yRot());
        assertEquals(PlayerRecord.Recording.STREAMING, record.recording());
        assertTrue(read.kit("starter").oneTimeOnly());
        assertTrue(read.hasImport("ftbessentials", "abc"));
        assertFalse(read.hasImport("ftbessentials", "abd"));
    }

    @Test
    void aNewerSchemaIsRefused() {
        CompoundTag tag = sample().write();
        tag.putInt("schema", EssentialsState.SCHEMA_VERSION + 1);
        assertThrows(EssentialsState.UnsupportedSchemaException.class, () -> EssentialsState.read(tag));
    }

    @Test
    void storageCommitsAndReopens() throws IOException {
        EssentialsStorage storage = EssentialsStorage.open(temp);
        assertTrue(storage.writable());
        storage.commit(sample());
        EssentialsStorage reopened = EssentialsStorage.open(temp);
        assertEquals(sample().write(), reopened.state().write());
    }

    @Test
    void anUnreadableStateOpensReadOnlyAndIsNeverOverwritten() throws IOException {
        Path file = temp.resolve(EssentialsStorage.STATE_FILE);
        byte[] garbage = {1, 2, 3, 4};
        Files.write(file, garbage);
        EssentialsStorage storage = EssentialsStorage.open(temp);
        assertFalse(storage.writable());
        storage.markDirty();
        storage.save();
        assertThrows(IOException.class, () -> storage.commit(sample()));
        assertArrayEquals(garbage, Files.readAllBytes(file));
    }

    @Test
    void historyPushTrimsTheOldestEntries() {
        PlayerRecord record = new PlayerRecord(PLAYER);
        for (int x = 0; x < 5; x++) {
            record.pushHistory(new Destination(NETHER, x, 0, 0, null, null), 3);
        }
        assertEquals(List.of(2, 3, 4), record.history().stream().map(Destination::x).toList());
        assertEquals(4, record.popHistory().x());
        assertEquals(3, record.latestHistory().x());
    }
}
