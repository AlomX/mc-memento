package com.espi21.memento.client;

import com.espi21.memento.Memento;
import com.espi21.memento.MementoConfig;
import com.espi21.memento.MementoRegistry;
import com.espi21.memento.Trail;
import com.espi21.memento.TrailLogic;
import com.espi21.memento.TrailNetwork;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

public final class TrailParticles {

    private static final int DRAW_EVERY = 4;
    private static final int REFRESH_TICKS = 20;

    private static volatile List<TrailNetwork.Strand> cached = List.of();
    private static int requestedAt = -REFRESH_TICKS;

    private TrailParticles() {}

    public static void accept(List<TrailNetwork.Strand> strands) {
        cached = strands;
    }

    public static void tick(Minecraft mc) {
        Player player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null) return;

        if (!player.isShiftKeyDown()) {
            cached = List.of();
            requestedAt = -REFRESH_TICKS;
            return;
        }

        ItemStack held = player.getMainHandItem();
        if (!TrailLogic.tracks(held)) return;

        if (player.tickCount - requestedAt >= REFRESH_TICKS) {
            requestedAt = player.tickCount;
            ClientPacketDistributor.sendToServer(new TrailNetwork.Request());
        }
        if (player.tickCount % DRAW_EVERY != 0) return;

        int budget = MementoConfig.maxDots();
        double spacing = MementoConfig.spacing();
        for (TrailNetwork.Strand strand : cached) {
            if (budget <= 0) break;
            DustParticleOptions dust = new DustParticleOptions(strand.color(), 0.7f);
            List<Vec3> points = strand.points();
            for (int i = 0; i + 1 < points.size() && budget > 0; i++) {
                budget -= draw(level, dust, points.get(i), points.get(i + 1), budget, spacing);
            }
        }

        drawGhosts(level, player.tickCount);

        Trail trail = held.get(MementoRegistry.trail());
        if (trail == null) return;
        String dimension = Memento.dimensionId(level);
        for (Trail.Mark mark : trail.landmarks()) {
            if (!mark.dimension().equals(dimension)) continue;
            Vec3 at = center(mark.pos());
            double range = MementoConfig.viewRange();
            if (at.distanceToSqr(player.position()) > range * range) continue;
            level.addParticle(landmark(mark.kind()), at.x, at.y, at.z, 0, 0, 0);
        }
    }

    private static void drawGhosts(ClientLevel level, int tick) {
        double spacing = MementoConfig.ghostSpacing();
        if (spacing <= 0) return;
        double speed = MementoConfig.ghostSpeed();

        for (TrailNetwork.Strand strand : cached) {
            List<Vec3> points = strand.points();
            if (points.size() < 2) continue;

            double length = 0.0;
            for (int i = 0; i + 1 < points.size(); i++) length += points.get(i).distanceTo(points.get(i + 1));
            if (length < spacing) continue;

            double head = (tick / 20.0 * speed) % spacing;
            for (double along = head; along < length; along += spacing) {
                Vec3 at = pointAlong(points, along);
                if (at != null) level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y + 0.2, at.z, 0, 0.01, 0);
            }
        }
    }

    private static Vec3 pointAlong(List<Vec3> points, double target) {
        double walked = 0.0;
        for (int i = 0; i + 1 < points.size(); i++) {
            double leg = points.get(i).distanceTo(points.get(i + 1));
            if (walked + leg >= target) {
                double into = leg <= 1.0e-6 ? 0.0 : (target - walked) / leg;
                return points.get(i).lerp(points.get(i + 1), into);
            }
            walked += leg;
        }
        return null;
    }

    private static Vec3 center(BlockPos pos) {
        return new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
    }

    private static int draw(ClientLevel level, DustParticleOptions dust, Vec3 from, Vec3 to, int budget, double spacing) {
        int steps = (int) (from.distanceTo(to) / spacing);
        int used = 0;
        for (int s = 0; s <= steps && used < budget; s++) {
            Vec3 at = steps == 0 ? from : from.lerp(to, s / (double) steps);
            level.addParticle(dust, at.x, at.y + 0.1, at.z, 0, 0, 0);
            used++;
        }
        return used;
    }

    private static ParticleOptions landmark(int kind) {
        return switch (kind) {
            case Trail.ORIGIN -> ParticleTypes.HAPPY_VILLAGER;
            case Trail.DEATH -> ParticleTypes.SOUL;
            case Trail.TREASURE -> ParticleTypes.ENCHANT;
            default -> ParticleTypes.END_ROD;
        };
    }
}
