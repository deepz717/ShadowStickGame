package com.example.game;

import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Vector2;

/**
 * Shotgun - Increased range with stun effect
 */
public class ShotgunWeapon extends Weapon {
    private static final float ATTACK_DURATION = 0.4f;
    private static final float RELOAD_TIME = 0.6f;
    private static final int PELLET_DAMAGE = 12;
    private static final int PELLET_COUNT = 6;
    private static final float SPREAD_ANGLE = 30f; // Slightly wider spread for longer range
    private static final int MAX_AMMO = 3;
    private static final int AMMO_PER_SHOT = 1;
    private static final float STUN_DURATION = 1.0f;

    // INCREASED RANGE VALUES
    private static final float MAX_RANGE = 150f; // INCREASED from 80f to 150f
    private static final float OPTIMAL_RANGE = 100f; // INCREASED optimal range

    private float attackTimer = 0f;
    private float reloadTimer = 0f;
    private boolean isAttacking = false;
    private boolean isReloading = false;
    private boolean hasFired = false;
    private int currentAmmo = MAX_AMMO;

    public ShotgunWeapon(StickPlayer player) {
        super(player);
    }

    @Override
    public void update(float dt, StickPlayer opponent) {
        if (isReloading) {
            reloadTimer -= dt;
            if (reloadTimer <= 0f) {
                isReloading = false;
                currentAmmo = MAX_AMMO;
            }
        }

        if (isAttacking) {
            attackTimer -= dt;

            if (!hasFired && attackTimer > ATTACK_DURATION - 0.1f) {
                if (currentAmmo > 0) {
                    fireShotgun(opponent);
                    hasFired = true;
                    currentAmmo -= AMMO_PER_SHOT;
                }
            }

            if (attackTimer <= 0f) {
                isAttacking = false;
                hasFired = false;

                if (currentAmmo == 0 && !isReloading) {
                    startReload();
                }
            }
        }
    }

    @Override
    public void render(ShapeRenderer shapeRenderer, float bodyBottomY, float armDirection) {
        float handX = player.getPosition().x + (15f * armDirection);
        float handY = bodyBottomY + 5f;

        drawShotgunBody(shapeRenderer, handX, handY, armDirection);
        drawChamberBullets(shapeRenderer, handX, handY, armDirection);
        drawAmmoCounter(shapeRenderer, handX, handY, armDirection);

        if (isAttacking && hasFired && attackTimer > ATTACK_DURATION - 0.2f) {
            drawMuzzleFlash(shapeRenderer, handX + (50f * armDirection), handY, armDirection);
            drawShotgunBlast(shapeRenderer, handX, handY, armDirection);
        }

        if (isReloading) {
            drawReloadAnimation(shapeRenderer, handX, handY, armDirection);
        }
    }

    private void drawShotgunBody(ShapeRenderer shapeRenderer, float handX, float handY, float armDirection) {
        shapeRenderer.setColor(0.3f, 0.3f, 0.3f, 1f);
        float barrelLength = 50f;
        shapeRenderer.rectLine(handX, handY, handX + (barrelLength * armDirection), handY, 4f);

        shapeRenderer.setColor(0.2f, 0.2f, 0.2f, 1f);
        shapeRenderer.rectLine(handX + (barrelLength * 0.8f * armDirection), handY - 3f,
            handX + (barrelLength * armDirection), handY + 3f, 5f);

        shapeRenderer.setColor(0.4f, 0.4f, 0.4f, 1f);
        shapeRenderer.rectLine(handX - (10f * armDirection), handY - 2f,
            handX + (15f * armDirection), handY + 2f, 6f);

        shapeRenderer.setColor(0.5f, 0.3f, 0.1f, 1f);
        float pumpX = handX + (5f * armDirection);
        shapeRenderer.rectLine(pumpX, handY - 8f, pumpX, handY + 8f, 4f);

        shapeRenderer.setColor(0.5f, 0.3f, 0.1f, 1f);
        shapeRenderer.rectLine(handX - (15f * armDirection), handY,
            handX - (5f * armDirection), handY, 8f);
    }

    private void drawChamberBullets(ShapeRenderer shapeRenderer, float handX, float handY, float armDirection) {
        float chamberX = handX + (12f * armDirection);

        for (int i = 0; i < MAX_AMMO; i++) {
            float bulletY = handY - 3f + (i * 6f);

            if (i < currentAmmo) {
                shapeRenderer.setColor(0.8f, 0.7f, 0.2f, 1f);
                shapeRenderer.rect(chamberX, bulletY - 1f, 6f * armDirection, 2f);
                shapeRenderer.setColor(0.5f, 0.5f, 0.5f, 1f);
                shapeRenderer.rect(chamberX + (4f * armDirection), bulletY - 1f, 2f * armDirection, 2f);
            } else {
                shapeRenderer.setColor(0.1f, 0.1f, 0.1f, 1f);
                shapeRenderer.rect(chamberX, bulletY - 1f, 6f * armDirection, 2f);
            }
        }
    }

    private void drawShotgunBlast(ShapeRenderer shapeRenderer, float handX, float handY, float armDirection) {
        float blastProgress = 1f - ((attackTimer - (ATTACK_DURATION - 0.2f)) / 0.2f);
        float blastLength = MAX_RANGE * blastProgress; // Scale with increased range

        shapeRenderer.setColor(1f, 0.8f, 0.2f, 0.6f);
        for (int i = 0; i < PELLET_COUNT; i++) {
            float angleOffset = (i - PELLET_COUNT/2) * (SPREAD_ANGLE / PELLET_COUNT);
            float blastAngle = (player.isFacingRight() ? 0f : 180f) + angleOffset + player.attackAngle;

            float endX = handX + (float)Math.cos(Math.toRadians(blastAngle)) * blastLength;
            float endY = handY + (float)Math.sin(Math.toRadians(blastAngle)) * blastLength;

            shapeRenderer.rectLine(handX, handY, endX, endY, 1f);
        }
    }

    private void drawAmmoCounter(ShapeRenderer shapeRenderer, float handX, float handY, float armDirection) {
        float counterX = handX - (20f * armDirection);
        float counterY = handY + 12f;

        shapeRenderer.setColor(1f, 1f, 1f, 0.8f);
        shapeRenderer.circle(counterX, counterY, 4f);

        shapeRenderer.setColor(0f, 0f, 0f, 1f);
        shapeRenderer.circle(counterX, counterY, 3f);

        shapeRenderer.setColor(1f, 1f, 1f, 1f);
        for (int i = 0; i < currentAmmo; i++) {
            float dotY = counterY - 2f + (i * 4f);
            shapeRenderer.circle(counterX, dotY, 1f);
        }
    }

    private void drawMuzzleFlash(ShapeRenderer shapeRenderer, float muzzleX, float muzzleY, float armDirection) {
        float flashProgress = 1f - ((attackTimer - (ATTACK_DURATION - 0.2f)) / 0.2f);

        shapeRenderer.setColor(1f, 0.6f, 0.1f, 0.8f * flashProgress);
        shapeRenderer.circle(muzzleX + (5f * armDirection), muzzleY, 15f * flashProgress);

        shapeRenderer.setColor(1f, 0.9f, 0.3f, 1f * flashProgress);
        shapeRenderer.circle(muzzleX + (5f * armDirection), muzzleY, 8f * flashProgress);
    }

    private void drawReloadAnimation(ShapeRenderer shapeRenderer, float handX, float handY, float armDirection) {
        float reloadProgress = 1f - (reloadTimer / RELOAD_TIME);

        if (reloadProgress < 0.8f) {
            float shellX = handX - (10f * armDirection) + (20f * reloadProgress * armDirection);
            float shellY = handY + 5f;

            shapeRenderer.setColor(0.8f, 0.7f, 0.2f, 1f);
            shapeRenderer.rect(shellX, shellY - 1f, 8f * armDirection, 2f);
        }
    }

    @Override
    public void attack() {
        if (!isAttacking && !isReloading && !player.isSpecialAttacking) {
            if (currentAmmo > 0) {
                startAttack();
            } else {
                startReload();
            }
        }
    }

    @Override
    public void directionalAttack(float angle) {
        attack();
        player.attackAngle = angle;
    }

    private void startAttack() {
        isAttacking = true;
        attackTimer = ATTACK_DURATION;
        hasFired = false;
        player.isAttacking = true;
        player.attackTimer = ATTACK_DURATION;
    }

    private void startReload() {
        isReloading = true;
        reloadTimer = RELOAD_TIME;
    }

    @Override
    public String getWeaponName() {
        return "SHOTGUN";
    }

    private void fireShotgun(StickPlayer opponent) {
        if (opponent.isUnstoppable()) return;

        Vector2 playerPos = player.getPosition();
        Vector2 opponentPos = opponent.getPosition();

        float distance = Math.abs(opponentPos.x - playerPos.x);
        float horizontalDirection = opponentPos.x > playerPos.x ? 1f : -1f;
        float playerFacing = player.isFacingRight() ? 1f : -1f;

        // INCREASED RANGE CHECKS
        boolean isInFront = (horizontalDirection == playerFacing);
        boolean isInRange = distance < MAX_RANGE; // Now 150f range
        boolean isAtRightHeight = Math.abs(opponentPos.y - playerPos.y) < 60f; // Increased height tolerance

        if (isInFront && isInRange && isAtRightHeight) {
            int hits = calculateHits(distance);

            if (hits > 0) {
                applyShotgunHit(opponent, hits);
            }
        }
    }

    private int calculateHits(float distance) {
        // Better accuracy curve for increased range
        float rangeFactor = 1.0f - (distance / MAX_RANGE);
        float hitChance = 0.8f * rangeFactor + 0.2f; // 100% at point blank, 20% at max range

        int hits = 0;
        for (int i = 0; i < PELLET_COUNT; i++) {
            if (Math.random() < hitChance) {
                hits++;
            }
        }

        // Ensure at least 1 hit if within optimal range
        if (distance < OPTIMAL_RANGE && hits == 0) {
            hits = 1;
        }

        return hits;
    }

    private void applyShotgunHit(StickPlayer opponent, int hits) {
        int totalDamage = hits * PELLET_DAMAGE;
        opponent.takeDamage(totalDamage);
        opponent.takeHit();

        if (opponent instanceof EnhancedStickPlayer) {
            EnhancedStickPlayer enhancedOpponent = (EnhancedStickPlayer) opponent;
            enhancedOpponent.applyStun(STUN_DURATION);
        }
// In applyShotgunHit method of ShotgunWeapon.java, add:
        opponent.takeDamage(totalDamage);
        opponent.takeHit();

// Add shotgun blast sound
// playShotgunHit()
        float knockbackX = (player.isFacingRight() ? 12f : -12f) * (hits / (float)PELLET_COUNT);
        float knockbackY = 8f * (hits / (float)PELLET_COUNT);
        opponent.applyKnockback(knockbackX, knockbackY);

        if (player instanceof EnhancedStickPlayer) {
            ((EnhancedStickPlayer)player).registerHit();
        }
    }

    public int getCurrentAmmo() { return currentAmmo; }
    public int getMaxAmmo() { return MAX_AMMO; }
    public boolean isReloading() { return isReloading; }
}
