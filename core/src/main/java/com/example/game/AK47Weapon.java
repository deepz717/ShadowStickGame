package com.example.game;

import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Vector2;

/**
 * AK47 Weapon implementation - BALANCED with fire rate limit
 */
public class AK47Weapon extends Weapon {
    private static final float ATTACK_DURATION = 0.25f;
    private static final int DAMAGE = 25;
    private static final float BULLET_SPEED = 500f;
    private static final float BULLET_DURATION = 0.8f;
    private static final float FIRE_RATE = 0.1f; // 10 shots per second max

    // Bullet system
    private boolean hasBullet = false;
    private float bulletTimer = 0f;
    private float fireRateTimer = 0f;
    private float previousBulletX = 0f;
    private float previousBulletY = 0f;
    private float muzzleFlashTimer;
    private float casingTimer;
    private float casingX, casingY, casingVelocityX, casingVelocityY;
    private final Vector2 bulletPos = new Vector2();
    private final Vector2 bulletVelocity = new Vector2();

    public AK47Weapon(StickPlayer player) {
        super(player);
    }

    @Override
    public void update(float dt, StickPlayer opponent) {
        muzzleFlashTimer = Math.max(0f, muzzleFlashTimer - dt);
        if (casingTimer > 0f) {
            casingTimer -= dt;
            casingVelocityY -= 420f * dt;
            casingX += casingVelocityX * dt;
            casingY += casingVelocityY * dt;
        }
        // Update fire rate timer
        if (fireRateTimer > 0) {
            fireRateTimer -= dt;
        }

        // Update bullet
        if (hasBullet) {
            previousBulletX = bulletPos.x;
            previousBulletY = bulletPos.y;
            bulletTimer -= dt;
            bulletPos.x += bulletVelocity.x * dt;
            bulletPos.y += bulletVelocity.y * dt;

            if (bulletTimer <= 0) {
                hasBullet = false;
            } else {
                checkBulletCollision(opponent, DAMAGE);
            }
        }

        // Attack timer
        if (player.isAttacking()) {
            player.attackTimer -= dt;
            if (player.attackTimer <= 0f) {
                player.isAttacking = false;
            }
        }
    }

    @Override
    public void render(ShapeRenderer shapeRenderer, FighterPose pose) {
        float armDirection = player.isFacingRight() ? 1f : -1f;
        float gunStartX = pose.backHand.x;
        float gunStartY = pose.backHand.y;

        float recoil = player.isAttacking() ? 2.5f : 0f;
        float receiverX = gunStartX + 7f * armDirection - armDirection * recoil;
        float muzzleX = gunStartX + 50f * armDirection - armDirection * recoil;
        // Wooden stock, steel receiver, gas tube and tapered barrel make the rifle silhouette distinct.
        shapeRenderer.setColor(0.34f, 0.17f, 0.075f, 1f);
        shapeRenderer.rectLine(gunStartX - 10f * armDirection, gunStartY - 1f,
            gunStartX + 4f * armDirection, gunStartY, 8f);
        shapeRenderer.setColor(0.15f, 0.18f, 0.2f, 1f);
        shapeRenderer.rectLine(receiverX, gunStartY, gunStartX + 33f * armDirection - armDirection * recoil, gunStartY, 8f);
        shapeRenderer.setColor(0.43f, 0.46f, 0.44f, 1f);
        shapeRenderer.rectLine(gunStartX + 10f * armDirection, gunStartY + 4f,
            gunStartX + 36f * armDirection, gunStartY + 4f, 2f);
        shapeRenderer.setColor(0.12f, 0.14f, 0.16f, 1f);
        shapeRenderer.rectLine(gunStartX + 30f * armDirection, gunStartY + 1f,
            muzzleX, gunStartY + 1f, 4.5f);
        shapeRenderer.setColor(0.62f, 0.47f, 0.25f, 1f);
        shapeRenderer.rectLine(gunStartX + 12f * armDirection, gunStartY - 3f,
            gunStartX + 15f * armDirection, gunStartY - 15f, 5f);
        shapeRenderer.setColor(0.19f, 0.21f, 0.22f, 1f);
        shapeRenderer.rectLine(gunStartX + 19f * armDirection, gunStartY - 2f,
            gunStartX + 17f * armDirection, gunStartY - 12f, 4.5f);
        shapeRenderer.setColor(0.1f, 0.11f, 0.12f, 1f);
        shapeRenderer.rectLine(gunStartX + 39f * armDirection, gunStartY + 1f,
            gunStartX + 39f * armDirection, gunStartY + 6f, 2.5f);
        shapeRenderer.rectLine(muzzleX - 2f * armDirection, gunStartY - 3f,
            muzzleX + 2f * armDirection, gunStartY + 3f, 3f);

        // Draw bullet
        if (hasBullet) {
            drawBullet(shapeRenderer);
        }
        if (muzzleFlashTimer > 0f) {
            float alpha = muzzleFlashTimer / 0.07f;
            shapeRenderer.setColor(1f, 0.78f, 0.2f, alpha);
            shapeRenderer.circle(muzzleX, gunStartY, 8f * alpha);
            shapeRenderer.setColor(1f, 0.95f, 0.65f, alpha);
            shapeRenderer.circle(muzzleX, gunStartY, 4f * alpha);
        }
        if (casingTimer > 0f) {
            shapeRenderer.setColor(0.9f, 0.68f, 0.2f, Math.min(1f, casingTimer * 2f));
            shapeRenderer.rect(casingX, casingY, 4f, 2f);
        }

        // Fire rate cooldown indicator
        if (fireRateTimer > 0) {
            drawCooldownIndicator(shapeRenderer, gunStartX, gunStartY, armDirection);
        }
    }

    @Override
    public void attack() {
        directionalAttack(0f);
    }

    @Override
    public void playVisualAttack() {
        player.isAttacking = true;
        player.attackTimer = ATTACK_DURATION;
        muzzleFlashTimer = 0.07f;
        casingTimer = 0.55f;
        casingX = player.getPosition().x;
        casingY = player.getPosition().y + 16f;
        casingVelocityX = player.isFacingRight() ? -65f : 65f;
        casingVelocityY = 115f;
    }

    @Override
    public void updateVisual(float dt) {
        if (player.isAttacking) player.attackTimer = Math.max(0f, player.attackTimer - Math.max(0f, dt));
        muzzleFlashTimer = Math.max(0f, muzzleFlashTimer - dt);
        if (casingTimer > 0f) {
            casingTimer = Math.max(0f, casingTimer - dt);
            casingVelocityY -= 420f * dt;
            casingX += casingVelocityX * dt;
            casingY += casingVelocityY * dt;
        }
        if (hasBullet) {
            previousBulletX = bulletPos.x;
            previousBulletY = bulletPos.y;
            bulletTimer -= dt;
            bulletPos.x += bulletVelocity.x * dt;
            bulletPos.y += bulletVelocity.y * dt;
            if (bulletTimer <= 0f) hasBullet = false;
        }
    }

    public void applyNetworkBullet(boolean active, float x, float y, float vx) {
        hasBullet = active;
        if (!active) return;
        bulletPos.set(x, y);
        previousBulletX = x;
        previousBulletY = y;
        bulletVelocity.set(vx, 0f);
        bulletTimer = BULLET_DURATION;
    }

    @Override
    public void directionalAttack(float angle) {
        if (!player.isAttacking() && !player.isSpecialAttacking && !hasBullet && fireRateTimer <= 0f) {
            player.isAttacking = true;
            player.attackTimer = ATTACK_DURATION;
            player.attackAngle = angle;

            // Shoot bullet - WITH FIRE RATE LIMIT
            hasBullet = true;
            bulletTimer = BULLET_DURATION;
            float direction = player.isFacingRight() ? 1f : -1f;
            bulletPos.set(player.fighterPose.backHand.x + (50f * direction), player.fighterPose.backHand.y);
            previousBulletX = bulletPos.x;
            previousBulletY = bulletPos.y;
            bulletVelocity.set(player.isFacingRight() ? BULLET_SPEED : -BULLET_SPEED, 0);
            fireRateTimer = FIRE_RATE; // Add cooldown between shots
            muzzleFlashTimer = 0.07f;
            casingTimer = 0.55f;
            casingX = player.getPosition().x;
            casingY = player.getPosition().y + 16f;
            casingVelocityX = player.isFacingRight() ? -65f : 65f;
            casingVelocityY = 115f;
        }
    }

    @Override
    public String getWeaponName() {
        return "AK47";
    }

    private void drawBullet(ShapeRenderer shapeRenderer) {
        // Bullet body (brass color)
        shapeRenderer.setColor(0.8f, 0.7f, 0.2f, 1f);
        shapeRenderer.circle(bulletPos.x, bulletPos.y, 3f);

        // Bullet trail
        shapeRenderer.setColor(1f, 0.8f, 0.2f, 0.5f);
        shapeRenderer.circle(bulletPos.x - (bulletVelocity.x > 0 ? 8f : -8f), bulletPos.y, 2f);
    }

    private void drawCooldownIndicator(ShapeRenderer shapeRenderer, float gunStartX, float gunStartY, float armDirection) {
        float cooldownProgress = fireRateTimer / FIRE_RATE;
        shapeRenderer.setColor(1f, 0f, 0f, 0.6f);
        shapeRenderer.rect(gunStartX - (10f * armDirection), gunStartY + 10f, 20f * cooldownProgress, 3f);
    }

    private void checkBulletCollision(StickPlayer opponent, int damage) {
        if (opponent == null || opponent.isUnstoppable()) return;

        float bulletRadius = 3f;
        float bx = opponent.getPosition().x - 15f;
        float by = opponent.getPosition().y - 10f;
        float bw = 30f;
        float bh = 50f;

        float minX = Math.min(bulletPos.x, previousBulletX) - bulletRadius;
        float maxX = Math.max(bulletPos.x, previousBulletX) + bulletRadius;
        float minY = Math.min(bulletPos.y, previousBulletY) - bulletRadius;
        float maxY = Math.max(bulletPos.y, previousBulletY) + bulletRadius;
        if (maxX > bx && minX < bx + bw && maxY > by && minY < by + bh) {
            opponent.takeDamage(damage);
            opponent.takeHit();
            opponent.applyKnockback(player.isFacingRight() ? 5f : -5f, 2f);
            hasBullet = false; // Remove bullet on hit
        }
    }
}
