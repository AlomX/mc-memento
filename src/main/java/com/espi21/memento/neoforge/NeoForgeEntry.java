package com.espi21.memento.neoforge;

//? neoforge {

import com.espi21.memento.Memento;
import com.espi21.memento.MementoCommand;
import com.espi21.memento.MementoConfig;
import com.espi21.memento.MementoRegistry;
import com.espi21.memento.JourneyStore;
import com.espi21.memento.TrailLogic;
import com.espi21.memento.TrailNetwork;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@Mod(Memento.MOD_ID)
public class NeoForgeEntry {

    private static final Map<UUID, List<ItemStack>> HELD_THROUGH_DEATH = new HashMap<>();

    public NeoForgeEntry(IEventBus modBus, ModContainer container) {
        MementoRegistry.register(modBus);
        container.registerConfig(ModConfig.Type.COMMON, MementoConfig.SPEC);
        Memento.init();

        IEventBus game = NeoForge.EVENT_BUS;
        game.addListener(NeoForgeEntry::onPlayerTick);
        game.addListener(NeoForgeEntry::onCrafted);
        game.addListener(NeoForgeEntry::onDeath);
        game.addListener(NeoForgeEntry::onDrops);
        game.addListener(NeoForgeEntry::onClone);
        game.addListener(NeoForgeEntry::onLoggedOut);
        game.addListener((RegisterCommandsEvent event) -> MementoCommand.register(event.getDispatcher()));
        modBus.addListener(NeoForgeEntry::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar(Memento.MOD_ID)
                .playToServer(TrailNetwork.Request.TYPE, TrailNetwork.Request.STREAM_CODEC,
                        (payload, context) -> {
                            if (context.player() instanceof ServerPlayer player) TrailNetwork.serve(player);
                        })
                .playToClient(TrailNetwork.Reply.TYPE, TrailNetwork.Reply.STREAM_CODEC);
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            TrailLogic.onPlayerTick(player);
        }
    }

    private static void onCrafted(PlayerEvent.ItemCraftedEvent event) {
        if (!event.getEntity().level().isClientSide()) {
            TrailLogic.onCrafted(event.getEntity(), event.getCrafting());
        }
    }

    private static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            TrailLogic.onDeath(player);
        }
    }

    private static void onDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        List<ItemStack> kept = new ArrayList<>();
        event.getDrops().removeIf(entity -> {
            if (!MementoRegistry.survivesDeath(entity.getItem())) return false;
            kept.add(entity.getItem());
            return true;
        });
        if (!kept.isEmpty()) HELD_THROUGH_DEATH.put(player.getUUID(), kept);
    }

    private static void onClone(PlayerEvent.Clone event) {
        if (!event.isWasDeath()) return;
        List<ItemStack> kept = HELD_THROUGH_DEATH.remove(event.getOriginal().getUUID());
        if (kept == null) return;
        for (ItemStack stack : kept) {
            event.getEntity().getInventory().placeItemBackInInventory(stack);
        }
    }

    private static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            JourneyStore.get(player.level().getServer()).forget(player.getUUID());
        }
    }

}
//?}
