package com.example.game;

import com.badlogic.gdx.graphics.glutils.ShapeRenderer;

public class Particle {
    private float x, y;
    private float vx, vy;
    private float life;
    private float maxLife;
    private float size;
    private float r, g, b;
    private float gravity;

    public Particle(float x, float y, float vx, float vy, float life, float size,
                    float r, float g, float b, float gravity) {
        this.x = x;
        this.y = y;
        this.vx = vx;
        this.vy = vy;
        this.life = life;
        this.maxLife = life;
        this.size = size;
        this.r = r;
        this.g = g;
        this.b = b;
        this.gravity = gravity;
    }

    public boolean update(float dt) {
        life -= dt;
        x += vx * dt;
        y += vy * dt;
        vy += gravity * dt;
        return life > 0;
    }

    public void render(ShapeRenderer shapeRenderer) {
        float alpha = life / maxLife;
        shapeRenderer.setColor(r, g, b, alpha);
        shapeRenderer.circle(x, y, size * alpha);
    }

    public boolean isAlive() {
        return life > 0;
    }
}
