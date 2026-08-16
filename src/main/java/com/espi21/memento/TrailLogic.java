package com.espi21.memento;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.Vec3;

public final class TrailLogic {

    public static final int SAMPLE_TICKS = 2;
    private static final int SPAN_HEARTBEAT_TICKS = 100;

    private static final int TREASURE_MIN_RANGE = 60;
    private static final int TREASURE_MAX_RANGE = 140;
    private static final int TREASURE_REVEAL = 24;

    private TrailLogic() {}

    public static boolean tracks(ItemStack stack) {
        return !stack.isEmpty() && (stack.isDamageableItem() || stack.is(MementoRegistry.SOUL_COMPASS.get()));
    }

    public static Trail trailOf(ItemStack stack) {
        Trail trail = stack.get(MementoRegistry.trail());
        return trail == null ? Trail.EMPTY : trail;
    }

    private static void put(ItemStack stack, Trail trail) {
        stack.set(MementoRegistry.trail(), trail);
    }

    private static Trail.Mark landmark(Player player, BlockPos pos, int kind) {
        return new Trail.Mark(
                Memento.dimensionId(player.level()),
                pos,
                Optional.of(player.getUUID()),
                kind,
                player.level().getGameTime());
    }

    public static void onPlayerTick(ServerPlayer player) {
        if (player.tickCount % SAMPLE_TICKS != 0) return;

        JourneyStore store = JourneyStore.get(player.level().getServer());
        UUID journey = store.record(player);

        if (player.tickCount % SPAN_HEARTBEAT_TICKS == 0) {
            int length = store.lengthOf(journey);
            for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
                if (tracks(stack)) put(stack, summarise(store, trailOf(stack).rideAlong(journey, length)));
            }
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                ItemStack worn = player.getItemBySlot(slot);
                if (tracks(worn)) put(worn, summarise(store, trailOf(worn).rideAlong(journey, length)));
            }
        }

        ItemStack held = player.getMainHandItem();
        if (tracks(held)) revealTreasure(player, held);
    }

    private static Trail summarise(JourneyStore store, Trail trail) {
        Set<UUID> carriers = new HashSet<>();
        double distance = 0.0;
        for (Trail.Span span : trail.spans()) {
            Journey journey = store.journey(span.journey()).orElse(null);
            if (journey == null) continue;
            journey.owner().ifPresent(carriers::add);
            distance += journey.distanceBetween(span.from(), span.to());
        }
        for (Trail.Mark mark : trail.landmarks()) mark.holder().ifPresent(carriers::add);
        return trail.withStats(carriers.size(), distance);
    }

    public static void onCrafted(Player player, ItemStack stack) {
        if (tracks(stack) && trailOf(stack).isEmpty()) {
            put(stack, trailOf(stack).mark(landmark(player, player.blockPosition(), Trail.ORIGIN)));
        }
    }

    public static void onDeath(ServerPlayer player) {
        GlobalPos death = new GlobalPos(player.level().dimension(), player.blockPosition());
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
            if (!MementoRegistry.survivesDeath(stack)) continue;
            put(stack, trailOf(stack).mark(landmark(player, player.blockPosition(), Trail.DEATH)));
            if (stack.is(MementoRegistry.SOUL_COMPASS.get())) {
                stack.set(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(Optional.of(death), false));
            }
        }
    }

    public static void seedTreasure(ServerLevel level, Vec3 from, ItemStack stack) {
        put(stack, inventTreasureTrail(level, from, level.getRandom()));
    }

    private static Trail inventTreasureTrail(ServerLevel level, Vec3 from, RandomSource random) {
        Optional<UUID> ghost = Optional.of(
                UUID.nameUUIDFromBytes(("memento:ghost:" + random.nextLong()).getBytes()));
        String dimension = Memento.dimensionId(level);

        double angle = random.nextDouble() * Math.PI * 2;
        int range = TREASURE_MIN_RANGE + random.nextInt(TREASURE_MAX_RANGE - TREASURE_MIN_RANGE);
        BlockPos here = BlockPos.containing(from);
        BlockPos target = here.offset((int) (Math.cos(angle) * range), 0, (int) (Math.sin(angle) * range));

        List<Vec3> route = new ArrayList<>();
        int steps = range * 2;
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            double wander = Math.sin(t * Math.PI * 3) * 8.0;
            route.add(new Vec3(
                    target.getX() + (here.getX() - target.getX()) * t + wander,
                    here.getY(),
                    target.getZ() + (here.getZ() - target.getZ()) * t + wander));
        }

        JourneyStore store = JourneyStore.get(level.getServer());
        UUID journeyId = store.remember(dimension, ghost, route, true);
        long now = level.getGameTime();
        return Trail.EMPTY
                .rideWhole(journeyId, store.lengthOf(journeyId))
                .mark(new Trail.Mark(dimension, target, ghost, Trail.ORIGIN, now))
                .mark(new Trail.Mark(dimension, target, ghost, Trail.TREASURE, now));
    }

    private static void revealTreasure(ServerPlayer player, ItemStack stack) {
        Trail trail = trailOf(stack);
        int index = trail.indexOfKind(Trail.TREASURE);
        if (index < 0) return;

        Trail.Mark treasure = trail.landmarks().get(index);
        if (!treasure.dimension().equals(Memento.dimensionId(player.level()))) return;
        BlockPos flat = new BlockPos(treasure.pos().getX(), player.blockPosition().getY(), treasure.pos().getZ());
        if (player.blockPosition().distSqr(flat) > (double) TREASURE_REVEAL * TREASURE_REVEAL) return;

        ServerLevel level = player.level();
        BlockPos ground = level.getHeightmapPos(Heightmap.Types.OCEAN_FLOOR, treasure.pos());
        BlockPos chestPos = ground.below(2 + player.getRandom().nextInt(4));
        if (level.isOutsideBuildHeight(chestPos)) return;

        level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), 3);
        if (level.getBlockEntity(chestPos) instanceof RandomizableContainerBlockEntity chest) {
            chest.setLootTable(BuiltInLootTables.BURIED_TREASURE);
            chest.setLootTableSeed(player.getRandom().nextLong());
        }
        put(stack, trail.replaceMark(index, new Trail.Mark(
                treasure.dimension(), chestPos, treasure.holder(), Trail.SPENT, treasure.time())));
        Memento.LOG.debug("revealed buried memory at {}", chestPos);
    }
}
