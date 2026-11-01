package io.github.dirtyredz.evileyeessentials.teleport;

import net.minecraft.resources.ResourceLocation;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A dimension list from the config: exact ids ({@code minecraft:the_end}) and whole namespaces
 * ({@code somemod:*}). Built once per settings snapshot and matched by set lookup.
 */
public final class DimensionRules {
    private final Set<ResourceLocation> ids = new HashSet<>();
    private final Set<String> namespaces = new HashSet<>();

    public DimensionRules(List<String> patterns) {
        for (String pattern : patterns) {
            String value = pattern.strip();
            if (value.endsWith(":*")) {
                namespaces.add(value.substring(0, value.length() - 2));
            } else {
                ResourceLocation id = ResourceLocation.tryParse(value);
                if (id != null) {
                    ids.add(id);
                }
            }
        }
    }

    public boolean isEmpty() {
        return ids.isEmpty() && namespaces.isEmpty();
    }

    public boolean matches(ResourceLocation dimension) {
        return ids.contains(dimension) || namespaces.contains(dimension.getNamespace());
    }
}
