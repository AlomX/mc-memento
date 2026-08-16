package com.espi21.memento;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class MementoConfig {

    public static final ModConfigSpec SPEC;

    private static final ModConfigSpec.IntValue MAX_DOTS;
    private static final ModConfigSpec.IntValue MAX_POINTS;
    private static final ModConfigSpec.DoubleValue VIEW_RANGE;
    private static final ModConfigSpec.DoubleValue SPACING;
    private static final ModConfigSpec.DoubleValue GHOST_SPACING;
    private static final ModConfigSpec.DoubleValue GHOST_SPEED;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.comment("How much of an item's history to show when you sneak with it.").push("display");

        MAX_DOTS = builder
                .comment(
                        "Particles drawn per burst. 0 means no limit: the entire history in range is drawn.",
                        "Lower this if a very old tool costs you frames. Points are drawn newest-first,",
                        "so a limit trims the oldest history rather than the path you just walked.")
                .defineInRange("maxParticles", 0, 0, 1_000_000);

        MAX_POINTS = builder
                .comment(
                        "Points the server will send in one reply. 0 means no limit.",
                        "This is a network safety valve, not a display setting - a reply carrying more than",
                        "roughly 80000 points approaches Minecraft's maximum packet size and will fail to send.")
                .defineInRange("maxPointsPerReply", 0, 0, 1_000_000);

        VIEW_RANGE = builder
                .comment("How far from you, in blocks, remembered path is drawn.")
                .defineInRange("viewRange", 96.0, 16.0, 512.0);

        SPACING = builder
                .comment(
                        "Blocks between particles along the path. Recorded points are about a tenth of a",
                        "block apart when walking, so below that this stops adding detail.")
                .defineInRange("spacing", 0.5, 0.05, 4.0);

        GHOST_SPACING = builder
                .comment(
                        "Blocks between the motes that retrace the path. 0 turns the replay off and",
                        "leaves only the static dotted line.")
                .defineInRange("ghostSpacing", 24.0, 0.0, 256.0);

        GHOST_SPEED = builder
                .comment("How fast the motes retrace the path, in blocks per second.")
                .defineInRange("ghostSpeed", 4.0, 0.5, 40.0);

        builder.pop();
        SPEC = builder.build();
    }

    private MementoConfig() {}

    public static int maxDots() {
        return unlimited(MAX_DOTS.get());
    }

    public static int maxPoints() {
        return unlimited(MAX_POINTS.get());
    }

    public static double viewRange() {
        return VIEW_RANGE.get();
    }

    public static double spacing() {
        return SPACING.get();
    }

    public static double ghostSpacing() {
        return GHOST_SPACING.get();
    }

    public static double ghostSpeed() {
        return GHOST_SPEED.get();
    }

    private static int unlimited(int configured) {
        return configured <= 0 ? Integer.MAX_VALUE : configured;
    }
}
