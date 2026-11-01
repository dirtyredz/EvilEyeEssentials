package io.github.dirtyredz.evileyeessentials.migration.ftb;

import io.github.dirtyredz.evileyeessentials.config.EssentialsSettings;
import net.minecraft.resources.ResourceLocation;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/** Copies the real FTB Essentials fixtures ({@code src/fixtures/ftb}) into throwaway worlds for the tests. */
final class FtbFixtures {
    static final UUID HOME_OWNER = UUID.fromString("90486bf9-1855-4113-8ab9-35ef878c5a5c");
    static final UUID NETHER_PLAYER = UUID.fromString("b876a5c7-bc50-4975-8c9f-5773949ae72b");
    static final Set<ResourceLocation> VANILLA = Set.of(ResourceLocation.withDefaultNamespace("overworld"),
            ResourceLocation.withDefaultNamespace("the_nether"), ResourceLocation.withDefaultNamespace("the_end"));
    static final long NOW = 1_800_000_000_000L;

    private FtbFixtures() {
    }

    /** A fixture path on the test classpath ({@code ftb/...}). */
    static Path resource(String path) {
        URL url = FtbFixtures.class.getClassLoader().getResource("ftb/" + path);
        if (url == null) {
            throw new IllegalStateException("missing fixture ftb/" + path);
        }
        try {
            return Path.of(url.toURI());
        } catch (URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    /** A new world folder under {@code parent} holding a copy of fixture set {@code name}'s {@code ftbessentials}. */
    static Path world(Path parent, String name) throws IOException {
        Path world = Files.createDirectories(parent.resolve("world-" + name));
        Path from = resource(name + "/ftbessentials");
        try (Stream<Path> walk = Files.walk(from)) {
            walk.forEach(path -> {
                try {
                    Path target = world.resolve("ftbessentials").resolve(from.relativize(path).toString());
                    if (Files.isDirectory(path)) {
                        Files.createDirectories(target);
                    } else {
                        Files.copy(path, target);
                    }
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            });
        }
        return world;
    }

    static void write(Path world, String relative, String snbt) throws IOException {
        Path file = world.resolve("ftbessentials").resolve(relative);
        Files.createDirectories(file.getParent());
        Files.writeString(file, snbt, StandardCharsets.UTF_8);
    }

    static FtbImporter.Context context(Set<ResourceLocation> dimensions) {
        return new FtbImporter.Context(dimensions, FtbValidation::structuralProblem,
                id -> Optional.ofNullable(Map.of(HOME_OWNER, "Redz").get(id)), null, EssentialsSettings.DEFAULT, NOW);
    }
}
