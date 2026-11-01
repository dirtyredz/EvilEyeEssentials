package io.github.dirtyredz.evileyeessentials.storage;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * A saved place: dimension, block position and optional facing. Homes, warps, the /back history and the last
 * seen position all use it. Rotations stay absent when they were never recorded, so a teleport then keeps the
 * player's current facing (FTB Essentials does the same).
 */
public record Destination(ResourceLocation dimension, int x, int y, int z, @Nullable Float yRot, @Nullable Float xRot) {

    public static Destination of(Entity entity) {
        BlockPos pos = entity.blockPosition();
        return new Destination(entity.level().dimension().location(), pos.getX(), pos.getY(), pos.getZ(),
                entity.getYRot(), entity.getXRot());
    }

    public static Destination at(ResourceLocation dimension, BlockPos pos) {
        return new Destination(dimension, pos.getX(), pos.getY(), pos.getZ(), null, null);
    }

    public BlockPos pos() {
        return new BlockPos(x, y, z);
    }

    public Destination withPos(BlockPos pos) {
        return new Destination(dimension, pos.getX(), pos.getY(), pos.getZ(), yRot, xRot);
    }

    public CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.putString("dim", dimension.toString());
        tag.putInt("x", x);
        tag.putInt("y", y);
        tag.putInt("z", z);
        if (yRot != null) {
            tag.putFloat("yRot", yRot);
        }
        if (xRot != null) {
            tag.putFloat("xRot", xRot);
        }
        return tag;
    }

    /** Reads {@link #write()}'s layout; returns null when the dimension or a coordinate is missing or invalid. */
    @Nullable
    public static Destination read(CompoundTag tag) {
        ResourceLocation dimension = tag.contains("dim", Tag.TAG_STRING) ? ResourceLocation.tryParse(tag.getString("dim")) : null;
        if (dimension == null || !isInt(tag, "x") || !isInt(tag, "y") || !isInt(tag, "z")) {
            return null;
        }
        Float yRot = tag.contains("yRot", Tag.TAG_FLOAT) ? tag.getFloat("yRot") : null;
        Float xRot = tag.contains("xRot", Tag.TAG_FLOAT) ? tag.getFloat("xRot") : null;
        return new Destination(dimension, tag.getInt("x"), tag.getInt("y"), tag.getInt("z"), yRot, xRot);
    }

    private static boolean isInt(CompoundTag tag, String key) {
        return tag.getTagType(key) == Tag.TAG_INT;
    }

    /** "123m" in the same dimension, otherwise the dimension's name. */
    public String distanceFrom(Destination origin) {
        if (origin.dimension.equals(dimension)) {
            long dx = (long) x - origin.x;
            long dz = (long) z - origin.z;
            return (long) Math.sqrt((double) (dx * dx + dz * dz)) + "m";
        }
        if (dimension.getNamespace().equals("minecraft")) {
            return switch (dimension.getPath()) {
                case "overworld" -> "Overworld";
                case "the_nether" -> "The Nether";
                case "the_end" -> "The End";
                default -> dimension.getPath();
            };
        }
        return dimension.getPath() + " [" + dimension.getNamespace() + "]";
    }

    /** "x y z", usable after /tp. */
    public String coordinates() {
        return String.format(Locale.ROOT, "%d %d %d", x, y, z);
    }
}
