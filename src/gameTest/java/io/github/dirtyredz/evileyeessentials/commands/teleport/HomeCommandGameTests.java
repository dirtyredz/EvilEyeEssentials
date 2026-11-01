package io.github.dirtyredz.evileyeessentials.commands.teleport;

import io.github.dirtyredz.evileyeessentials.EvilEyeEssentials;
import io.github.dirtyredz.evileyeessentials.storage.Destination;
import io.github.dirtyredz.evileyeessentials.storage.EssentialsStorage;
import io.github.dirtyredz.evileyeessentials.storage.PlayerRecord;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static io.github.dirtyredz.evileyeessentials.GameTestFixtures.EMPTY;
import static io.github.dirtyredz.evileyeessentials.GameTestFixtures.check;
import static io.github.dirtyredz.evileyeessentials.GameTestFixtures.player;
import static io.github.dirtyredz.evileyeessentials.GameTestFixtures.run;

/** /sethome, /home and /delhome through the real dispatcher and state. */
@GameTestHolder(EvilEyeEssentials.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HomeCommandGameTests {
    private HomeCommandGameTests() {
    }

    @GameTest(template = EMPTY)
    public static void setHomeTeleportAndDelete(GameTestHelper helper) {
        ServerPlayer player = player(helper, "homes", new BlockPos(1, 1, 1));
        BlockPos home = player.blockPosition();
        check(run(player, "sethome Base Camp") == 1, "/sethome should succeed");
        PlayerRecord record = EssentialsStorage.get().state().player(player.getUUID());
        Destination saved = record.homes().get("base camp");
        check(saved != null && saved.pos().equals(home), "the home should be saved at the player's block: " + saved);

        BlockPos away = helper.absolutePos(new BlockPos(3, 1, 3));
        player.moveTo(away.getX() + 0.5, away.getY(), away.getZ() + 0.5);
        int historyBefore = record.history().size();
        check(run(player, "home BASE CAMP") == 1, "/home should succeed (names are case-insensitive)");
        check(record.history().size() == historyBefore + 1 && record.latestHistory().pos().equals(away),
                "the departure point should be on the /back history");

        check(run(player, "delhome base camp") == 1, "/delhome should succeed");
        check(!record.homes().contains("base camp"), "the home should be gone");
        check(run(player, "home base camp") == 0, "/home to a deleted home should fail");
        helper.succeed();
    }
}
