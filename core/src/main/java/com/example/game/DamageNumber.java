package com.example.game;

import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/**
 * Floating damage number visual feedback
 */
public class DamageNumber {
    private float x, y;
    private int damage;
    private float life = 1.0f;
    private float floatOffset = 0f;
    private static final float LIFE_DURATION = 1.0f;
    private static final float FLOAT_SPEED = 60f;

    public DamageNumber(float x, float y, int damage) {
        this.x = x;
        this.y = y;
        this.damage = damage;
        this.life = LIFE_DURATION;
    }

    public boolean update(float dt) {
        life -= dt;
        floatOffset += FLOAT_SPEED * dt;
        return life > 0;
    }

    public void render(SpriteBatch batch, BitmapFont font) {
        // Fade out as life decreases
        float alpha = Math.min(1.0f, life * 2.0f);

        // Color based on damage amount
        if (damage >= 50) {
            font.setColor(1f, 0.2f, 0.2f, alpha); // Big damage - bright red
        } else if (damage >= 25) {
            font.setColor(1f, 0.5f, 0.2f, alpha); // Medium damage - orange
        } else {
            font.setColor(1f, 0.8f, 0.2f, alpha); // Small damage - yellow
        }

        // Scale based on damage
        float scale = 1.0f + (damage / 100f);
        font.getData().setScale(scale);

        // Draw number with floating upward animation
        String damageText = String.valueOf(damage);
        float textWidth = font.getRegion().getTexture().getWidth() * scale;
        font.draw(batch, damageText, x - textWidth / 2, y + floatOffset);

        // Reset font scale and color
        font.getData().setScale(1.0f);
        font.setColor(1f, 1f, 1f, 1f);
    }

    public boolean isAlive() {
        return life > 0;
    }
}
