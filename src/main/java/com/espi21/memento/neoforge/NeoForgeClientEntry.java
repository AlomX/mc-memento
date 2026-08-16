package com.espi21.memento.neoforge;

//? neoforge {

import com.espi21.memento.Memento;
import com.espi21.memento.TrailNetwork;
import com.espi21.memento.client.TrailParticles;
import com.espi21.memento.client.TrailTooltip;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = Memento.MOD_ID, dist = Dist.CLIENT)
public class NeoForgeClientEntry {
    public NeoForgeClientEntry(IEventBus modBus) {
        Memento.initClient();
        NeoForge.EVENT_BUS.addListener(
                (ClientTickEvent.Post event) -> TrailParticles.tick(Minecraft.getInstance()));
        NeoForge.EVENT_BUS.addListener((ItemTooltipEvent event) -> {
            if (Minecraft.getInstance().level != null) {
                TrailTooltip.append(event.getItemStack(),
                        Minecraft.getInstance().level.getGameTime(), event.getToolTip());
            }
        });
        modBus.addListener((RegisterClientPayloadHandlersEvent event) ->
                event.register(TrailNetwork.Reply.TYPE,
                        (payload, context) -> TrailParticles.accept(payload.strands())));
    }
}
//?}
