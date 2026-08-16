package com.espi21.memento;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.phys.Vec3;

public final class Journey {

    public static final int MAX_POINTS = 8192;
    public static final int PRECISION = 4;
    private static final int MAX_DELTA = 127;

    public static final Codec<Journey> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("dim").forGetter(Journey::dimension),
            UUIDUtil.CODEC.optionalFieldOf("owner").forGetter(Journey::owner),
            intArray().fieldOf("from").forGetter(Journey::originArray),
            intArray().fieldOf("steps").forGetter(Journey::stepArray),
            Codec.BOOL.optionalFieldOf("terrain", false).forGetter(Journey::followsTerrain)
    ).apply(i, Journey::new));

    private static Codec<int[]> intArray() {
        return Codec.INT_STREAM.xmap(IntStream::toArray, IntStream::of);
    }

    private final String dimension;
    private final Optional<UUID> owner;
    private final int originX, originY, originZ;
    private final IntArrayList steps;
    private final boolean terrain;
    private int endX, endY, endZ;

    private Journey(String dimension, Optional<UUID> owner, int[] origin, int[] steps, boolean terrain) {
        this.dimension = dimension;
        this.owner = owner;
        this.terrain = terrain;
        this.originX = origin[0];
        this.originY = origin[1];
        this.originZ = origin[2];
        this.steps = new IntArrayList(steps);
        this.endX = originX;
        this.endY = originY;
        this.endZ = originZ;
        for (int step : steps) {
            endX += dx(step);
            endY += dy(step);
            endZ += dz(step);
        }
    }

    public Journey(String dimension, Optional<UUID> owner, Vec3 start) {
        this(dimension, owner, start, false);
    }

    public Journey(String dimension, Optional<UUID> owner, Vec3 start, boolean terrain) {
        this(dimension, owner,
                new int[] {quantise(start.x), quantise(start.y), quantise(start.z)}, new int[0], terrain);
    }

    public boolean followsTerrain() {
        return terrain;
    }

    private static int quantise(double value) {
        return (int) Math.round(value * PRECISION);
    }

    private static int pack(int dx, int dy, int dz) {
        return ((dx + 128) << 16) | ((dy + 128) << 8) | (dz + 128);
    }

    private static int dx(int step) {
        return ((step >> 16) & 0xFF) - 128;
    }

    private static int dy(int step) {
        return ((step >> 8) & 0xFF) - 128;
    }

    private static int dz(int step) {
        return (step & 0xFF) - 128;
    }

    public String dimension() {
        return dimension;
    }

    public Optional<UUID> owner() {
        return owner;
    }

    private int[] originArray() {
        return new int[] {originX, originY, originZ};
    }

    private int[] stepArray() {
        return steps.toIntArray();
    }

    public int length() {
        return steps.size() + 1;
    }

    public boolean isFull() {
        return length() >= MAX_POINTS;
    }

    public boolean append(Vec3 pos) {
        if (isFull()) return false;
        int dx = quantise(pos.x) - endX;
        int dy = quantise(pos.y) - endY;
        int dz = quantise(pos.z) - endZ;
        if (dx == 0 && dy == 0 && dz == 0) return true;
        if (Math.abs(dx) > MAX_DELTA || Math.abs(dy) > MAX_DELTA || Math.abs(dz) > MAX_DELTA) return false;
        steps.add(pack(dx, dy, dz));
        endX += dx;
        endY += dy;
        endZ += dz;
        return true;
    }

    public double distanceBetween(int from, int to) {
        List<Vec3> points = range(from, to);
        double total = 0.0;
        for (int i = 0; i + 1 < points.size(); i++) total += points.get(i).distanceTo(points.get(i + 1));
        return total;
    }

    public List<Vec3> range(int from, int to) {
        int start = Math.max(0, from);
        int end = Math.min(to, length());
        List<Vec3> out = new ArrayList<>(Math.max(0, end - start));
        int x = originX, y = originY, z = originZ;
        for (int index = 0; index < end; index++) {
            if (index > 0) {
                int step = steps.getInt(index - 1);
                x += dx(step);
                y += dy(step);
                z += dz(step);
            }
            if (index >= start) {
                out.add(new Vec3((double) x / PRECISION, (double) y / PRECISION, (double) z / PRECISION));
            }
        }
        return out;
    }

    static void selfCheck() {
        Journey journey = new Journey("d", Optional.of(new UUID(3, 4)), new Vec3(10.0, 64.0, -5.0), false);
        List<Vec3> walked = new ArrayList<>();
        walked.add(new Vec3(10.0, 64.0, -5.0));
        for (int i = 1; i <= 40; i++) {
            Vec3 pos = new Vec3(10 + Math.cos(i * 0.15) * 1.5, 64.0, -5 + Math.sin(i * 0.15) * 1.5);
            Vec3 snapped = new Vec3(
                    (double) quantise(pos.x) / PRECISION,
                    (double) quantise(pos.y) / PRECISION,
                    (double) quantise(pos.z) / PRECISION);
            if (!journey.append(pos)) throw new IllegalStateException("circle step would not encode");
            if (!walked.getLast().equals(snapped)) walked.add(snapped);
        }
        List<Vec3> replayed = journey.range(0, journey.length());
        if (!replayed.equals(walked)) {
            throw new IllegalStateException("journey replayed " + replayed.size() + " of " + walked.size() + " points");
        }
        if (journey.append(new Vec3(9000.0, 64.0, 9000.0))) {
            throw new IllegalStateException("a teleport was packed instead of splitting the journey");
        }
    }
}
