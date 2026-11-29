package com.example.game;

import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Vector2;

public class TrainingDummy extends EnhancedStickPlayer {
    private boolean invincible = true;
    private int hitCounter = 0;
    private float totalDamageTaken = 0f;
    private float lastHitTime = 0f;
    private float dps = 0f;
    private float dpsTimer = 0f;

    public TrainingDummy(Vector2 startPosition, boolean isPlayer1, int maxHealth) {
        super(startPosition, isPlayer1, maxHealth);
    }

    @Override
    public void takeDamage(int damage) {
        if (!invincible) {
            super.takeDamage(damage);
            return;
        }
        if (damage <= 0) {
            // Allow healing in training mode
            super.takeDamage(damage);
            return;
        }

        hitCounter++;
        totalDamageTaken += damage;
        lastHitTime = 0f;

        // Show damage numbers but don't actually lose health
        addDamageNumber(position.x, position.y + 30f, damage);

        // Add visual effects
        ParticleEffect.bloodSplash(position.x, position.y + 20f, damage);
        ParticleEffect.sparks(position.x, position.y);

        // Register hit for combo
        if (this instanceof EnhancedStickPlayer) {
            ((EnhancedStickPlayer)this).registerHit();
        }

        // Apply knockback
        applyKnockback(facingRight ? 5f : -5f, 3f);
    }

    @Override
    public void update(float dt, StickPlayer opponent) {
        // Update DPS calculation
        lastHitTime += dt;
        dpsTimer += dt;

        if (dpsTimer >= 1.0f) {
            dps = totalDamageTaken / (lastHitTime + 0.001f);
            dpsTimer = 0f;
        }

        // Reset health if it gets too low
        if (health < maxHealth / 2) {
            health = maxHealth;
        }

        // Still update animations and position
        super.update(dt, opponent);
    }

    @Override
    public void render(ShapeRenderer shapeRenderer) {
        if (!isOnScreen()) return;
        // Add training dummy indicator
        if (isPlayer1) {
            shapeRenderer.setColor(0.5f, 0.5f, 1f, 0.3f);
        } else {
            shapeRenderer.setColor(0.5f, 0.3f, 0.5f, 0.3f);
        }
        shapeRenderer.circle(position.x, position.y + 40f, 15f);

        super.render(shapeRenderer);
    }

    public void resetDummy() {
        health = maxHealth;
        hitCounter = 0;
        totalDamageTaken = 0f;
        lastHitTime = 0f;
        dps = 0f;
        position.set(450f, 100f);
        velocity.set(0, 0);
        clearStatusEffects();
        resetCombo();
    }

    public int getHitCounter() { return hitCounter; }
    public float getTotalDamageTaken() { return totalDamageTaken; }
    public float getDPS() { return dps; }
    public boolean isInvincible() { return invincible; }
    public void setInvincible(boolean invincible) { this.invincible = invincible; }
}
