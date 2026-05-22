package com.example.game;

import com.badlogic.gdx.graphics.glutils.ShapeRenderer;

/**
 * Stick Weapon implementation with REDUCED DAMAGE
 */
public class StickWeapon extends Weapon {
    private static final float ATTACK_DURATION = 0.25f;
    private static final int DAMAGE = 8; // DECREASED: from 15 to 8

    // Stick size / grow behavior
    private float stickLength = 20f;
    private float defaultStickLength = 20f;
    private float attackStickLength = 40f;
    private float targetStickLength = defaultStickLength;
    private float stickLerpSpeed = 8f;

    public StickWeapon(StickPlayer player) {
        super(player);
    }

    @Override
    public void update(float dt, StickPlayer opponent) {
        // Smoothly interpolate stick length
        if (Math.abs(stickLength - targetStickLength) > 0.01f) {
            stickLength += (targetStickLength - stickLength) * Math.min(1f, stickLerpSpeed * dt);
        } else {
            stickLength = targetStickLength;
        }

        if (!player.isAttacking() && targetStickLength != defaultStickLength) {
            targetStickLength = defaultStickLength;
        }

        // Attack timer
        if (player.isAttacking()) {
            player.attackTimer -= dt;
            if (player.attackTimer <= 0f) {
                player.isAttacking = false;
            } else {
                if (player.attackTimer > ATTACK_DURATION - 0.12f) {
                    checkAttackCollision(opponent, DAMAGE);
                }
            }
        }
    }

    @Override
    public void render(ShapeRenderer shapeRenderer, float bodyBottomY, float armDirection) {
        float drawStickLength = this.stickLength;
        float stickEndX = player.getPosition().x + ((15 + drawStickLength) * armDirection);
        float stickEndY = bodyBottomY + 5f + player.attackAngle;

        // Brown stick
        shapeRenderer.setColor(0.5f, 0.3f, 0.1f, 1f);
        shapeRenderer.rectLine(player.getPosition().x + (15f * armDirection), bodyBottomY + 5f,
            stickEndX, stickEndY, 3f);
    }

    @Override
    public void attack() {
        directionalAttack(0f);
    }

    @Override
    public void directionalAttack(float angle) {
        if (!player.isAttacking() && !player.isSpecialAttacking) {
            player.isAttacking = true;
            player.attackTimer = ATTACK_DURATION;
            player.attackAngle = angle;
            targetStickLength = attackStickLength;
        }
    }

    @Override
    public String getWeaponName() {
        return "STICK";
    }

    private void checkAttackCollision(StickPlayer opponent, int damage) {
        if (opponent.isUnstoppable()) return;

        float reach = player.isSpecialAttacking ? 75f : 55f;
        float signedReach = player.isFacingRight() ? reach : -reach;

        float attackHeight = 30f + Math.abs(player.attackAngle) / 1.5f;
        float attackY = player.getPosition().y - 5f + (player.attackAngle * 0.2f);

        float ax = (player.isFacingRight() ? player.getPosition().x + 10f : player.getPosition().x + signedReach - 10f);
        float aw = Math.abs(signedReach) - 20f;
        float ay = attackY;
        float ah = attackHeight;

        float bx = opponent.getPosition().x - 15f;
        float by = opponent.getPosition().y - 10f;
        float bw = 30f;
        float bh = 50f;

        if (ax < bx + bw && ax + aw > bx && ay < by + bh && ay + ah > by) {
            opponent.takeDamage(damage); // NOW DOES 8 DAMAGE (was 15)
            opponent.takeHit();

            float knockbackX = (player.isFacingRight() ? 4f : -4f) + (player.attackAngle * 0.05f);
            float knockbackY = 3f + Math.abs(player.attackAngle) * 0.05f;
            opponent.applyKnockback(knockbackX, knockbackY);
        }
    }
}
