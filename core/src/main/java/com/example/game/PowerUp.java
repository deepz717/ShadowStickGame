package com.example.game;

import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Vector2;

/**
 * Power-up items that spawn during matches
 */
public class PowerUp {
    public enum Type {
        HEALTH, DAMAGE, SPEED, WEAPON
    }

    private final Vector2 position;
    private Type type;
    private float spawnTime;
    private boolean active;
    private static final float LIFE_TIME = 10f; // Power-up lasts 10 seconds

    public PowerUp(float x, float y, Type type) {
        this.position = new Vector2(x, y);
        this.type = type == null ? Type.HEALTH : type;
        this.spawnTime = LIFE_TIME;
        this.active = true;
    }

    public void update(float dt) {
        if (active) {
            spawnTime -= dt;
            if (spawnTime <= 0f) {
                active = false;
            }
        }
    }

    public void render(ShapeRenderer shapeRenderer) {
        if (!active) return;

        switch (type) {
            case HEALTH:
                shapeRenderer.setColor(0f, 1f, 0f, 0.8f);
                shapeRenderer.circle(position.x, position.y, 12f);
                shapeRenderer.setColor(1f, 1f, 1f, 1f);
                shapeRenderer.circle(position.x, position.y, 8f);
                break;

            case DAMAGE:
                shapeRenderer.setColor(1f, 0f, 0f, 0.8f);
                shapeRenderer.circle(position.x, position.y, 12f);
                shapeRenderer.setColor(1f, 1f, 0f, 1f);
                shapeRenderer.rect(position.x - 6f, position.y - 2f, 12f, 4f);
                break;

            case SPEED:
                shapeRenderer.setColor(0f, 0.5f, 1f, 0.8f);
                shapeRenderer.circle(position.x, position.y, 12f);
                shapeRenderer.setColor(1f, 1f, 1f, 1f);
                for (int i = 0; i < 3; i++) {
                    shapeRenderer.rectLine(position.x - 8f + i * 4f, position.y - 6f,
                        position.x - 8f + i * 4f, position.y + 6f, 2f);
                }
                break;

            case WEAPON:
                shapeRenderer.setColor(0.8f, 0f, 0.8f, 0.8f);
                shapeRenderer.circle(position.x, position.y, 12f);
                shapeRenderer.setColor(1f, 1f, 1f, 1f);
                shapeRenderer.rect(position.x - 4f, position.y - 8f, 8f, 16f);
                break;
        }
    }

    public boolean checkCollision(StickPlayer player) {
        if (!active || player == null) return false;

        Vector2 playerPosition = player.getPosition();
        float dx = position.x - playerPosition.x;
        float dy = position.y - playerPosition.y;
        if (dx * dx + dy * dy < 25f * 25f) {
            applyEffect(player);
            active = false;
            return true;
        }
        return false;
    }

    private void applyEffect(StickPlayer player) {
        if (player instanceof EnhancedStickPlayer) {
            EnhancedStickPlayer enhancedPlayer = (EnhancedStickPlayer) player;

            switch (type) {
                case HEALTH:
                    enhancedPlayer.takeDamage(-50); // Heal 50
                    break;

                case DAMAGE:
                    enhancedPlayer.setPowerUpDamageMultiplier(1.5f, LIFE_TIME);
                    break;

                case SPEED:
                    enhancedPlayer.setPowerUpSpeedMultiplier(1.5f, LIFE_TIME);
                    break;

                case WEAPON:
                    // Cycle to next weapon
                    enhancedPlayer.switchWeapon();
                    break;
            }
        }
    }

    public boolean isActive() { return active; }
    public Vector2 getPosition() { return position; }
    public Type getType() { return type; }
}
