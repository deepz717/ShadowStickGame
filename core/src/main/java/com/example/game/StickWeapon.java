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
    private float defaultStickLength = 38f;
    private float attackStickLength = 54f;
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
    public void render(ShapeRenderer shapeRenderer, FighterPose pose) {
        float armDirection = player.isFacingRight() ? 1f : -1f;
        float angle = pose.weaponAngle;
        float radians = (float)Math.toRadians(angle);
        float length = stickLength;
        float endX = pose.frontHand.x + (float)Math.cos(radians) * length;
        float endY = pose.frontHand.y + (float)Math.sin(radians) * length;
        if (player.isAttacking()) {
            float spinSign = player.weaponSpinDirection;
            float radius = length * 0.78f;
            shapeRenderer.setColor(0.2f, 0.78f, 1f, 0.34f);
            float previousX = pose.frontHand.x + (float)Math.cos(Math.toRadians(angle - spinSign * 125f)) * radius;
            float previousY = pose.frontHand.y + (float)Math.sin(Math.toRadians(angle - spinSign * 125f)) * radius;
            for (int i = 1; i <= 10; i++) {
                float trailAngle = angle - spinSign * (125f - i * 11f);
                float trailRadians = (float)Math.toRadians(trailAngle);
                float nextX = pose.frontHand.x + (float)Math.cos(trailRadians) * radius;
                float nextY = pose.frontHand.y + (float)Math.sin(trailRadians) * radius;
                shapeRenderer.rectLine(previousX, previousY, nextX, nextY, 1.5f - i * 0.06f);
                previousX = nextX;
                previousY = nextY;
            }
        }
        shapeRenderer.setColor(0.22f, 0.11f, 0.055f, 1f);
        shapeRenderer.rectLine(pose.frontHand.x, pose.frontHand.y, endX, endY, 5.2f);
        shapeRenderer.setColor(0.62f, 0.38f, 0.18f, 1f);
        shapeRenderer.rectLine(pose.frontHand.x, pose.frontHand.y, endX, endY, 2.7f);
        shapeRenderer.setColor(0.84f, 0.72f, 0.48f, 1f);
        shapeRenderer.circle(pose.frontHand.x, pose.frontHand.y, 3.2f);
        shapeRenderer.circle(endX, endY, 3.4f);
        float nx = -(endY - pose.frontHand.y) / Math.max(1f, length);
        float ny = (endX - pose.frontHand.x) / Math.max(1f, length);
        shapeRenderer.setColor(0.12f, 0.7f, 0.92f, 1f);
        for (int i = 0; i < 3; i++) {
            float t = 0.12f + i * 0.08f;
            float x = pose.frontHand.x + (endX - pose.frontHand.x) * t;
            float y = pose.frontHand.y + (endY - pose.frontHand.y) * t;
            shapeRenderer.rectLine(x - nx * 3f, y - ny * 3f, x + nx * 3f, y + ny * 3f, 1.1f);
        }
    }

    @Override
    public void attack() {
        directionalAttack(0f);
    }

    @Override
    public void playVisualAttack() {
        if (player.isAttacking) return;
        player.weaponSpinDirection = -player.weaponSpinDirection;
        player.isAttacking = true;
        player.attackTimer = ATTACK_DURATION;
        targetStickLength = attackStickLength;
    }

    @Override
    public void updateVisual(float dt) {
        if (player.isAttacking) player.attackTimer = Math.max(0f, player.attackTimer - Math.max(0f, dt));
        if (Math.abs(stickLength - targetStickLength) > 0.01f)
            stickLength += (targetStickLength - stickLength) * Math.min(1f, stickLerpSpeed * dt);
        else stickLength = targetStickLength;
        if (!player.isAttacking) targetStickLength = defaultStickLength;
    }

    @Override
    public void directionalAttack(float angle) {
        if (!player.isAttacking() && !player.isSpecialAttacking) {
            player.weaponSpinDirection = -player.weaponSpinDirection;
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
        if (opponent == null || opponent.isUnstoppable()) return;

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
