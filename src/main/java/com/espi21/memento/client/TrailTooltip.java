package com.espi21.memento.client;

import com.espi21.memento.MementoRegistry;
import com.espi21.memento.Trail;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public final class TrailTooltip {

    private static final long TICKS_PER_DAY = 24_000L;

    private TrailTooltip() {}

    public static void append(ItemStack stack, long gameTime, List<Component> lines) {
        Trail trail = stack.get(MementoRegistry.trail());
        if (trail == null || trail.isEmpty()) return;

        if (trail.distance() > 1.0) {
            lines.add(Component.translatable("tooltip.memento.travelled", distance(trail.distance()))
                    .withStyle(ChatFormatting.GRAY));
        }
        if (trail.carriers() > 1) {
            lines.add(Component.translatable("tooltip.memento.carriers", trail.carriers())
                    .withStyle(ChatFormatting.GRAY));
        }

        int origin = trail.indexOfKind(Trail.ORIGIN);
        if (origin >= 0) {
            long age = gameTime - trail.landmarks().get(origin).time();
            lines.add(Component.translatable("tooltip.memento.made", age(age)).withStyle(ChatFormatting.DARK_GRAY));
        }
        if (trail.indexOfKind(Trail.DEATH) >= 0) {
            lines.add(Component.translatable("tooltip.memento.died").withStyle(ChatFormatting.DARK_AQUA));
        }
        if (trail.indexOfKind(Trail.TREASURE) >= 0) {
            lines.add(Component.translatable("tooltip.memento.secret").withStyle(ChatFormatting.GOLD));
        }
    }

    private static String distance(double blocks) {
        return blocks >= 1000 ? String.format("%.1f km", blocks / 1000.0) : String.format("%.0f m", blocks);
    }

    private static String age(long ticks) {
        long days = ticks / TICKS_PER_DAY;
        if (days >= 1) return days + (days == 1 ? " day" : " days");
        long minutes = ticks / 1200L;
        return minutes <= 1 ? "moments" : minutes + " minutes";
    }
}
