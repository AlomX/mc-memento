package com.espi21.memento;

import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

public final class JourneyStore extends SavedData {

    private static final SavedDataType<JourneyStore> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(Memento.MOD_ID, "journeys"),
            JourneyStore::new,
            codec(),
            null);

    private static final int MAX_JOURNEYS = 2048;

    private final Map<UUID, Journey> journeys = new LinkedHashMap<>();
    private final Map<UUID, UUID> active = new HashMap<>();

    private JourneyStore() {}

    private static Codec<JourneyStore> codec() {
        return Codec.unboundedMap(UUIDUtil.STRING_CODEC, Journey.CODEC).xmap(
                saved -> {
                    JourneyStore store = new JourneyStore();
                    store.journeys.putAll(saved);
                    return store;
                },
                store -> store.journeys);
    }

    public static JourneyStore get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public Optional<Journey> journey(UUID id) {
        return Optional.ofNullable(journeys.get(id));
    }

    public UUID record(ServerPlayer player) {
        String dimension = Memento.dimensionId(player.level());
        UUID playerId = player.getUUID();
        UUID currentId = active.get(playerId);
        Journey current = currentId == null ? null : journeys.get(currentId);

        if (current != null && current.dimension().equals(dimension) && current.append(player.position())) {
            setDirty();
            return currentId;
        }

        UUID freshId = UUID.randomUUID();
        Journey fresh = new Journey(dimension, Optional.of(playerId), player.position());
        journeys.put(freshId, fresh);
        active.put(playerId, freshId);
        evictOldest();
        setDirty();
        return freshId;
    }

    public UUID remember(String dimension, Optional<UUID> owner,
            java.util.List<net.minecraft.world.phys.Vec3> route, boolean followTerrain) {
        UUID id = UUID.randomUUID();
        Journey journey = new Journey(dimension, owner, route.getFirst(), followTerrain);
        for (int i = 1; i < route.size(); i++) journey.append(route.get(i));
        journeys.put(id, journey);
        evictOldest();
        setDirty();
        return id;
    }

    public int lengthOf(UUID id) {
        Journey journey = journeys.get(id);
        return journey == null ? 0 : journey.length();
    }

    public void forget(UUID player) {
        active.remove(player);
    }

    private void evictOldest() {
        while (journeys.size() > MAX_JOURNEYS) {
            UUID oldest = journeys.keySet().iterator().next();
            journeys.remove(oldest);
            active.values().remove(oldest);
        }
    }
}
