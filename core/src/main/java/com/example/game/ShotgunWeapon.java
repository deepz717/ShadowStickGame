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

            if (!hasFired && attackTimer > 0f) {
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
    public void updateVisual(float dt) {
        if (player.isAttacking) player.attackTimer = Math.max(0f, player.attackTimer - Math.max(0f, dt));
        if (isReloading) {
            reloadTimer -= dt;
            if (reloadTimer <= 0f) { isReloading = false; currentAmmo = MAX_AMMO; }
        }
        if (isAttacking) {
            attackTimer -= dt;
            player.attackTimer = Math.max(0f, attackTimer);
            if (attackTimer <= 0f) {
                isAttacking = false;
                hasFired = false;
                player.attackTimer = 0f;
                if (currentAmmo == 0 && !isReloading) startReload();
            }
        }
    }

    @Override
    public void playVisualAttack() {
        // The server has already accepted this attack. Start presentation even if
        // local cosmetic ammo/reload state has drifted by a snapshot.
        if (isReloading) { isReloading = false; reloadTimer = 0f; }
        if (currentAmmo <= 0) currentAmmo = MAX_AMMO;
        isAttacking = true;
        hasFired = true;
        attackTimer = ATTACK_DURATION;
        currentAmmo--;
        player.isAttacking = true;
        player.attackTimer = ATTACK_DURATION;
    }

    @Override
    public void render(ShapeRenderer shapeRenderer, FighterPose pose) {
        float armDirection = player.isFacingRight() ? 1f : -1f;
        float handX = pose.backHand.x;
        float handY = pose.backHand.y;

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
        float pumpOffset = isReloading ? (float)Math.sin((1f - reloadTimer / RELOAD_TIME) * Math.PI) * 4f : 0f;
        float muzzleX = handX + 52f * armDirection;
        // Heavy blued-steel twin barrel and receiver.
        shapeRenderer.setColor(0.1f, 0.13f, 0.17f, 1f);
        shapeRenderer.rectLine(handX + 6f * armDirection, handY + 1.8f,
            muzzleX, handY + 1.8f, 7f);
        shapeRenderer.rectLine(handX + 8f * armDirection, handY - 2.2f,
            muzzleX, handY - 2.2f, 5.5f);
        shapeRenderer.setColor(0.43f, 0.49f, 0.53f, 1f);
        shapeRenderer.rectLine(handX + 11f * armDirection, handY + 4f,
            muzzleX - 5f * armDirection, handY + 4f, 1.3f);
        shapeRenderer.setColor(0.18f, 0.2f, 0.22f, 1f);
        shapeRenderer.rectLine(muzzleX - 3f * armDirection, handY - 4f,
            muzzleX + 2f * armDirection, handY + 4f, 4f);
        // Walnut stock and fore-end, with a visible pump grip.
        shapeRenderer.setColor(0.42f, 0.23f, 0.11f, 1f);
        shapeRenderer.rectLine(handX - 16f * armDirection, handY,
            handX + 3f * armDirection, handY, 9f);
        shapeRenderer.rectLine(handX + (14f + pumpOffset) * armDirection, handY - 4f,
            handX + (30f + pumpOffset) * armDirection, handY - 4f, 8f);
        shapeRenderer.setColor(0.68f, 0.42f, 0.2f, 1f);
        shapeRenderer.rectLine(handX + 16f * armDirection, handY - 1f,
            handX + 29f * armDirection, handY - 1f, 1.4f);
        shapeRenderer.setColor(0.08f, 0.09f, 0.11f, 1f);
        shapeRenderer.rectLine(handX + 9f * armDirection, handY - 3f,
            handX + 9f * armDirection, handY - 11f, 4f);
        shapeRenderer.rectLine(handX + 11f * armDirection, handY + 7f,
            handX + 11f * armDirection, handY + 10f, 2f);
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
            float angleOffset = (i - (PELLET_COUNT - 1) / 2f) * 6f;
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
        if (opponent == null || opponent.isUnstoppable()) return;

        Vector2 playerPos = player.getPosition();
        Vector2 opponentPos = opponent.getPosition();

        float distance = Math.abs(opponentPos.x - playerPos.x);
        float horizontalDirection = opponentPos.x > playerPos.x ? 1f : -1f;
        float playerFacing = player.isFacingRight() ? 1f : -1f;

        // INCREASED RANGE CHECKS
        boolean isInFront = (horizontalDirection == playerFacing);
        boolean isInRange = distance < MAX_RANGE; // Now 150f range
        float targetHeight = opponentPos.y + 15f;
        float attackHeight = playerPos.y + 5f + (float)Math.tan(Math.toRadians(player.attackAngle)) * distance;
        boolean isAtRightHeight = Math.abs(targetHeight - attackHeight) < 35f;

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
