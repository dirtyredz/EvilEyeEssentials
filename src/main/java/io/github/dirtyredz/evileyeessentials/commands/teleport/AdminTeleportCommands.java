package io.github.dirtyredz.evileyeessentials.commands.teleport;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.dirtyredz.evileyeessentials.config.EssentialsSettings;
import io.github.dirtyredz.evileyeessentials.config.Feature;
import io.github.dirtyredz.evileyeessentials.permissions.EssentialsPermissions;
import io.github.dirtyredz.evileyeessentials.permissions.PermissionLevels;
import io.github.dirtyredz.evileyeessentials.storage.Destination;
import io.github.dirtyredz.evileyeessentials.storage.EssentialsStorage;
import io.github.dirtyredz.evileyeessentials.storage.PlayerRecord;
import io.github.dirtyredz.evileyeessentials.teleport.Teleporter;
import io.github.dirtyredz.evileyeessentials.text.Msg;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.commands.arguments.coordinates.Coordinates;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.UUID;

/**
 * Operator teleports (level 2): /teleport_last &lt;player&gt; (where they are, or were last seen),
 * /tpx &lt;dimension&gt;, /jump onto the looked-at block, and /tp_offline (alias /tpo) which edits an offline
 * player's save file, keeping the previous one as {@code <uuid>.dat_old}.
 */
public final class AdminTeleportCommands {
    private AdminTeleportCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, EssentialsSettings settings) {
        if (settings.isEnabled(Feature.TELEPORT_LAST)) {
            dispatcher.register(Commands.literal("teleport_last")
                    .requires(PermissionLevels.atLeast(PermissionLevels.GAMEMASTER))
                    .then(Commands.argument("player", GameProfileArgument.gameProfile())
                            .executes(ctx -> teleportLast(ctx.getSource().getPlayerOrException(),
                                    GameProfileArgument.getGameProfiles(ctx, "player").iterator().next()))));
        }
        if (settings.isEnabled(Feature.TPX)) {
            dispatcher.register(Commands.literal("tpx")
                    .requires(PermissionLevels.atLeast(PermissionLevels.GAMEMASTER))
                    .then(Commands.argument("dimension", DimensionArgument.dimension())
                            .executes(ctx -> tpx(ctx.getSource().getPlayerOrException(), DimensionArgument.getDimension(ctx, "dimension")))));
        }
        if (settings.isEnabled(Feature.JUMP)) {
            dispatcher.register(Commands.literal("jump")
                    .requires(PermissionLevels.atLeast(PermissionLevels.GAMEMASTER))
                    .executes(ctx -> jump(ctx.getSource())));
        }
        if (settings.isEnabled(Feature.TP_OFFLINE)) {
            LiteralArgumentBuilder<CommandSourceStack> tpOffline = Commands.literal("tp_offline")
                    .requires(PermissionLevels.atLeast(PermissionLevels.GAMEMASTER))
                    .then(Commands.literal("name").then(Commands.argument("player", StringArgumentType.word())
                            .then(Commands.argument("pos", Vec3Argument.vec3())
                                    .executes(ctx -> tpOfflineByName(ctx.getSource(), StringArgumentType.getString(ctx, "player"),
                                            Vec3Argument.getCoordinates(ctx, "pos"))))))
                    .then(Commands.literal("id").then(Commands.argument("player_id", UuidArgument.uuid())
                            .then(Commands.argument("pos", Vec3Argument.vec3())
                                    .executes(ctx -> tpOffline(ctx.getSource(), UuidArgument.getUuid(ctx, "player_id"),
                                            Vec3Argument.getCoordinates(ctx, "pos").getPosition(ctx.getSource()))))));
            var node = dispatcher.register(tpOffline);
            dispatcher.register(Commands.literal("tpo")
                    .requires(PermissionLevels.atLeast(PermissionLevels.GAMEMASTER))
                    .redirect(node));
        }
    }

    static int teleportLast(ServerPlayer player, GameProfile target) {
        ServerPlayer online = player.server.getPlayerList().getPlayer(target.getId());
        Destination destination;
        if (online != null) {
            destination = Destination.of(online);
        } else {
            PlayerRecord record = EssentialsStorage.get().state().player(target.getId());
            if (record == null || record.lastSeen() == null) {
                player.displayClientMessage(Msg.UNKNOWN_PLAYER.get(target.getName()), false);
                return 0;
            }
            destination = record.lastSeen();
        }
        rememberDeparture(player);
        return Teleporter.move(player, destination).report(player);
    }

    static int tpx(ServerPlayer player, ServerLevel level) {
        player.teleportTo(level, player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
        return 1;
    }

    static int jump(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        double reach = player.server.getPlayerList().getViewDistance() * 16.0;
        Vec3 eye = player.getEyePosition(1.0F);
        BlockHitResult hit = player.level().clip(new ClipContext(eye, eye.add(player.getViewVector(1.0F).scale(reach)),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK) {
            source.sendFailure(Msg.NOT_LOOKING_AT_BLOCK.get());
            return 0;
        }
        Level level = player.level();
        BlockPos.MutableBlockPos pos = hit.getBlockPos().above().mutable();
        while (!(open(level, pos.above()) && open(level, pos.above(2))) && pos.getY() < level.getMaxBuildHeight()) {
            pos.move(Direction.UP, 2);
        }
        Vec3 feet = Vec3.atBottomCenterOf(pos);
        player.teleportTo(feet.x, feet.y, feet.z);
        return 1;
    }

    private static boolean open(Level level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    private static int tpOfflineByName(CommandSourceStack source, String name, Coordinates coordinates) {
        Vec3 target = coordinates.getPosition(source);
        MinecraftServer server = source.getServer();
        server.getProfileCache().getAsync(name).whenComplete((profile, error) -> server.executeIfPossible(() -> {
            if (profile != null && profile.isPresent()) {
                tpOffline(source, profile.get().getId(), target);
            } else {
                source.sendFailure(Msg.UNKNOWN_PLAYER.get(name));
            }
        }));
        return 1;
    }

    /** Rewrites the offline player's position and dimension (the command source's) in their save file. */
    static int tpOffline(CommandSourceStack source, UUID id, Vec3 target) {
        MinecraftServer server = source.getServer();
        if (server.getPlayerList().getPlayer(id) != null) {
            source.sendFailure(Msg.TPO_ONLINE.get());
            return 0;
        }
        Path dir = server.getWorldPath(LevelResource.PLAYER_DATA_DIR);
        Path file = dir.resolve(id + ".dat");
        try {
            CompoundTag tag = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
            ListTag pos = new ListTag();
            pos.add(DoubleTag.valueOf(target.x));
            pos.add(DoubleTag.valueOf(target.y));
            pos.add(DoubleTag.valueOf(target.z));
            tag.put("Pos", pos);
            String dimension = source.getLevel().dimension().location().toString();
            tag.putString("Dimension", dimension);
            Path temp = Files.createTempFile(dir, id + "-", ".dat");
            NbtIo.writeCompressed(tag, temp);
            Util.safeReplaceFile(file, temp, dir.resolve(id + ".dat_old"));
            String where = String.format(Locale.ROOT, "[%.2f, %.2f, %.2f]", target.x, target.y, target.z);
            source.sendSuccess(() -> Msg.TPO_MOVED.get(id.toString(), where, dimension), false);
            return 1;
        } catch (IOException e) {
            source.sendFailure(Msg.TPO_FAILED.get(e.getMessage()).withStyle(ChatFormatting.RED));
            return 0;
        }
    }

    /** /teleport_last, like upstream, records the departure in /back but has no cooldown. */
    private static void rememberDeparture(ServerPlayer player) {
        EssentialsStorage storage = EssentialsStorage.get();
        storage.player(player).pushHistory(Destination.at(player.level().dimension().location(), player.blockPosition()),
                EssentialsPermissions.get(player, EssentialsPermissions.BACK_MAX));
        storage.markDirty();
    }
}
