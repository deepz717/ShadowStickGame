package com.example.game;

import com.badlogic.gdx.graphics.glutils.ShapeRenderer;

/**
 * Base Weapon interface that all weapons must implement
 */
public abstract class Weapon {
    protected StickPlayer player;

    public Weapon(StickPlayer player) {
        this.player = player;
    }

    public abstract void update(float dt, StickPlayer opponent);
    public abstract void render(ShapeRenderer shapeRenderer, float bodyBottomY, float armDirection);
    public abstract void attack();
    public abstract void directionalAttack(float angle);
    public abstract String getWeaponName();
}
