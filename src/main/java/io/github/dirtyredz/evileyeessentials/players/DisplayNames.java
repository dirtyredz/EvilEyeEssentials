package io.github.dirtyredz.evileyeessentials.players;

import io.github.dirtyredz.evileyeessentials.storage.EssentialsStorage;
import io.github.dirtyredz.evileyeessentials.storage.PlayerRecord;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Nicknames and the recording/streaming mark in chat names and the player list. Everything is decided on the
 * server through NeoForge's name events, so clients need nothing (FTB Essentials sent its own packet).
 */
public final class DisplayNames {
    public static final int MAX_NICK_LENGTH = 30;
    private static final Style RECORDING = Style.EMPTY.withColor(ChatFormatting.RED);
    private static final Style STREAMING = Style.EMPTY.withColor(TextColor.fromRgb(0x9146FF));

    private DisplayNames() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, PlayerEvent.NameFormat.class, DisplayNames::nickname);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, PlayerEvent.NameFormat.class, DisplayNames::recordingMark);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.TabListNameFormat.class, DisplayNames::tabList);
    }

    /** Recomputes the chat and player-list names after a nickname or status change. */
    public static void refresh(ServerPlayer player) {
        player.refreshDisplayName();
        player.refreshTabListName();
    }

    private static void nickname(PlayerEvent.NameFormat event) {
        PlayerRecord record = record(event.getEntity());
        if (record != null && !record.nick().isEmpty()) {
            event.setDisplayname(Component.literal(record.nick()));
        }
    }

    private static void recordingMark(PlayerEvent.NameFormat event) {
        PlayerRecord record = record(event.getEntity());
        if (record != null && record.recording() != PlayerRecord.Recording.NONE) {
            event.setDisplayname(mark(record.recording()).append(event.getDisplayname()));
        }
    }

    private static void tabList(PlayerEvent.TabListNameFormat event) {
        PlayerRecord record = record(event.getEntity());
        if (record == null || (record.nick().isEmpty() && record.recording() == PlayerRecord.Recording.NONE)) {
            return;
        }
        MutableComponent name = Component.empty();
        if (record.recording() != PlayerRecord.Recording.NONE) {
            name.append(mark(record.recording()));
        }
        name.append(record.nick().isEmpty() ? event.getEntity().getGameProfile().getName() : record.nick());
        event.setDisplayName(name);
    }

    private static MutableComponent mark(PlayerRecord.Recording recording) {
        return Component.literal("⏺ ").withStyle(recording == PlayerRecord.Recording.STREAMING ? STREAMING : RECORDING);
    }

    @Nullable
    private static PlayerRecord record(net.minecraft.world.entity.player.Player player) {
        if (!(player instanceof ServerPlayer) || !EssentialsStorage.isLoaded()) {
            return null;
        }
        return EssentialsStorage.get().state().player(player.getUUID());
    }
}
