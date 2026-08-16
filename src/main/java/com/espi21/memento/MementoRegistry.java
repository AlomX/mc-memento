package com.espi21.memento;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class MementoRegistry {

    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Memento.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Memento.MOD_ID);

    private static final DeferredHolder<DataComponentType<?>, DataComponentType<Trail>> TRAIL =
            COMPONENTS.registerComponentType("trail",
                    b -> b.persistent(Trail.CODEC).ignoreSwapAnimation());

    public static final DeferredItem<Item> SOUL_COMPASS =
            ITEMS.registerSimpleItem("soul_compass", props -> props
                    .stacksTo(1)
                    .fireResistant()
                    .component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true));

    public static final ResourceKey<Enchantment> REMEMBRANCE = ResourceKey.create(
            Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath(Memento.MOD_ID, "remembrance"));

    private MementoRegistry() {}

    public static boolean survivesDeath(ItemStack stack) {
        if (stack.is(SOUL_COMPASS.get())) return true;
        ItemEnchantments enchantments = stack.get(DataComponents.ENCHANTMENTS);
        if (enchantments == null) return false;
        for (Holder<Enchantment> enchantment : enchantments.keySet()) {
            if (enchantment.is(REMEMBRANCE)) return true;
        }
        return false;
    }

    public static DataComponentType<Trail> trail() {
        return TRAIL.get();
    }

    private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, Memento.MOD_ID);

    static {
        LOOT_MODIFIERS.register("treasure_shovel", () -> TreasureLootModifier.CODEC);
    }

    /**
     * Registering an item does not put it in the creative menu -- nothing does that implicitly, so
     * without this the Soul Follower exists but can only ever be obtained by crafting it.
     */
    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(SOUL_COMPASS.get());
        }
    }

    public static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
        ITEMS.register(modBus);
        LOOT_MODIFIERS.register(modBus);
        modBus.addListener(MementoRegistry::addToCreativeTab);
    }
}
