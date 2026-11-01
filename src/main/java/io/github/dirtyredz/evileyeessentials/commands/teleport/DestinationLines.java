package io.github.dirtyredz.evileyeessentials.commands.teleport;

import io.github.dirtyredz.evileyeessentials.permissions.PermissionLevels;
import io.github.dirtyredz.evileyeessentials.storage.Destination;
import io.github.dirtyredz.evileyeessentials.storage.NamedDestinations;
import io.github.dirtyredz.evileyeessentials.text.Msg;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.util.Map;

/**
 * "name - 120m away" lines for /listhomes and /listwarps. Operators can click a line to /tp there.
 */
final class DestinationLines {
    private DestinationLines() {
    }

    static void send(CommandSourceStack source, NamedDestinations destinations) {
        if (destinations.isEmpty()) {
            source.sendSuccess(Msg.NONE::get, false);
            return;
        }
        Destination origin = Destination.at(source.getLevel().dimension().location(), BlockPos.containing(source.getPosition()));
        boolean clickable = PermissionLevels.isGamemaster(source);
        for (Map.Entry<String, Destination> entry : destinations.entries().entrySet()) {
            Destination destination = entry.getValue();
            MutableComponent line = Msg.LIST_ENTRY.get(Component.literal(entry.getKey()).withStyle(ChatFormatting.AQUA),
                    destination.distanceFrom(origin));
            if (clickable) {
                line.withStyle(Style.EMPTY
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,
                                "/execute in " + destination.dimension() + " run tp @s " + destination.coordinates()))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Msg.CLICK_TO_TELEPORT.get())));
            }
            source.sendSuccess(() -> line, false);
        }
    }
}
