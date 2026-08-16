package com.espi21.memento;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public final class TrailNetwork {

    private static final int WIRE_LIMIT = 80_000;

    private TrailNetwork() {}

    public record Request() implements CustomPacketPayload {
        public static final Type<Request> TYPE =
                new Type<>(Identifier.fromNamespaceAndPath(Memento.MOD_ID, "request_trail"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> STREAM_CODEC =
                StreamCodec.unit(new Request());

        @Override
        public Type<Request> type() {
            return TYPE;
        }
    }

    public record Strand(int color, List<Vec3> points) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Strand> STREAM_CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.INT, Strand::color,
                        Vec3.STREAM_CODEC.apply(ByteBufCodecs.list(WIRE_LIMIT)), Strand::points,
                        Strand::new);
    }

    public record Reply(List<Strand> strands) implements CustomPacketPayload {
        public static final Type<Reply> TYPE =
                new Type<>(Identifier.fromNamespaceAndPath(Memento.MOD_ID, "trail_points"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Reply> STREAM_CODEC =
                StreamCodec.composite(
                        Strand.STREAM_CODEC.apply(ByteBufCodecs.list(Trail.MAX_SPANS * 4)), Reply::strands,
                        Reply::new);

        @Override
        public Type<Reply> type() {
            return TYPE;
        }
    }

    public static void serve(ServerPlayer player) {
        ItemStack held = player.getMainHandItem();
        if (!TrailLogic.tracks(held)) {
            PacketDistributor.sendToPlayer(player, new Reply(List.of()));
            return;
        }

        Trail trail = TrailLogic.trailOf(held);
        JourneyStore store = JourneyStore.get(player.level().getServer());
        String dimension = Memento.dimensionId(player.level());
        Vec3 eye = player.position();
        UUID self = player.getUUID();

        double viewRange = MementoConfig.viewRange();
        List<Strand> strands = new ArrayList<>();
        int budget = Math.min(MementoConfig.maxPoints(), WIRE_LIMIT);

        List<Trail.Span> newestFirst = new ArrayList<>(trail.spans());
        Collections.reverse(newestFirst);

        for (Trail.Span span : newestFirst) {
            if (budget <= 0) break;
            Journey journey = store.journey(span.journey()).orElse(null);
            if (journey == null || !journey.dimension().equals(dimension)) continue;

            int color = colorFor(journey.owner(), self);
            List<Vec3> points = journey.range(span.from(), span.to());
            if (journey.followsTerrain()) points = ontoGround(player.level(), points);
            if (points.size() > budget) points = points.subList(points.size() - budget, points.size());

            List<Vec3> run = new ArrayList<>();
            for (Vec3 point : points) {
                if (point.distanceToSqr(eye) <= viewRange * viewRange && budget > 0) {
                    run.add(point);
                    budget--;
                } else if (!run.isEmpty()) {
                    strands.add(new Strand(color, List.copyOf(run)));
                    run.clear();
                }
            }
            if (!run.isEmpty()) strands.add(new Strand(color, List.copyOf(run)));
        }

        PacketDistributor.sendToPlayer(player, new Reply(List.copyOf(strands)));
    }

    private static List<Vec3> ontoGround(ServerLevel level, List<Vec3> points) {
        List<Vec3> grounded = new ArrayList<>(points.size());
        for (Vec3 point : points) {
            BlockPos at = BlockPos.containing(point);
            if (!level.hasChunkAt(at)) continue;
            int ground = level.getHeight(Heightmap.Types.OCEAN_FLOOR, at.getX(), at.getZ());
            grounded.add(new Vec3(point.x, ground + 1.0, point.z));
        }
        return grounded;
    }

    private static int colorFor(Optional<UUID> owner, UUID self) {
        UUID holder = owner.orElse(null);
        if (holder == null || holder.equals(self)) return 0xFFFFFF;
        float hue = (Math.abs(holder.hashCode()) % 360) / 360f;
        return java.awt.Color.HSBtoRGB(hue, 0.85f, 1.0f) & 0xFFFFFF;
    }
}
