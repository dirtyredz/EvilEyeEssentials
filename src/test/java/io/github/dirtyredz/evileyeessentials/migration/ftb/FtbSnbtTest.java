package io.github.dirtyredz.evileyeessentials.migration.ftb;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** FTB Library's SNBT dialect: comments, newline-separated entries, typed numbers. */
class FtbSnbtTest {
    @Test
    void readsCommentsNewlineSeparatorsAndTypedNumbers() {
        CompoundTag tag = FtbSnbt.parse("""
                # a comment
                {
                \t// another
                \tname: "Spawn"
                \tflag: true
                \tcount: 8b
                \ttime: 1790411045095L
                \tyaw: 12.5f
                \tlist: [
                \t\t{ x: 1 }
                \t\t{ x: 2 }
                \t]
                \tempty: { }
                }
                """.replace("\n", "\r\n"));
        assertEquals("Spawn", tag.getString("name"));
        assertTrue(tag.getBoolean("flag"));
        assertEquals(Tag.TAG_BYTE, tag.getTagType("count"));
        assertEquals(1790411045095L, tag.getLong("time"));
        assertEquals(Tag.TAG_FLOAT, tag.getTagType("yaw"));
        assertEquals(2, tag.getList("list", Tag.TAG_COMPOUND).getCompound(1).getInt("x"));
        assertTrue(tag.getCompound("empty").isEmpty());
    }

    @Test
    void rejectsTruncatedAndTrailingText() {
        assertThrows(IllegalArgumentException.class, () -> FtbSnbt.parse("{ a: { b: 1 }"));
        assertThrows(IllegalArgumentException.class, () -> FtbSnbt.parse("{ a: 1 } extra"));
        assertThrows(IllegalArgumentException.class, () -> FtbSnbt.parse("[ 1 ]"));
    }

    @Test
    void readsTheRealTrialFiles() throws IOException {
        CompoundTag player = FtbSnbt.parse(Files.readString(
                FtbFixtures.resource("trial/ftbessentials/playerdata/" + FtbFixtures.HOME_OWNER + ".snbt"), StandardCharsets.UTF_8));
        assertEquals(10, player.getList("teleport_history", Tag.TAG_COMPOUND).size());
        CompoundTag config = FtbSnbt.parse(Files.readString(FtbFixtures.resource("config/ftbessentials-trial.snbt"),
                StandardCharsets.UTF_8));
        assertTrue(config.contains("teleportation", Tag.TAG_COMPOUND));
    }
}
