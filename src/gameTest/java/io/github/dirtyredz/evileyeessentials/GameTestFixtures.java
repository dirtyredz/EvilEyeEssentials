package io.github.dirtyredz.evileyeessentials;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Shared GameTest setup: fake players, assertions and command dispatch. */
public final class GameTestFixtures {
    /** 4x3x4 empty template. */
    public static final String EMPTY = "empty";

    private GameTestFixtures() {
    }

    public static void check(boolean condition, String message) {
        if (!condition) {
            throw new GameTestAssertException(message);
        }
    }

    /** A fake server player standing at {@code relative} in the test structure. */
    public static ServerPlayer player(GameTestHelper helper, String name, BlockPos relative) {
        UUID id = UUID.nameUUIDFromBytes(("evileye_essentials:" + name).getBytes(StandardCharsets.UTF_8));
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(id, "ees_" + name));
        BlockPos at = helper.absolutePos(relative);
        player.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0f, 0f);
        return player;
    }

    /** Runs {@code command} (no slash) as {@code player} through the server's dispatcher; returns its result. */
    public static int run(ServerPlayer player, String command) {
        try {
            return player.server.getCommands().getDispatcher().execute(command, player.createCommandSourceStack());
        } catch (CommandSyntaxException e) {
            throw new GameTestAssertException("/" + command + " failed: " + e.getMessage());
        }
    }
}
