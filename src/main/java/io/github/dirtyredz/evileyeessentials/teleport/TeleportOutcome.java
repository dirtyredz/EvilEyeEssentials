package io.github.dirtyredz.evileyeessentials.teleport;

import io.github.dirtyredz.evileyeessentials.text.Durations;
import io.github.dirtyredz.evileyeessentials.text.Msg;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * What happened to a teleport request: done (or scheduled after a warm-up), or refused with the message the
 * player sees. {@link #report} sends that message and returns the command result.
 */
public record TeleportOutcome(boolean success, @Nullable Component message) {
    public static final TeleportOutcome DONE = new TeleportOutcome(true, null);
    public static final TeleportOutcome PREVENTED = failed(Msg.TELEPORT_PREVENTED.get());
    public static final TeleportOutcome NOT_FROM_HERE = failed(Msg.TELEPORT_NOT_FROM_HERE.get());
    public static final TeleportOutcome NOT_TO_THERE = failed(Msg.TELEPORT_NOT_TO_THERE.get());
    public static final TeleportOutcome DIMENSION_MISSING = failed(Msg.DIMENSION_MISSING.get());

    public static TeleportOutcome failed(Component message) {
        return new TeleportOutcome(false, message);
    }

    public static TeleportOutcome cooldown(long remainingMillis) {
        return failed(Msg.TELEPORT_COOLDOWN.get(Durations.prettyMillis(remainingMillis)));
    }

    public int report(ServerPlayer player) {
        if (message != null) {
            player.displayClientMessage(message, false);
        }
        return success ? 1 : 0;
    }
}
