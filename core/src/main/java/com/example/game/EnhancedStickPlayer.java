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
    private float baseSpeedMultiplier = 1.0f;
    private float speedPowerUpTimer = 0f;
    private float damagePowerUpTimer = 0f;
    private float damagePowerUpMultiplier = 1f;
    private float baseDamageMultiplier = 1f;
    private float bleedRemainder = 0f;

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
    private final Vector2 kamehamehaPreviousPos = new Vector2();
    private static final float KAMEHAMEHA_CHARGE_DURATION = 1.5f;
    private static final float KAMEHAMEHA_THROW_DURATION = 2.0f;
    private static final float KAMEHAMEHA_SPEED = 400f;
    private static final int KAMEHAMEHA_DAMAGE = 100; // Double damage

    // Status effect classes
    private class StatusEffect {
        float duration;
        float damagePerSecond;
        String type;

        StatusEffect(String type, float duration, float dps) {
            this.type = type;
            this.duration = duration;
            this.damagePerSecond = dps;
        }
    }

    public EnhancedStickPlayer(Vector2 startPosition, boolean isPlayer1, int maxHealth) {
        super(startPosition, isPlayer1, maxHealth);
        this.baseHealth = maxHealth;
    }

    @Override
    public void update(float dt, StickPlayer opponent) {
        if (speedPowerUpTimer > 0f) {
            speedPowerUpTimer = Math.max(0f, speedPowerUpTimer - dt);
        }
        if (damagePowerUpTimer > 0f) {
            damagePowerUpTimer = Math.max(0f, damagePowerUpTimer - dt);
            if (damagePowerUpTimer == 0f) {
                damagePowerUpMultiplier = 1f;
                damageMultiplier = baseDamageMultiplier + comboCount * COMBO_DAMAGE_MULTIPLIER;
            }
        }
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
            kamehamehaPreviousPos.set(kamehamehaPos);
            kamehamehaPos.x += kamehamehaVelocity.x * dt;
            kamehamehaPos.y += kamehamehaVelocity.y * dt;

            if (kamehamehaThrowTime <= 0 || Math.abs(kamehamehaPos.x) > 900f) {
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
        // Cap combo at 10 hits
        if (comboCount > 10) comboCount = 10;
        damageMultiplier = Math.max(baseDamageMultiplier, damagePowerUpMultiplier) +
            (comboCount * COMBO_DAMAGE_MULTIPLIER);
    }

    public void resetCombo() {
        comboCount = 0;
        damageMultiplier = Math.max(baseDamageMultiplier, damagePowerUpMultiplier);
        comboResetTimer = 0f;
    }

    public int getComboCount() { return comboCount; }
    public float getDamageMultiplier() { return damageMultiplier; }

    // Status effect methods
    public void applyBleed(int totalDamage, float duration) {
        if (duration <= 0f || totalDamage <= 0) return;
        float dps = totalDamage / duration;
        statusEffects.put("bleed", new StatusEffect("bleed", duration, dps));
    }

    public void applyFreeze(float duration) {
        if (duration <= 0f) return;
        statusEffects.put("freeze", new StatusEffect("freeze", duration, 0));
    }

    public void applyStun(float duration) {
        if (duration <= 0f) return;
        // Stun effect: player can't move or attack for the duration
        statusEffects.put("stun", new StatusEffect("stun", duration, 0));

        // Reset any current attacks
        isAttacking = false;
        attackTimer = 0f;
        isChargingKamehameha = false;
        isThrowingKamehameha = false;
    }

    public void clearStatusEffects() {
        statusEffects.clear();
        bleedRemainder = 0f;
        speedMultiplier = speedPowerUpTimer > 0f ? Math.max(baseSpeedMultiplier, 1.5f) : baseSpeedMultiplier;
    }

    public boolean hasStatusEffect(String type) {
        return statusEffects.containsKey(type);
    }

    // Stat customization methods
    public void setBaseHealth(int health) {
        this.baseHealth = health;
        this.health = health;
    }

    public void setDamageMultiplier(float multiplier) {
        this.baseDamageMultiplier = Math.max(0f, multiplier);
        this.damageMultiplier = this.baseDamageMultiplier + comboCount * COMBO_DAMAGE_MULTIPLIER;
    }

    public void setSpeedMultiplier(float multiplier) {
        this.baseSpeedMultiplier = Math.max(0f, multiplier);
        this.speedMultiplier = statusEffects.containsKey("stun") ? 0f :
            (statusEffects.containsKey("freeze") ? Math.min(this.baseSpeedMultiplier, 0.3f) : this.baseSpeedMultiplier);
    }

    public void setPowerUpSpeedMultiplier(float multiplier, float duration) {
        if (duration <= 0f) return;
        this.speedPowerUpTimer = Math.max(speedPowerUpTimer, duration);
        this.speedMultiplier = statusEffects.containsKey("stun") ? 0f :
            (statusEffects.containsKey("freeze") ? Math.min(baseSpeedMultiplier, 0.3f) :
                Math.max(baseSpeedMultiplier, multiplier));
    }

    public void setPowerUpDamageMultiplier(float multiplier, float duration) {
        if (duration <= 0f) return;
        damagePowerUpMultiplier = Math.max(damagePowerUpMultiplier, multiplier);
        damageMultiplier = Math.max(baseDamageMultiplier, damagePowerUpMultiplier) +
            comboCount * COMBO_DAMAGE_MULTIPLIER;
        damagePowerUpTimer = Math.max(damagePowerUpTimer, duration);
    }

    public int getBaseHealth() { return baseHealth; }
    public float getSpeedMultiplier() { return speedMultiplier; }
    public void resetEffects() {
        clearStatusEffects();
        comboCount = 0;
        comboResetTimer = 0f;
        bleedRemainder = 0f;
        speedPowerUpTimer = 0f;
        damagePowerUpTimer = 0f;
        damagePowerUpMultiplier = 1f;
        damageMultiplier = baseDamageMultiplier;
        speedMultiplier = baseSpeedMultiplier;
    }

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
            super.takeDamage(Math.max(1, (int)(damage * damageMultiplier)));
        } else {
            super.takeDamage(damage);
        }
    }

    @Override
    public int getHealth() { return health; }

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
            kamehamehaPreviousPos.set(kamehamehaPos);
            kamehamehaVelocity.set(facingRight ? KAMEHAMEHA_SPEED : -KAMEHAMEHA_SPEED, 0);
        } else {
            // Cancel if not fully charged
            isChargingKamehameha = false;
            kamehamehaChargeTime = 0f;
        }
    }

    private void checkKamehamehaCollision(StickPlayer opponent, int damage) {
        if (opponent == null || opponent.isUnstoppable()) return;

        float ballSize = 30f;
        float bx = opponent.getPosition().x - 15f;
        float by = opponent.getPosition().y - 10f;
        float bw = 30f;
        float bh = 50f;

        // Swept bounds prevent the fast projectile tunnelling through an opponent.
        float left = Math.min(kamehamehaPos.x, kamehamehaPreviousPos.x) - ballSize;
        float right = Math.max(kamehamehaPos.x, kamehamehaPreviousPos.x) + ballSize;
        if (right > bx && left < bx + bw &&
            kamehamehaPos.y + ballSize > by && kamehamehaPos.y - ballSize < by + bh) {
            opponent.takeDamage(damage);
            opponent.takeHit();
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

    }

    private void updateStatusEffects(float dt) {
        final boolean[] activeMovementEffects = new boolean[2];
        statusEffects.entrySet().removeIf(entry -> {
            StatusEffect effect = entry.getValue();
            effect.duration -= dt;

            if (effect.damagePerSecond > 0) {
                bleedRemainder += effect.damagePerSecond * dt;
                int damage = (int) bleedRemainder;
                if (damage > 0) {
                    takeDamage(damage);
                    bleedRemainder -= damage;
                }
            }

            if (effect.duration <= 0f) return true;
            if ("freeze".equals(effect.type)) activeMovementEffects[0] = true;
            if ("stun".equals(effect.type)) activeMovementEffects[1] = true;
            return false;
        });
        speedMultiplier = activeMovementEffects[1] ? 0f : (activeMovementEffects[0] ? Math.min(baseSpeedMultiplier, 0.3f) :
            (speedPowerUpTimer > 0f ? Math.max(baseSpeedMultiplier, 1.5f) : baseSpeedMultiplier));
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
        float bodyBottomY = position.y + jumpAnimation - (crouchAmount * 15f);
        float armDirection = facingRight ? 1f : -1f;
        fighterPose.build(this);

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

        fighterPose.render(shapeRenderer, this);
        if (!isChargingKamehameha && !isThrowingKamehameha && !isSpecialAttacking && currentWeapon != null)
            currentWeapon.render(shapeRenderer, fighterPose);

        // Draw health bar
        drawHealthBar(shapeRenderer, fighterPose.head.y);

        // Draw combo counter (keep this, it's useful visual feedback)
        if (comboCount > 1) {
            drawComboCounter(shapeRenderer, fighterPose.head.y);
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
        float handX = fighterPose.frontHand.x;
        float handY = fighterPose.frontHand.y;

        // Energy glow around hands
        shapeRenderer.setColor(0.2f, 0.6f, 1f, 0.6f);
        shapeRenderer.circle(handX, handY, chargeSize + 8f);

        // Main charging ball
        shapeRenderer.setColor(0.2f, 0.6f, 1f, 0.9f);
        shapeRenderer.circle(handX, handY, chargeSize);

        // Inner core
        shapeRenderer.setColor(0.9f, 1f, 1f, 1f);
        shapeRenderer.circle(handX, handY, chargeSize * 0.6f);

        // Energy particles
        shapeRenderer.setColor(1f, 1f, 1f, 0.8f);
        for (int i = 0; i < 8; i++) {
            float angle = (float)i * 45f + (kamehamehaChargeTime * 360f);
            float dist = chargeSize + 8f;
            float particleX = handX + (float)Math.cos(Math.toRadians(angle)) * dist;
            float particleY = handY + (float)Math.sin(Math.toRadians(angle)) * dist;
            shapeRenderer.circle(particleX, particleY, 3f);
        }

        // Special glow when fully charged
        if (chargeProgress >= 1.0f) {
            shapeRenderer.setColor(1f, 0.9f, 0.2f, 0.7f);
            shapeRenderer.circle(handX, handY, chargeSize + 15f);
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

    /** Applies server-owned special-move state for rendering only; it never performs hit detection. */
    public void applyNetworkSpecialState(boolean charging, float charge, boolean throwing,
                                         float x, float y, float velocityX, float dt) {
        isChargingKamehameha = charging;
        kamehamehaChargeTime = Math.max(0f, Math.min(1f, charge)) * KAMEHAMEHA_CHARGE_DURATION;
        isThrowingKamehameha = throwing;
        kamehamehaThrowTime = throwing ? KAMEHAMEHA_THROW_DURATION : 0f;
        if (throwing) {
            kamehamehaPos.set(x, y);
            kamehamehaPreviousPos.set(x - velocityX * dt, y);
            kamehamehaVelocity.set(velocityX, 0f);
            kamehamehaPos.x += velocityX * Math.max(0f, dt);
        }
    }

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
