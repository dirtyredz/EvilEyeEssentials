package io.github.dirtyredz.evileyeessentials.migration.ftb;

import io.github.dirtyredz.evileyeessentials.storage.Destination;
import io.github.dirtyredz.evileyeessentials.storage.EssentialsState;
import io.github.dirtyredz.evileyeessentials.storage.KitDefinition;
import io.github.dirtyredz.evileyeessentials.storage.NamedDestinations;
import io.github.dirtyredz.evileyeessentials.storage.PlayerRecord;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Merging never overwrites owned data and is idempotent. */
class ImportMergeTest {
    private static final UUID PLAYER = UUID.fromString("90486bf9-1855-4113-8ab9-35ef878c5a5c");
    private static final ResourceLocation OVERWORLD = ResourceLocation.withDefaultNamespace("overworld");

    private static Destination at(int x) {
        return new Destination(OVERWORLD, x, 64, 0, null, null);
    }

    private static FtbConversion.ImportBatch batch() {
        PlayerRecord imported = new PlayerRecord(PLAYER);
        imported.homes().put("home", at(1));
        imported.homes().put("farm", at(2));
        imported.appendHistory(at(3));
        imported.setNick("Imported");
        imported.setLastKitUse("starter", 500L);
        NamedDestinations warps = new NamedDestinations();
        warps.put("Spawn", at(0));
        CompoundTag bread = new CompoundTag();
        bread.putString("id", "minecraft:bread");
        return new FtbConversion.ImportBatch(Map.of(PLAYER, imported), warps, Map.of(PLAYER, 99L),
                Map.of("starter", new KitDefinition("starter", List.of(bread), 60, false)), List.of(), List.of());
    }

    @Test
    void newRecordsAreAddedAndASecondMergeChangesNothing() {
        EssentialsState state = new EssentialsState();
        ImportMerge.Result first = ImportMerge.merge(state, batch(), id -> Optional.of("Redz"));
        assertEquals(new ImportMerge.Result(1, 0, 2, 1, 1, 1, 1, List.of()), first);
        assertEquals("Redz", state.player(PLAYER).name());
        assertEquals(500L, state.player(PLAYER).lastKitUse("starter"));

        ImportMerge.Result second = ImportMerge.merge(state, batch(), id -> Optional.empty());
        assertFalse(second.changedAnything());
        assertTrue(second.conflicts().isEmpty(), second.conflicts().toString());
        assertEquals(1, second.playersMerged());
    }

    @Test
    void ownedValuesWinAndEveryDifferenceIsReported() {
        EssentialsState state = new EssentialsState();
        PlayerRecord owned = state.playerOrCreate(PLAYER);
        owned.homes().put("HOME", at(100));
        owned.appendHistory(at(200));
        owned.setNick("Owned");
        owned.setLastKitUse("starter", 1000L);
        state.warps().put("spawn", at(300));
        state.setMuteUntil(PLAYER, 7L);
        state.putKit(new KitDefinition("starter", List.of(), 0, false));

        ImportMerge.Result result = ImportMerge.merge(state, batch(), id -> Optional.empty());
        assertEquals(1, result.homesAdded(), "only the farm home is new");
        assertEquals(100, owned.homes().get("home").x());
        assertEquals(2, owned.homes().get("farm").x());
        assertEquals(List.of(at(200)), owned.history());
        assertEquals("Owned", owned.nick());
        assertEquals(1000L, owned.lastKitUse("starter"), "the later kit use is kept");
        assertEquals(300, state.warps().get("Spawn").x());
        assertEquals(7L, state.muteUntil().get(PLAYER));
        assertTrue(state.kit("starter").items().isEmpty());
        // home, /back history, nickname, warp, mute and kit
        assertEquals(6, result.conflicts().size(), result.conflicts().toString());
    }
}
