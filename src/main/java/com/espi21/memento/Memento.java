package com.espi21.memento;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Memento {
    public static final String MOD_ID = "memento";
    public static final Logger LOG = LoggerFactory.getLogger(MOD_ID);

    public static final String LOADER =
            //? fabric {
            /*"fabric";
            *///?} neoforge {
            "neoforge";
            //?}

    private Memento() {}

    public static String dimensionId(net.minecraft.world.level.Level level) {
        return level.dimension().identifier().toString();
    }

    public static void init() {
        Trail.selfCheck();
        LOG.info("{} starting on {}", MOD_ID, LOADER);
    }

    public static void initClient() {
        LOG.info("{} client starting", MOD_ID);
    }
}
