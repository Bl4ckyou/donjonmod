package com.dungeonmod;

import net.minecraft.Bootstrap;
import net.minecraft.SharedConstants;

/** Initialise Minecraft (registres vanilla) une seule fois pour les tests JUnit. */
public final class TestBootstrap {
    private static boolean done = false;

    private TestBootstrap() {}

    public static synchronized void ensure() {
        if (done) return;
        SharedConstants.createGameVersion();
        Bootstrap.initialize();
        done = true;
    }
}
