package com.example.game;

import static org.junit.Assert.assertEquals;

import com.badlogic.gdx.math.Vector2;
import org.junit.After;
import org.junit.Test;

public class ParticleEffectTest {
    @After public void clearParticles() { ParticleEffect.clear(); }

    @Test public void bloodOnlyCreatesParticlesWhenTheHitHandlerRequestsIt() {
        ParticleEffect.bloodSplash(10f, 20f, 20);
        assertEquals(9, ParticleEffect.getParticleCount());
    }

    @Test public void particlePopulationIsBoundedAndExpiredParticlesAreReleased() {
        for (int i = 0; i < 20; i++) ParticleEffect.bloodSplash(0f, 0f, 100);
        assertEquals(256, ParticleEffect.getParticleCount());
        ParticleEffect.update(0.6f);
        assertEquals(0, ParticleEffect.getParticleCount());
    }

    @Test public void offlineDamageCreatesBloodAndOnlineHealthSnapshotCreatesItOnlyOnce() {
        StickPlayer offline = new StickPlayer(new Vector2(100f, 100f), true, 200);
        offline.takeDamage(20);
        assertEquals(180, offline.getHealth());
        assertEquals(9, ParticleEffect.getParticleCount());

        ParticleEffect.clear();
        StickPlayer online = new StickPlayer(new Vector2(200f, 100f), true, 200);
        applyNetworkHealth(online, 200);
        assertEquals(0, ParticleEffect.getParticleCount());
        applyNetworkHealth(online, 180);
        assertEquals(9, ParticleEffect.getParticleCount());
        applyNetworkHealth(online, 180);
        assertEquals(9, ParticleEffect.getParticleCount());
    }

    private static void applyNetworkHealth(StickPlayer player, int health) {
        player.applyNetworkState(200f, 0f, health, false, true, false, false, false, 1,
            "STICK", true, 0f, 0f, 0, false, 0f, 0f, 0f, 0.016f);
    }
}
