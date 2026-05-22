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
    private final Vector2 bulletPos = new Vector2();
    private final Vector2 bulletVelocity = new Vector2();

    public AK47Weapon(StickPlayer player) {
        super(player);
    }

    @Override
    public void update(float dt, StickPlayer opponent) {
        // Update fire rate timer
        if (fireRateTimer > 0) {
            fireRateTimer -= dt;
        }

        // Update bullet
        if (hasBullet) {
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
    public void render(ShapeRenderer shapeRenderer, float bodyBottomY, float armDirection) {
        float gunStartX = player.getPosition().x + (15f * armDirection);
        float gunStartY = bodyBottomY + 5f;

        // Gun body (dark gray metal)
        shapeRenderer.setColor(0.3f, 0.3f, 0.3f, 1f);
        shapeRenderer.rectLine(gunStartX, gunStartY, gunStartX + (35f * armDirection), gunStartY, 4f);

        // Gun barrel (longer and thinner)
        shapeRenderer.setColor(0.2f, 0.2f, 0.2f, 1f);
        shapeRenderer.rectLine(gunStartX + (35f * armDirection), gunStartY,
            gunStartX + (50f * armDirection), gunStartY, 3f);

        // Gun stock (wooden brown)
        shapeRenderer.setColor(0.5f, 0.3f, 0.1f, 1f);
        shapeRenderer.rectLine(gunStartX - (8f * armDirection), gunStartY, gunStartX, gunStartY, 6f);

        // Magazine (curved magazine typical of AK47)
        shapeRenderer.setColor(0.2f, 0.2f, 0.2f, 1f);
        shapeRenderer.rectLine(gunStartX + (10f * armDirection), gunStartY - 8f,
            gunStartX + (10f * armDirection), gunStartY + 2f, 4f);

        // Curved magazine shape
        shapeRenderer.setColor(0.25f, 0.25f, 0.25f, 1f);
        shapeRenderer.rect(gunStartX + (8f * armDirection), gunStartY - 6f, 4f * armDirection, 12f);

        // Iron sights
        shapeRenderer.setColor(0.1f, 0.1f, 0.1f, 1f);
        shapeRenderer.rectLine(gunStartX + (45f * armDirection), gunStartY - 3f,
            gunStartX + (45f * armDirection), gunStartY + 3f, 2f);

        // Draw bullet
        if (hasBullet) {
            drawBullet(shapeRenderer);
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
    public void directionalAttack(float angle) {
        if (!player.isAttacking() && !player.isSpecialAttacking && !hasBullet && fireRateTimer <= 0f) {
            player.isAttacking = true;
            player.attackTimer = ATTACK_DURATION;
            player.attackAngle = angle;

            // Shoot bullet - WITH FIRE RATE LIMIT
            hasBullet = true;
            bulletTimer = BULLET_DURATION;
            bulletPos.set(player.getPosition().x + (player.isFacingRight() ? 45f : -45f), player.getPosition().y);
            bulletVelocity.set(player.isFacingRight() ? BULLET_SPEED : -BULLET_SPEED, 0);
            fireRateTimer = FIRE_RATE; // Add cooldown between shots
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
        if (opponent.isUnstoppable()) return;

        float bulletRadius = 3f;
        float bx = opponent.getPosition().x - 15f;
        float by = opponent.getPosition().y - 10f;
        float bw = 30f;
        float bh = 50f;

        // Circle-rectangle collision for bullet
        if (bulletPos.x + bulletRadius > bx && bulletPos.x - bulletRadius < bx + bw &&
            bulletPos.y + bulletRadius > by && bulletPos.y - bulletRadius < by + bh) {
            opponent.takeDamage(damage);
            opponent.takeHit();
            opponent.applyKnockback(player.isFacingRight() ? 5f : -5f, 2f);
            hasBullet = false; // Remove bullet on hit
        }
    }
}
