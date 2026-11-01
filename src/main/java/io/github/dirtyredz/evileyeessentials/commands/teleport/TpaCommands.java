package io.github.dirtyredz.evileyeessentials.commands.teleport;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import io.github.dirtyredz.evileyeessentials.config.CommandTimer;
import io.github.dirtyredz.evileyeessentials.config.EssentialsSettings;
import io.github.dirtyredz.evileyeessentials.config.Feature;
import io.github.dirtyredz.evileyeessentials.storage.Destination;
import io.github.dirtyredz.evileyeessentials.storage.EssentialsState;
import io.github.dirtyredz.evileyeessentials.teleport.TeleportOutcome;
import io.github.dirtyredz.evileyeessentials.teleport.Teleporter;
import io.github.dirtyredz.evileyeessentials.teleport.TpaRequests;
import io.github.dirtyredz.evileyeessentials.text.Msg;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/**
 * /tpa &lt;player&gt; (go to them) and /tpahere &lt;player&gt; (bring them), answered with /tpaccept or /tpdeny
 * and the request id (the chat links fill it in). The traveller's cooldown is checked when asking and
 * applied when the teleport happens.
 */
public final class TpaCommands {
    private TpaCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, EssentialsSettings settings) {
        if (!settings.isEnabled(Feature.TPA)) {
            return;
        }
        dispatcher.register(Commands.literal("tpa").then(Commands.argument("target", EntityArgument.player())
                .executes(ctx -> request(ctx.getSource().getPlayerOrException(), EntityArgument.getPlayer(ctx, "target"), false))));
        dispatcher.register(Commands.literal("tpahere").then(Commands.argument("target", EntityArgument.player())
                .executes(ctx -> request(ctx.getSource().getPlayerOrException(), EntityArgument.getPlayer(ctx, "target"), true))));
        dispatcher.register(Commands.literal("tpaccept").then(Commands.argument("id", StringArgumentType.string())
                .executes(ctx -> accept(ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "id")))));
        dispatcher.register(Commands.literal("tpdeny").then(Commands.argument("id", StringArgumentType.string())
                .executes(ctx -> deny(ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "id")))));
    }

    static int request(ServerPlayer source, ServerPlayer target, boolean here) {
        if (TpaRequests.exists(source.getUUID(), target.getUUID())) {
            source.displayClientMessage(Msg.TPA_ALREADY_SENT.get(target.getDisplayName()), false);
            return 0;
        }
        ServerPlayer traveller = here ? target : source;
        TeleportOutcome ready = Teleporter.checkCooldown(traveller, CommandTimer.TPA);
        if (!ready.success()) {
            return ready.report(source);
        }
        TpaRequests.Request request = TpaRequests.create(source.getUUID(), target.getUUID(), here);
        MutableComponent ask = here ? Msg.TPA_ASKS_YOU_OVER.get(source.getDisplayName().copy().withStyle(ChatFormatting.YELLOW))
                : Msg.TPA_ASKS_TO_COME.get(source.getDisplayName().copy().withStyle(ChatFormatting.YELLOW));
        MutableComponent links = Msg.TPA_ACCEPT.get().setStyle(link(ChatFormatting.GREEN, "/tpaccept " + request.id(),
                        Msg.TPA_ACCEPT_HOVER.get()))
                .append(" ")
                .append(Msg.TPA_DENY.get().setStyle(link(ChatFormatting.RED, "/tpdeny " + request.id(), Msg.TPA_DENY_HOVER.get())));
        target.displayClientMessage(ask, false);
        target.displayClientMessage(links, false);
        source.displayClientMessage(Msg.TPA_SENT.get(target.getDisplayName()), false);
        return 1;
    }

    static int accept(ServerPlayer answering, String id) {
        TpaRequests.Request request = find(answering, id);
        if (request == null) {
            return 0;
        }
        ServerPlayer traveller = answering.server.getPlayerList().getPlayer(request.traveller());
        ServerPlayer anchor = answering.server.getPlayerList().getPlayer(request.anchor());
        if (traveller == null || anchor == null) {
            answering.displayClientMessage(Msg.TPA_OFFLINE.get().withStyle(ChatFormatting.GOLD), false);
            return 0;
        }
        TeleportOutcome outcome = Teleporter.teleport(traveller, CommandTimer.TPA, p -> Destination.of(anchor));
        if (outcome.success()) {
            TpaRequests.remove(request.id());
        }
        return outcome.report(answering);
    }

    static int deny(ServerPlayer answering, String id) {
        TpaRequests.Request request = find(answering, id);
        if (request == null) {
            return 0;
        }
        TpaRequests.remove(request.id());
        answering.displayClientMessage(Msg.TPA_DENIED.get(), false);
        UUID other = request.source().equals(answering.getUUID()) ? request.target() : request.source();
        ServerPlayer asker = answering.server.getPlayerList().getPlayer(other);
        if (asker != null) {
            asker.displayClientMessage(Msg.TPA_DENIED.get(), false);
        }
        return 1;
    }

    private static TpaRequests.Request find(ServerPlayer answering, String id) {
        UUID requestId = EssentialsState.parseUuid(id);
        TpaRequests.Request request = requestId == null ? null : TpaRequests.get(requestId);
        if (request == null || !request.target().equals(answering.getUUID())) {
            answering.displayClientMessage(Msg.TPA_INVALID.get().withStyle(ChatFormatting.RED), false);
            return null;
        }
        return request;
    }

    private static Style link(ChatFormatting colour, String command, net.minecraft.network.chat.Component hover) {
        return Style.EMPTY.applyFormat(colour).withBold(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, hover));
    }
}
