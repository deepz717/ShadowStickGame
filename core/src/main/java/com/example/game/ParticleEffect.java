package com.example.game;

import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class ParticleEffect {
    private static List<Particle> particles = new ArrayList<>();
    private static ShapeRenderer shapeRenderer;
    private static final int MAX_PARTICLES = 256;

    public static void init(ShapeRenderer renderer) {
        shapeRenderer = renderer;
    }

    public static void update(float dt) {
        Iterator<Particle> it = particles.iterator();
        while (it.hasNext()) {
            if (!it.next().update(dt)) {
                it.remove();
            }
        }
    }

    public static void render() {
        if (shapeRenderer == null || particles.isEmpty()) return;

        // We don't call begin/end here - assume it's already begun
        for (Particle p : particles) {
            p.render(shapeRenderer);
        }
    }

    public static int getParticleCount() { return particles.size(); }

    public static void clear() {
        particles.clear();
    }

    // Effect: Blood splash on hit
    public static void bloodSplash(float x, float y, int damage) {
        int count = Math.min(20, 5 + damage / 5);
        for (int i = 0; i < count; i++) {
            if (particles.size() >= MAX_PARTICLES) break;
            float angle = (float)(Math.random() * Math.PI * 2);
            float speed = (float)(Math.random() * 150 + 50);
            float vx = (float)Math.cos(angle) * speed;
            float vy = (float)Math.sin(angle) * speed;
            particles.add(new Particle(x, y, vx, vy, 0.5f,
                3 + (float)Math.random() * 3, 0.8f, 0.2f, 0.2f, 400f));
        }
    }

    // Effect: Dust cloud on landing
    public static void dustCloud(float x, float y) {
        for (int i = 0; i < 12; i++) {
            if (particles.size() >= MAX_PARTICLES) break;
            float vx = (float)(Math.random() - 0.5) * 80;
            float vy = (float)Math.random() * 50;
            particles.add(new Particle(x, y, vx, vy, 0.3f,
                2 + (float)Math.random() * 3, 0.5f, 0.4f, 0.2f, 100f));
        }
    }

    // Effect: Spark on weapon hit
    public static void sparks(float x, float y) {
        for (int i = 0; i < 8; i++) {
            if (particles.size() >= MAX_PARTICLES) break;
            float angle = (float)(Math.random() * Math.PI * 2);
            float speed = (float)(Math.random() * 200 + 100);
            float vx = (float)Math.cos(angle) * speed;
            float vy = (float)Math.sin(angle) * speed;
            particles.add(new Particle(x, y, vx, vy, 0.2f,
                2, 1f, 0.8f, 0.2f, 200f));
        }
    }

    // Effect: Energy trail for Kamehameha
    public static void energyTrail(float x, float y, boolean isPlayer) {
        for (int i = 0; i < 3; i++) {
            if (particles.size() >= MAX_PARTICLES) break;
            float vx = (float)(Math.random() - 0.5) * 100;
            float vy = (float)(Math.random() - 0.5) * 100;
            particles.add(new Particle(x, y, vx, vy, 0.3f,
                4, isPlayer ? 0.2f : 0.6f, 0.6f, 1f, 0f));
        }
    }

    // Effect: Wall jump dust
    public static void wallJumpDust(float x, float y, boolean onLeftWall) {
        for (int i = 0; i < 15; i++) {
            if (particles.size() >= MAX_PARTICLES) break;
            float vx = onLeftWall ? (float)Math.random() * 100 : -(float)Math.random() * 100;
            float vy = (float)Math.random() * 150;
            particles.add(new Particle(x, y, vx, vy, 0.4f,
                2 + (float)Math.random() * 2, 0.6f, 0.5f, 0.3f, 300f));
        }
    }

    // Effect: Level up sparkle
    public static void levelUpSparkles(float x, float y) {
        for (int i = 0; i < 30; i++) {
            if (particles.size() >= MAX_PARTICLES) break;
            float angle = (float)(Math.random() * Math.PI * 2);
            float speed = (float)(Math.random() * 200 + 100);
            float vx = (float)Math.cos(angle) * speed;
            float vy = (float)Math.sin(angle) * speed;
            particles.add(new Particle(x, y, vx, vy, 0.8f,
                4 + (float)Math.random() * 4, 1f, 0.8f, 0.2f, 200f));
        }
    }
}
