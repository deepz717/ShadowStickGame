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
    /** Cosmetic-only time advancement for authoritative online matches. */
    public void updateVisual(float dt) {
        if (player.isAttacking) player.attackTimer = Math.max(0f, player.attackTimer - Math.max(0f, dt));
    }
    /** Starts weapon presentation for a server-confirmed attack without resolving local damage. */
    public void playVisualAttack() {
        player.isAttacking = true;
        player.attackTimer = 0.25f;
    }
    public abstract void render(ShapeRenderer shapeRenderer, FighterPose pose);
    public abstract void attack();
    public abstract void directionalAttack(float angle);
    public abstract String getWeaponName();
}
