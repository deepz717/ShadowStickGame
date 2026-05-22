package com.example.game;

import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Vector2;
import java.util.HashMap;
import java.util.Map;

/**
 * Enhanced StickPlayer with combo system, stats, status effects, and Kamehameha
 * (Status effects are applied but not displayed as circles above head)
 */
public class EnhancedStickPlayer extends StickPlayer {
    // Combo system
    private int comboCount = 0;
    private float comboResetTimer = 0f;
    private static final float COMBO_RESET_TIME = 1.5f;
    private static final float COMBO_DAMAGE_MULTIPLIER = 0.1f; // 10% more damage per combo

    // Character stats
    private int baseHealth;
    private float damageMultiplier = 1.0f;
    private float speedMultiplier = 1.0f;

    // Status effects
    private Map<String, StatusEffect> statusEffects = new HashMap<>();
    // Add to EnhancedStickPlayer fields
    private CharacterSkin currentSkin = CharacterSkin.DEFAULT;
    // Kamehameha special move
    private boolean isChargingKamehameha = false;
    private boolean isThrowingKamehameha = false;
    private float kamehamehaChargeTime = 0f;
    private float kamehamehaThrowTime = 0f;
    private final Vector2 kamehamehaPos = new Vector2();
    private final Vector2 kamehamehaVelocity = new Vector2();
    private static final float KAMEHAMEHA_CHARGE_DURATION = 1.5f;
    private static final float KAMEHAMEHA_THROW_DURATION = 2.0f;
    private static final float KAMEHAMEHA_SPEED = 400f;
    private static final int KAMEHAMEHA_DAMAGE = 100; // Double damage

    // Status effect classes
    private class StatusEffect {
        float duration;
        float damagePerSecond;
        String type;
        float startTime;

        StatusEffect(String type, float duration, float dps) {
            this.type = type;
            this.duration = duration;
            this.damagePerSecond = dps;
            this.startTime = duration;
        }
    }

    public EnhancedStickPlayer(Vector2 startPosition, boolean isPlayer1, int maxHealth) {
        super(startPosition, isPlayer1, maxHealth);
        this.baseHealth = maxHealth;
    }

    @Override
    public void update(float dt, StickPlayer opponent) {
        // Update combo timer
        if (comboCount > 0) {
            comboResetTimer -= dt;
            if (comboResetTimer <= 0f) {
                resetCombo();
            }
        }

        // Update status effects
        updateStatusEffects(dt);

        // Update Kamehameha throw
        if (isThrowingKamehameha) {
            kamehamehaThrowTime -= dt;
            kamehamehaPos.x += kamehamehaVelocity.x * dt;
            kamehamehaPos.y += kamehamehaVelocity.y * dt;

            if (kamehamehaThrowTime <= 0) {
                isThrowingKamehameha = false;
            } else {
                checkKamehamehaCollision(opponent, KAMEHAMEHA_DAMAGE);
            }
        }

        // Update Kamehameha charge
        if (isChargingKamehameha) {
            kamehamehaChargeTime += dt;
            if (kamehamehaChargeTime >= KAMEHAMEHA_CHARGE_DURATION) {
                // Fully charged - auto release if held too long
                releaseKamehameha();
            }
        }

        if (isSpecialAttacking) {
            specialAttackTimer -= dt;
            if (specialAttackTimer <= 0) {
                isSpecialAttacking = false;
            }
        }

        super.update(dt, opponent);
    }
    // Add methods
    public void setSkin(CharacterSkin skin) {
        this.currentSkin = skin;
    }
    // Combo system methods
    public void registerHit() {
        comboCount++;
        comboResetTimer = COMBO_RESET_TIME;

        // Apply combo damage bonus
        damageMultiplier = 1.0f + (comboCount * COMBO_DAMAGE_MULTIPLIER);

        // Cap combo at 10 hits
        if (comboCount > 10) comboCount = 10;
    }

    public void resetCombo() {
        comboCount = 0;
        damageMultiplier = 1.0f;
        comboResetTimer = 0f;
    }

    public int getComboCount() { return comboCount; }
    public float getDamageMultiplier() { return damageMultiplier; }

    // Status effect methods
    public void applyBleed(int totalDamage, float duration) {
        float dps = totalDamage / duration;
        statusEffects.put("bleed", new StatusEffect("bleed", duration, dps));
    }

    public void applyFreeze(float duration) {
        speedMultiplier = 0.3f; // Slow down significantly
        statusEffects.put("freeze", new StatusEffect("freeze", duration, 0));
    }

    public void applyStun(float duration) {
        // Stun effect: player can't move or attack for the duration
        speedMultiplier = 0f; // Can't move
        statusEffects.put("stun", new StatusEffect("stun", duration, 0));

        // Reset any current attacks
        isAttacking = false;
        attackTimer = 0f;
        isChargingKamehameha = false;
        isThrowingKamehameha = false;
    }

    public void clearStatusEffects() {
        statusEffects.clear();
        speedMultiplier = 1.0f;
    }

    public boolean hasStatusEffect(String type) {
        return statusEffects.containsKey(type);
    }

    // Stat customization methods
    public void setBaseHealth(int health) {
        this.baseHealth = health;
        this.health = Math.min(health, this.health);
    }

    public void setDamageMultiplier(float multiplier) {
        this.damageMultiplier = multiplier;
    }

    public void setSpeedMultiplier(float multiplier) {
        this.speedMultiplier = multiplier;
    }

    public int getBaseHealth() { return baseHealth; }
    public float getSpeedMultiplier() { return speedMultiplier; }

    // Override movement to apply speed multiplier
    @Override
    public void move(float x, float y) {
        super.move(x * speedMultiplier, y);
    }

    // Override takeDamage to apply damage multiplier (for incoming damage)
    @Override
    public void takeDamage(int damage) {
        // Only apply multiplier to incoming damage, not healing (negative damage)
        if (damage > 0) {
            super.takeDamage((int)(damage * damageMultiplier));
        } else {
            super.takeDamage(damage);
        }
    }

    // Kamehameha methods
    public void startKamehamehaCharge() {
        if (!isChargingKamehameha && !isThrowingKamehameha && !isSpecialAttacking) {
            isChargingKamehameha = true;
            kamehamehaChargeTime = 0f;
        }
    }

    public void releaseKamehameha() {
        if (isChargingKamehameha && kamehamehaChargeTime >= KAMEHAMEHA_CHARGE_DURATION) {
            isChargingKamehameha = false;
            isThrowingKamehameha = true;
            kamehamehaThrowTime = KAMEHAMEHA_THROW_DURATION;

            // Set initial position and velocity for the thrown ball
            kamehamehaPos.set(position.x + (facingRight ? 40f : -40f), position.y);
            kamehamehaVelocity.set(facingRight ? KAMEHAMEHA_SPEED : -KAMEHAMEHA_SPEED, 0);
        } else {
            // Cancel if not fully charged
            isChargingKamehameha = false;
            kamehamehaChargeTime = 0f;
        }
    }

    private void checkKamehamehaCollision(StickPlayer opponent, int damage) {
        if (opponent.isUnstoppable()) return;

        float ballSize = 30f;
        float bx = opponent.getPosition().x - 15f;
        float by = opponent.getPosition().y - 10f;
        float bw = 30f;
        float bh = 50f;

        // Circle-rectangle collision for thrown Kamehameha
        if (kamehamehaPos.x + ballSize > bx && kamehamehaPos.x - ballSize < bx + bw &&
            kamehamehaPos.y + ballSize > by && kamehamehaPos.y - ballSize < by + bh) {
            opponent.takeDamage(damage);
            opponent.applyKnockback(facingRight ? 15f : -15f, 10f);
            isThrowingKamehameha = false;
        }
    }

    // FIX: Added method to clear stuck states
    public void clearStuckStates() {
        // Emergency reset for any stuck states
        if (isAttacking && attackTimer <= 0f) {
            isAttacking = false;
        }
        if (isSpecialAttacking && specialAttackTimer <= 0f) {
            isSpecialAttacking = false;
        }
        if (isChargingKamehameha && kamehamehaChargeTime > KAMEHAMEHA_CHARGE_DURATION * 2f) {
            isChargingKamehameha = false;
            kamehamehaChargeTime = 0f;
        }
        if (isThrowingKamehameha && kamehamehaThrowTime > KAMEHAMEHA_THROW_DURATION * 2f) {
            isThrowingKamehameha = false;
            kamehamehaThrowTime = 0f;
        }

        // Also clear any stuck status effects
        if (Math.random() < 0.001) { // Small chance to clear status effects
            clearStatusEffects();
        }
    }

    private void updateStatusEffects(float dt) {
        statusEffects.entrySet().removeIf(entry -> {
            StatusEffect effect = entry.getValue();
            effect.duration -= dt;

            if (effect.damagePerSecond > 0) {
                takeDamage((int)(effect.damagePerSecond * dt));
            }

            if (effect.duration <= 0f) {
                if ("freeze".equals(effect.type)) {
                    speedMultiplier = 1.0f;
                } else if ("stun".equals(effect.type)) {
                    speedMultiplier = 1.0f; // Restore movement after stun
                }
                return true;
            }
            return false;
        });
    }

    @Override
    public void render(ShapeRenderer shapeRenderer) {
        // REMOVED: Status effect indicator circles above head

        // Color selection with Kamehameha effects
        if (isPlayer1) {
            if (isHit && hitFlashTimer > HIT_FLASH_DURATION / 2f) {
                shapeRenderer.setColor(1f, 0.3f, 0.3f, 1f);
            } else if (isChargingKamehameha || isThrowingKamehameha || isSpecialAttacking) {
                if (isChargingKamehameha && kamehamehaChargeTime >= KAMEHAMEHA_CHARGE_DURATION) {
                    shapeRenderer.setColor(1f, 0.9f, 0.3f, 1f);
                } else {
                    shapeRenderer.setColor(1f, 1f, 1f, 1f);
                }
            } else {
                shapeRenderer.setColor(1f, 1f, 1f, 1f);
            }
        } else {
            if (isHit && hitFlashTimer > HIT_FLASH_DURATION / 2f) {
                shapeRenderer.setColor(0.5f, 0.1f, 0.1f, 1f);
            } else if (isChargingKamehameha || isThrowingKamehameha || isSpecialAttacking) {
                if (isChargingKamehameha && kamehamehaChargeTime >= KAMEHAMEHA_CHARGE_DURATION) {
                    shapeRenderer.setColor(0.6f, 0.5f, 0.2f, 1f);
                } else {
                    shapeRenderer.setColor(0f, 0f, 0f, 1f);
                }
            } else {
                shapeRenderer.setColor(0f, 0f, 0f, 1f);
            }
        }

        // Base coordinates
        float headY = position.y + 30f + jumpAnimation - (crouchAmount * 10f);
        float bodyTopY = position.y + 20f + jumpAnimation - (crouchAmount * 10f);
        float bodyBottomY = position.y + jumpAnimation - (crouchAmount * 15f);

        float bodySway = (float)Math.sin(walkAnimationTimer) * 2f * (1f - crouchAmount);
        float armDirection = facingRight ? 1f : -1f;
        float armSway = (float)Math.sin(walkAnimationTimer + (facingRight ? 0 : Math.PI)) * 5f * (1f - crouchAmount);

        // Draw unstoppable aura only when fully charged
        if (isChargingKamehameha && kamehamehaChargeTime >= KAMEHAMEHA_CHARGE_DURATION) {
            drawUnstoppableAura(shapeRenderer, bodyBottomY);
        }

        // Draw Kamehameha charge effect (charging in hands)
        if (isChargingKamehameha) {
            drawKamehamehaCharge(shapeRenderer, bodyBottomY, armDirection);
        }

        // Draw thrown Kamehameha ball
        if (isThrowingKamehameha) {
            drawThrownKamehameha(shapeRenderer);
        }

        // Draw weapon (stick or AK47) - HIDE during special moves
        if (!isChargingKamehameha && !isThrowingKamehameha && !isSpecialAttacking) {
            if (currentWeapon != null) {
                currentWeapon.render(shapeRenderer, bodyBottomY, armDirection);
            }
        }

        // Draw character
        if (isFlipping) {
            drawFlippedCharacter(shapeRenderer, headY, bodyTopY, bodyBottomY, bodySway, armDirection, armSway, position.x, bodyTopY);
        } else {
            drawNormalCharacter(shapeRenderer, headY, bodyTopY, bodyBottomY, bodySway, armDirection, armSway);
        }

        // Draw health bar
        drawHealthBar(shapeRenderer, headY);

        // Draw combo counter (keep this, it's useful visual feedback)
        if (comboCount > 1) {
            drawComboCounter(shapeRenderer, headY);
        }
    }

    private void drawUnstoppableAura(ShapeRenderer shapeRenderer, float bodyBottomY) {
        float auraSize = 25f;

        // Outer aura glow - only when fully charged
        if (isPlayer1) {
            shapeRenderer.setColor(1f, 0.9f, 0.3f, 0.3f);
        } else {
            shapeRenderer.setColor(0.6f, 0.5f, 0.2f, 0.3f);
        }
        shapeRenderer.circle(position.x, bodyBottomY, auraSize + 10f);

        // Inner aura - only when fully charged
        if (isPlayer1) {
            shapeRenderer.setColor(1f, 0.9f, 0.3f, 0.6f);
        } else {
            shapeRenderer.setColor(0.6f, 0.5f, 0.2f, 0.6f);
        }
        shapeRenderer.circle(position.x, bodyBottomY, auraSize);

        // Pulsing effect - only when fully charged
        float pulse = (float)Math.sin(System.currentTimeMillis() * 0.01f) * 3f;
        shapeRenderer.circle(position.x, bodyBottomY, auraSize + pulse);
    }

    private void drawKamehamehaCharge(ShapeRenderer shapeRenderer, float bodyBottomY, float armDirection) {
        float chargeProgress = kamehamehaChargeTime / KAMEHAMEHA_CHARGE_DURATION;
        float chargeSize = 8f + chargeProgress * 15f;

        // Energy glow around hands
        shapeRenderer.setColor(0.2f, 0.6f, 1f, 0.6f);
        shapeRenderer.circle(position.x + (armDirection * 30f), bodyBottomY + 8f, chargeSize + 8f);

        // Main charging ball
        shapeRenderer.setColor(0.2f, 0.6f, 1f, 0.9f);
        shapeRenderer.circle(position.x + (armDirection * 30f), bodyBottomY + 8f, chargeSize);

        // Inner core
        shapeRenderer.setColor(0.9f, 1f, 1f, 1f);
        shapeRenderer.circle(position.x + (armDirection * 30f), bodyBottomY + 8f, chargeSize * 0.6f);

        // Energy particles
        shapeRenderer.setColor(1f, 1f, 1f, 0.8f);
        for (int i = 0; i < 8; i++) {
            float angle = (float)i * 45f + (kamehamehaChargeTime * 360f);
            float dist = chargeSize + 8f;
            float particleX = position.x + (armDirection * 30f) + (float)Math.cos(Math.toRadians(angle)) * dist;
            float particleY = bodyBottomY + 8f + (float)Math.sin(Math.toRadians(angle)) * dist;
            shapeRenderer.circle(particleX, particleY, 3f);
        }

        // Special glow when fully charged
        if (chargeProgress >= 1.0f) {
            shapeRenderer.setColor(1f, 0.9f, 0.2f, 0.7f);
            shapeRenderer.circle(position.x + (armDirection * 30f), bodyBottomY + 8f, chargeSize + 15f);
        }
    }

    private void drawThrownKamehameha(ShapeRenderer shapeRenderer) {
        float ballSize = 30f;
        float trailLength = 25f;

        // Energy trail
        shapeRenderer.setColor(0.2f, 0.6f, 1f, 0.6f);
        for (int i = 0; i < 6; i++) {
            float trailX = kamehamehaPos.x - (kamehamehaVelocity.x > 0 ? trailLength * (i + 1) : -trailLength * (i + 1));
            shapeRenderer.circle(trailX, kamehamehaPos.y, ballSize - i * 3f);
        }

        // Main ball
        shapeRenderer.setColor(0.1f, 0.4f, 1f, 1f);
        shapeRenderer.circle(kamehamehaPos.x, kamehamehaPos.y, ballSize);

        // Inner core
        shapeRenderer.setColor(1f, 1f, 1f, 1f);
        shapeRenderer.circle(kamehamehaPos.x, kamehamehaPos.y, ballSize * 0.6f);

        // Energy sparks
        shapeRenderer.setColor(1f, 1f, 1f, 1f);
        for (int i = 0; i < 16; i++) {
            float angle = (float)i * 22.5f + (kamehamehaThrowTime * 720f);
            float sparkX = kamehamehaPos.x + (float)Math.cos(Math.toRadians(angle)) * (ballSize + 8f);
            float sparkY = kamehamehaPos.y + (float)Math.sin(Math.toRadians(angle)) * (ballSize + 8f);
            shapeRenderer.circle(sparkX, sparkY, 4f);
        }

        // High damage indicator glow
        shapeRenderer.setColor(1f, 0.2f, 0.2f, 0.5f);
        shapeRenderer.circle(kamehamehaPos.x, kamehamehaPos.y, ballSize + 12f);

        // Additional outer glow for double damage
        shapeRenderer.setColor(1f, 0.5f, 0.2f, 0.3f);
        shapeRenderer.circle(kamehamehaPos.x, kamehamehaPos.y, ballSize + 20f);
    }

    private void drawComboCounter(ShapeRenderer shapeRenderer, float headY) {
        shapeRenderer.setColor(1f, 1f, 0f, 0.8f);
        shapeRenderer.circle(position.x, headY + 35f, 12f);

        shapeRenderer.setColor(0f, 0f, 0f, 1f);
        shapeRenderer.circle(position.x, headY + 35f, 10f);

        shapeRenderer.setColor(1f, 1f, 0f, 1f);
        // Simple number drawing (you could use font here instead)
        if (comboCount < 10) {
            shapeRenderer.rectLine(position.x - 3f, headY + 35f - 5f, position.x - 3f, headY + 35f + 5f, 2f);
            shapeRenderer.rectLine(position.x + 3f, headY + 35f - 5f, position.x + 3f, headY + 35f + 5f, 2f);
        } else {
            shapeRenderer.rectLine(position.x - 5f, headY + 35f - 5f, position.x - 5f, headY + 35f + 5f, 2f);
            shapeRenderer.rectLine(position.x, headY + 35f - 5f, position.x, headY + 35f + 5f, 2f);
        }
    }

    // Getters for Kamehameha state
    public boolean isChargingKamehameha() { return isChargingKamehameha; }
    public boolean isThrowingKamehameha() { return isThrowingKamehameha; }
    public float getKamehamehaChargeProgress() { return kamehamehaChargeTime / KAMEHAMEHA_CHARGE_DURATION; }
    public float getKamehamehaActiveTime() { return kamehamehaThrowTime; }

    @Override
    public boolean isUnstoppable() {
        return isChargingKamehameha || isThrowingKamehameha || isSpecialAttacking;
    }

    @Override
    public void switchWeapon() {
        super.switchWeapon(); // Use the base weapon switching logic

        // Clear any attack states when switching weapons
        isAttacking = false;
        attackTimer = 0f;

        // Reset combo when switching weapons (optional gameplay choice)
        resetCombo();
    }

    // PERFORMANCE OPTIMIZATION: Extended view frustum culling for special effects
    @Override
    public boolean isOnScreen() {
        // Extended bounds for special effects
        return position.x > -150 && position.x < 950 &&
            position.y > -150 && position.y < 630;
    }
}
