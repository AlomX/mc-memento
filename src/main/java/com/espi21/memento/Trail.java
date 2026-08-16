package com.espi21.memento;

import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;

public record Trail(List<Span> spans, List<Mark> landmarks, int carriers, double distance) {

    public Trail(List<Span> spans, List<Mark> landmarks) {
        this(spans, landmarks, 0, 0.0);
    }

    public static final int ORIGIN = 1;
    public static final int DEATH = 2;
    public static final int TREASURE = 3;
    public static final int SPENT = 4;

    public static final int MAX_SPANS = 256;
    public static final int MAX_LANDMARKS = 32;

    public static final Trail EMPTY = new Trail(List.of(), List.of());

    public record Span(UUID journey, int from, int to) {
        public static final Codec<Span> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("journey").forGetter(Span::journey),
                Codec.INT.fieldOf("from").forGetter(Span::from),
                Codec.INT.fieldOf("to").forGetter(Span::to)
        ).apply(i, Span::new));
    }

    public record Mark(String dimension, BlockPos pos, Optional<UUID> holder, int kind, long time) {
        public static final Codec<Mark> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("dim").forGetter(Mark::dimension),
                BlockPos.CODEC.fieldOf("pos").forGetter(Mark::pos),
                UUIDUtil.CODEC.optionalFieldOf("holder").forGetter(Mark::holder),
                Codec.INT.fieldOf("kind").forGetter(Mark::kind),
                Codec.LONG.fieldOf("time").forGetter(Mark::time)
        ).apply(i, Mark::new));
    }

    private static final Codec<Trail> FULL_CODEC = RecordCodecBuilder.create(i -> i.group(
            Span.CODEC.listOf().optionalFieldOf("spans", List.of()).forGetter(Trail::spans),
            Mark.CODEC.listOf().optionalFieldOf("marks", List.of()).forGetter(Trail::landmarks),
            Codec.INT.optionalFieldOf("carriers", 0).forGetter(Trail::carriers),
            Codec.DOUBLE.optionalFieldOf("distance", 0.0).forGetter(Trail::distance)
    ).apply(i, Trail::new));

    private static final Codec<Trail> V1_CODEC =
            Mark.CODEC.listOf().xmap(marks -> new Trail(List.of(), keepNamed(marks)), Trail::landmarks);

    public static final Codec<Trail> CODEC = Codec.withAlternative(FULL_CODEC, V1_CODEC);

    private static List<Mark> keepNamed(List<Mark> marks) {
        return marks.stream().filter(mark -> mark.kind() != 0).toList();
    }

    public boolean isEmpty() {
        return spans.isEmpty() && landmarks.isEmpty();
    }

    public Trail rideAlong(UUID journey, int length) {
        if (!spans.isEmpty()) {
            Span last = spans.getLast();
            if (last.journey().equals(journey)) {
                if (last.to() == length) return this;
                List<Span> grown = new ArrayList<>(spans);
                grown.set(grown.size() - 1, new Span(journey, last.from(), length));
                return new Trail(List.copyOf(grown), landmarks, carriers, distance);
            }
        }
        List<Span> grown = new ArrayList<>(spans);
        grown.add(new Span(journey, Math.max(0, length - 1), length));
        while (grown.size() > MAX_SPANS) grown.removeFirst();
        return new Trail(List.copyOf(grown), landmarks, carriers, distance);
    }

    public Trail rideWhole(UUID journey, int length) {
        List<Span> grown = new ArrayList<>(spans);
        grown.add(new Span(journey, 0, length));
        while (grown.size() > MAX_SPANS) grown.removeFirst();
        return new Trail(List.copyOf(grown), landmarks, carriers, distance);
    }

    public Trail mark(Mark mark) {
        List<Mark> next = new ArrayList<>(landmarks);
        next.add(mark);
        while (next.size() > MAX_LANDMARKS) {
            int victim = next.getFirst().kind() == ORIGIN && next.size() > 1 ? 1 : 0;
            next.remove(victim);
        }
        return new Trail(spans, List.copyOf(next), carriers, distance);
    }

    public Trail replaceMark(int index, Mark mark) {
        List<Mark> next = new ArrayList<>(landmarks);
        next.set(index, mark);
        return new Trail(spans, List.copyOf(next), carriers, distance);
    }

    public Trail withStats(int carriers, double distance) {
        return new Trail(spans, landmarks, carriers, distance);
    }

    public int indexOfKind(int kind) {
        for (int i = 0; i < landmarks.size(); i++) {
            if (landmarks.get(i).kind() == kind) return i;
        }
        return -1;
    }

    public static void selfCheck() {
        Journey.selfCheck();

        UUID journey = new UUID(7, 8);
        Trail trail = EMPTY.rideAlong(journey, 10).rideAlong(journey, 25);
        if (trail.spans().size() != 1) throw new IllegalStateException("riding one journey made two spans");
        if (trail.spans().getFirst().to() != 25) throw new IllegalStateException("span did not grow");
        Trail moved = trail.rideAlong(new UUID(9, 9), 4);
        if (moved.spans().size() != 2) throw new IllegalStateException("a new journey did not open a span");

        Optional<UUID> who = Optional.of(new UUID(1, 2));
        List<Mark> legacyMarks = List.of(
                new Mark("d", new BlockPos(1, 64, 1), who, ORIGIN, 0L),
                new Mark("d", new BlockPos(4, 64, 1), who, 0, 1L));

        Trail fromV1 = CODEC.parse(JsonOps.INSTANCE,
                Mark.CODEC.listOf().encodeStart(JsonOps.INSTANCE, legacyMarks).getOrThrow()).getOrThrow();
        if (fromV1.landmarks().size() != 1 || fromV1.landmarks().getFirst().kind() != ORIGIN) {
            throw new IllegalStateException("v1 trail did not migrate: " + fromV1.landmarks());
        }

        JsonElement v2 = JsonOps.INSTANCE.createMap(java.util.Map.of(
                JsonOps.INSTANCE.createString("legs"), JsonOps.INSTANCE.emptyList(),
                JsonOps.INSTANCE.createString("marks"),
                Mark.CODEC.listOf().encodeStart(JsonOps.INSTANCE, legacyMarks).getOrThrow()));
        Trail fromV2 = CODEC.parse(JsonOps.INSTANCE, v2).getOrThrow();
        if (fromV2.landmarks().size() != legacyMarks.size()) {
            throw new IllegalStateException("v2 trail did not survive: " + fromV2.landmarks());
        }

        Trail reparsed = CODEC.parse(JsonOps.INSTANCE,
                CODEC.encodeStart(JsonOps.INSTANCE, moved).getOrThrow()).getOrThrow();
        if (!reparsed.equals(moved)) throw new IllegalStateException("trail does not survive its own codec");
    }
}
