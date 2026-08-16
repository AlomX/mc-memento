package com.espi21.memento;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

public class TreasureLootModifier extends LootModifier {

    public static final MapCodec<TreasureLootModifier> CODEC = RecordCodecBuilder.mapCodec(i ->
            codecStart(i).and(com.mojang.serialization.Codec.FLOAT.fieldOf("chance")
                    .forGetter(m -> m.chance)).apply(i, TreasureLootModifier::new));

    private final float chance;

    public TreasureLootModifier(LootItemCondition[] conditions, int priority, float chance) {
        super(conditions, priority);
        this.chance = chance;
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) return loot;
        Vec3 origin = context.getOptionalParameter(LootContextParams.ORIGIN);
        if (origin == null) return loot;

        for (ItemStack stack : loot) {
            if (!stack.is(ItemTags.SHOVELS) && !stack.is(ItemTags.PICKAXES)) continue;
            if (!TrailLogic.trailOf(stack).isEmpty()) continue;
            if (context.getRandom().nextFloat() >= chance) continue;
            TrailLogic.seedTreasure(level, origin, stack);
        }
        return loot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
