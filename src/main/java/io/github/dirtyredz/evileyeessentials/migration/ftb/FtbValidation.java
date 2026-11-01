package io.github.dirtyredz.evileyeessentials.migration.ftb;

import io.github.dirtyredz.evileyeessentials.storage.Destination;
import io.github.dirtyredz.evileyeessentials.storage.KitDefinition;
import io.github.dirtyredz.evileyeessentials.storage.PlayerRecord;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Checks an {@link FtbConversion.ImportBatch} against the running server before anything is written. A
 * destination in a dimension the server does not have, or a kit item the server cannot rebuild, blocks the
 * whole import: nothing is imported until the dimension's mod (or the item's) is back, so nothing is lost.
 */
public final class FtbValidation {
    private FtbValidation() {
    }

    /** Decides whether a stored kit item can be rebuilt; returns the problem, or null when it can. */
    @FunctionalInterface
    public interface ItemCheck {
        @Nullable
        String problem(CompoundTag item);
    }

    /**
     * Item check without registries: rejects the 1.20 item layout ({@code Count}/{@code tag}), which the 1.21.1
     * reader would load as a single item without its data, and items without an id.
     */
    @Nullable
    public static String structuralProblem(CompoundTag item) {
        if (item.contains("Count") || item.contains("tag")) {
            return "uses the 1.20 item layout (Count/tag), which would load as one plain item";
        }
        if (!item.contains("id", Tag.TAG_STRING) || ResourceLocation.tryParse(item.getString("id")) == null) {
            return "has no valid item id";
        }
        return null;
    }

    /** Every blocking problem, grouped: missing dimensions first (with where they are used), then kit items. */
    public static List<String> blockingProblems(FtbConversion.ImportBatch batch, Set<ResourceLocation> dimensions, ItemCheck items) {
        Map<ResourceLocation, List<String>> missing = new TreeMap<>();
        batch.players().forEach((id, record) -> checkPlayer(id, record, dimensions, missing));
        batch.warps().entries().forEach((name, destination) -> check(destination, "warps." + name, dimensions, missing));
        List<String> problems = new ArrayList<>();
        missing.forEach((dimension, uses) -> problems.add("missing dimension " + dimension + " (" + uses.size()
                + " record(s): " + String.join(", ", uses.subList(0, Math.min(5, uses.size())))
                + (uses.size() > 5 ? ", ..." : "") + ")"));
        for (KitDefinition kit : batch.kits().values()) {
            for (int i = 0; i < kit.items().size(); i++) {
                String problem = items.problem(kit.items().get(i));
                if (problem != null) {
                    problems.add("kit " + kit.name() + " item " + (i + 1) + " " + problem + ": " + kit.items().get(i));
                }
            }
        }
        return problems;
    }

    private static void checkPlayer(UUID id, PlayerRecord record, Set<ResourceLocation> dimensions,
                                    Map<ResourceLocation, List<String>> missing) {
        String file = "playerdata/" + id + ".snbt";
        record.homes().entries().forEach((name, destination) -> check(destination, file + " homes." + name, dimensions, missing));
        List<Destination> history = record.history();
        for (int i = 0; i < history.size(); i++) {
            check(history.get(i), file + " teleport_history[" + i + "]", dimensions, missing);
        }
        if (record.lastSeen() != null) {
            check(record.lastSeen(), file + " last_seen", dimensions, missing);
        }
    }

    private static void check(Destination destination, String where, Set<ResourceLocation> dimensions,
                              Map<ResourceLocation, List<String>> missing) {
        if (!dimensions.contains(destination.dimension())) {
            missing.computeIfAbsent(destination.dimension(), d -> new ArrayList<>()).add(where);
        }
    }
}
