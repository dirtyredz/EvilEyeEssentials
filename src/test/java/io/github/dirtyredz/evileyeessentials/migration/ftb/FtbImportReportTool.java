package io.github.dirtyredz.evileyeessentials.migration.ftb;

import io.github.dirtyredz.evileyeessentials.config.EssentialsSettings;
import io.github.dirtyredz.evileyeessentials.storage.AtomicFiles;
import io.github.dirtyredz.evileyeessentials.storage.EssentialsStorage;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Command-line FTB Essentials import for a world folder, used by {@code ./gradlew ftbImportReport} to check a
 * copy of a real world without starting a server. Dimensions come from {@code level.dat}'s world generation
 * settings plus {@code dimensions/}; kit items get the structural check only (no registries). With
 * {@code apply} it performs the import into {@code <world>/evileye_essentials} exactly as the server would.
 * Lives in the test source set, so it never ships in the mod jar.
 */
public final class FtbImportReportTool {
    private FtbImportReportTool() {
    }

    public static void main(String[] args) throws IOException {
        Path world = Path.of(args[0]);
        Path out = Path.of(args[1]);
        Path ftbConfig = args.length > 2 && !args[2].isBlank() ? Path.of(args[2]) : null;
        boolean apply = args.length > 3 && args[3].equals("apply");
        Set<ResourceLocation> dimensions = dimensions(world);
        FtbImporter.Context context = new FtbImporter.Context(dimensions, FtbValidation::structuralProblem,
                id -> Optional.empty(), ftbConfig, EssentialsSettings.DEFAULT, System.currentTimeMillis());
        EssentialsStorage storage = EssentialsStorage.open(world.resolve("evileye_essentials"));
        ImportReport report = FtbImporter.run(world, storage, context, !apply);
        AtomicFiles.writeString(out, report.toJson());
        System.out.println("dimensions known: " + dimensions);
        report.summary().forEach(System.out::println);
        System.out.println("report: " + out);
    }

    static Set<ResourceLocation> dimensions(Path world) throws IOException {
        Set<ResourceLocation> found = new HashSet<>(Set.of(ResourceLocation.withDefaultNamespace("overworld"),
                ResourceLocation.withDefaultNamespace("the_nether"), ResourceLocation.withDefaultNamespace("the_end")));
        Path levelDat = world.resolve("level.dat");
        if (Files.isRegularFile(levelDat)) {
            CompoundTag generated = AtomicFiles.readCompressed(levelDat).getCompound("Data").getCompound("WorldGenSettings")
                    .getCompound("dimensions");
            for (String key : generated.getAllKeys()) {
                ResourceLocation id = ResourceLocation.tryParse(key);
                if (id != null) {
                    found.add(id);
                }
            }
        }
        Path custom = world.resolve("dimensions");
        if (Files.isDirectory(custom)) {
            try (Stream<Path> namespaces = Files.list(custom)) {
                for (Path namespace : namespaces.filter(Files::isDirectory).toList()) {
                    try (Stream<Path> paths = Files.list(namespace)) {
                        paths.filter(Files::isDirectory).forEach(path -> {
                            ResourceLocation id = ResourceLocation.tryBuild(namespace.getFileName().toString(),
                                    path.getFileName().toString());
                            if (id != null) {
                                found.add(id);
                            }
                        });
                    }
                }
            }
        }
        return found;
    }
}
