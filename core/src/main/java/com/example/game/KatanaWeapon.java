package com.example.game;

import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;

/**
 * Realistic Katana - Properly sized with authentic Japanese sword design
 * FIXED: Left-side animation now swings correctly from the left side
 */
public class KatanaWeapon extends Weapon {
    private static final float ATTACK_DURATION = 0.3f;
    private static final int DAMAGE = 15;
    private static final int BLEED_DAMAGE = 3;
    private static final float BLEED_DURATION = 3f;

    // PROPERLY SIZED katana proportions (scaled for stick figure game)
    private static final float BLADE_LENGTH = 45f;        // Reduced from 60f
    private static final float KISSAKI_LENGTH = 6f;       // Tip length
    private static final float NAKAGO_LENGTH = 10f;       // Tang length (inside handle)
    private static final float TSUKA_LENGTH = 15f;        // SHORTENED handle length (from 24f)
    private static final float TSUBA_WIDTH = 3f;          // Guard width
    private static final float BLADE_WIDTH = 2f;          // Blade thickness at base
    private static final float TIP_WIDTH = 0.8f;          // Blade thickness at tip

    private float attackTimer = 0f;
    private boolean isAttacking = false;
    private float swingArc = 0f;

    public KatanaWeapon(StickPlayer player) {
        super(player);
    }

    @Override
    public void update(float dt, StickPlayer opponent) {
        if (isAttacking) {
            attackTimer -= dt;
            swingArc = 1f - (attackTimer / ATTACK_DURATION);

            if (attackTimer <= 0f) {
                isAttacking = false;
                player.isAttacking = false;
                swingArc = 0f;
            }

            if (attackTimer > ATTACK_DURATION - 0.18f) {
                checkAttackCollision(opponent);
            }
        }
    }

    @Override
    public void render(ShapeRenderer shapeRenderer, float bodyBottomY, float armDirection) {
        float handX = player.getPosition().x + (10f * armDirection); // Closer to body
        float handY = bodyBottomY + 6f; // Better hand position

        if (isAttacking) {
            renderAttackingKatana(shapeRenderer, handX, handY, armDirection);
        } else {
            renderIdleKatana(shapeRenderer, handX, handY, armDirection);
        }
    }

    private void renderAttackingKatana(ShapeRenderer shapeRenderer, float handX, float handY, float armDirection) {
        // Calculate swing animation - FIXED for left side
        float swingAngle;
        if (armDirection > 0) { // Facing right
            swingAngle = -50f + (swingArc * 100f); // Swing from left to right
        } else { // Facing left - FIXED: Swing from right to left
            swingAngle = 230f - (swingArc * 100f); // Start at 230°, end at 130°
        }

        // Apply attack angle influence (reduced)
        float bladeAngle = swingAngle + (player.attackAngle * 0.5f);
        float radAngle = MathUtils.degreesToRadians * bladeAngle;

        // Base position at hand - katana starts from hand
        float baseX = handX;
        float baseY = handY;

        // Calculate blade end point
        float bladeEndX = baseX + (float)Math.cos(radAngle) * BLADE_LENGTH;
        float bladeEndY = baseY + (float)Math.sin(radAngle) * BLADE_LENGTH;

        // Draw properly sized katana
        drawKatanaBlade(shapeRenderer, baseX, baseY, bladeEndX, bladeEndY, armDirection, true);
        drawSwingTrail(shapeRenderer, baseX, baseY, bladeEndX, bladeEndY, swingArc);
    }

    private void renderIdleKatana(ShapeRenderer shapeRenderer, float handX, float handY, float armDirection) {
        // Idle position - katana held closer to body, more vertical
        float idleAngle;
        if (armDirection > 0) {
            idleAngle = -15f; // Right-facing: angled slightly back
        } else {
            idleAngle = 195f; // Left-facing: mirrored angle
        }
        float radAngle = MathUtils.degreesToRadians * idleAngle;

        float baseX = handX;
        float baseY = handY;

        float bladeEndX = baseX + (float)Math.cos(radAngle) * BLADE_LENGTH;
        float bladeEndY = baseY + (float)Math.sin(radAngle) * BLADE_LENGTH;

        drawKatanaBlade(shapeRenderer, baseX, baseY, bladeEndX, bladeEndY, armDirection, false);
    }

    private void drawKatanaBlade(ShapeRenderer shapeRenderer, float startX, float startY,
                                 float endX, float endY, float armDirection, boolean isAttacking) {

        // Calculate blade direction vector
        float bladeDirX = endX - startX;
        float bladeDirY = endY - startY;
        float bladeLength = (float)Math.sqrt(bladeDirX * bladeDirX + bladeDirY * bladeDirY);
        bladeDirX /= bladeLength;
        bladeDirY /= bladeLength;

        // Perpendicular vector for blade width
        float perpX = -bladeDirY;
        float perpY = bladeDirX;

        // Blade components - PROPERLY SIZED
        float kissakiStart = BLADE_LENGTH - KISSAKI_LENGTH;
        float nakagoStart = TSUKA_LENGTH; // Tang starts after handle

        // 1. TSUKA (Handle) - SHORTENED and thinner
        float tsukaStartX = startX;
        float tsukaStartY = startY;
        shapeRenderer.setColor(0.25f, 0.15f, 0.08f, 1f); // Darker wood color
        shapeRenderer.rectLine(tsukaStartX, tsukaStartY,
            tsukaStartX - bladeDirX * TSUKA_LENGTH, tsukaStartY - bladeDirY * TSUKA_LENGTH,
            2.2f); // Thinner handle

        // 2. ITO (Handle wrapping) - simplified pattern
        shapeRenderer.setColor(0.8f, 0.15f, 0.15f, 1f); // Brighter red
        for (int i = 0; i < 4; i++) { // Fewer wraps for shorter handle
            float wrapPos = i * (TSUKA_LENGTH / 4f);
            float wrapX = tsukaStartX - bladeDirX * wrapPos;
            float wrapY = tsukaStartY - bladeDirY * wrapPos;
            shapeRenderer.rectLine(wrapX - perpX * 1.2f, wrapY - perpY * 1.2f,
                wrapX + perpX * 1.2f, wrapY + perpY * 1.2f,
                0.8f); // Thinner wraps
        }

        // 3. TSUBA (Guard) - smaller and centered
        shapeRenderer.setColor(0.7f, 0.6f, 0.2f, 1f); // Muted brass
        float tsubaX = startX;
        float tsubaY = startY;
        shapeRenderer.rectLine(tsubaX - perpX * TSUBA_WIDTH, tsubaY - perpY * TSUBA_WIDTH,
            tsubaX + perpX * TSUBA_WIDTH, tsubaY + perpY * TSUBA_WIDTH,
            1.5f); // Thinner guard

        // 4. NAKAGO (Tang - inside handle)
        shapeRenderer.setColor(0.35f, 0.3f, 0.25f, 1f); // Dark steel
        shapeRenderer.rectLine(startX, startY,
            startX + bladeDirX * nakagoStart, startY + bladeDirY * nakagoStart,
            1.5f); // Thinner tang

        // 5. MAIN BLADE with proper tapering
        for (float pos = nakagoStart; pos < kissakiStart; pos += 4f) { // More segments for smoothness
            float progress = (pos - nakagoStart) / (kissakiStart - nakagoStart);
            float width = BLADE_WIDTH * (1f - progress * 0.7f); // More aggressive taper

            float segX = startX + bladeDirX * pos;
            float segY = startY + bladeDirY * pos;

            // Blade steel with polished look
            float steelBrightness = 0.7f + progress * 0.2f;
            shapeRenderer.setColor(steelBrightness, steelBrightness, steelBrightness + 0.1f, 1f);
            shapeRenderer.rectLine(segX - perpX * width, segY - perpY * width,
                segX + perpX * width, segY + perpY * width,
                1.2f);

            // Subtle HAMON line (temper line)
            if (progress > 0.2f && progress < 0.7f && Math.random() > 0.8f) {
                shapeRenderer.setColor(0.95f, 0.95f, 0.9f, 0.4f);
                shapeRenderer.rectLine(segX - perpX * (width - 0.2f), segY - perpY * (width - 0.2f),
                    segX + perpX * (width - 0.2f), segY + perpY * (width - 0.2f),
                    0.3f);
            }
        }

        // 6. KISSAKI (Tip) - properly proportioned
        shapeRenderer.setColor(0.9f, 0.9f, 1f, 1f); // Bright polished tip
        float tipBaseX = startX + bladeDirX * kissakiStart;
        float tipBaseY = startY + bladeDirY * kissakiStart;

        // Draw triangular tip with proper proportions
        shapeRenderer.triangle(
            tipBaseX - perpX * TIP_WIDTH, tipBaseY - perpY * TIP_WIDTH,
            tipBaseX + perpX * TIP_WIDTH, tipBaseY + perpY * TIP_WIDTH,
            endX, endY
        );

        // 7. SHINOGI (Blade ridge line) - subtle effect
        shapeRenderer.setColor(1f, 1f, 1f, 0.6f);
        for (float pos = nakagoStart + 3f; pos < kissakiStart - 1f; pos += 6f) {
            float segX = startX + bladeDirX * pos;
            float segY = startY + bladeDirY * pos;
            float width = BLADE_WIDTH * (1f - ((pos - nakagoStart) / (kissakiStart - nakagoStart)) * 0.7f);

            shapeRenderer.rectLine(segX - perpX * width * 0.4f, segY - perpY * width * 0.4f,
                segX + perpX * width * 0.4f, segY + perpY * width * 0.4f,
                0.2f);
        }

        // 8. MENUKI (Handle ornaments) - smaller and subtle
        shapeRenderer.setColor(0.8f, 0.7f, 0.3f, 1f); // Softer gold
        float menukiX = startX - bladeDirX * (TSUKA_LENGTH * 0.4f);
        float menukiY = startY - bladeDirY * (TSUKA_LENGTH * 0.4f);
        shapeRenderer.circle(menukiX, menukiY, 0.6f); // Smaller ornament

        menukiX = startX - bladeDirX * (TSUKA_LENGTH * 0.6f);
        menukiY = startY - bladeDirY * (TSUKA_LENGTH * 0.6f);
        shapeRenderer.circle(menukiX, menukiY, 0.6f);
    }

    private void drawSwingTrail(ShapeRenderer shapeRenderer, float startX, float startY,
                                float endX, float endY, float swingProgress) {
        if (swingProgress > 0.2f && swingProgress < 0.8f) {
            float trailAlpha = 0.3f * (1f - Math.abs(swingProgress - 0.5f) * 2f);

            // Simpler trail effect
            for (int i = 0; i < 2; i++) {
                float trailOffset = (i - 0.5f) * 2f;
                float perpX = -(endY - startY);
                float perpY = (endX - startX);
                float length = (float)Math.sqrt(perpX * perpX + perpY * perpY);
                perpX /= length;
                perpY /= length;

                shapeRenderer.setColor(0.4f, 0.6f, 1f, trailAlpha * (1f - i * 0.5f));
                shapeRenderer.rectLine(startX + perpX * trailOffset, startY + perpY * trailOffset,
                    endX + perpX * trailOffset, endY + perpY * trailOffset,
                    0.8f);
            }
        }
    }

    @Override
    public void attack() {
        if (!isAttacking && !player.isSpecialAttacking) {
            startAttack();
        }
    }

    @Override
    public void directionalAttack(float angle) {
        if (!isAttacking && !player.isSpecialAttacking) {
            startAttack();
            player.attackAngle = angle * 0.7f; // Reduced angle influence for katana
        }
    }

    private void startAttack() {
        isAttacking = true;
        attackTimer = ATTACK_DURATION;
        player.isAttacking = true;
        player.attackTimer = ATTACK_DURATION;
        swingArc = 0f;
    }

    @Override
    public String getWeaponName() {
        return "KATANA";
    }

    private void checkAttackCollision(StickPlayer opponent) {
        if (opponent.isUnstoppable()) return;

        float armDirection = player.isFacingRight() ? 1f : -1f;

        // Arc-based collision detection - FIXED for left side
        float attackAngle;
        if (armDirection > 0) {
            attackAngle = -50f + (swingArc * 100f);
        } else {
            attackAngle = 230f - (swingArc * 100f); // FIXED: Mirror the swing for left side
        }

        float finalAngle = attackAngle + (player.attackAngle * 0.5f);
        float radAngle = MathUtils.degreesToRadians * finalAngle;

        // Calculate blade position
        float bladeStartX = player.getPosition().x + (10f * armDirection);
        float bladeStartY = player.getPosition().y + 6f;
        float bladeEndX = bladeStartX + (float)Math.cos(radAngle) * BLADE_LENGTH;
        float bladeEndY = bladeStartY + (float)Math.sin(radAngle) * BLADE_LENGTH;

        // Opponent hitbox
        float bx = opponent.getPosition().x - 15f;
        float by = opponent.getPosition().y - 10f;
        float bw = 30f;
        float bh = 50f;

        // Check line-rectangle collision
        if (lineRectIntersection(bladeStartX, bladeStartY, bladeEndX, bladeEndY, bx, by, bw, bh)) {
            opponent.takeDamage(DAMAGE);
            opponent.takeHit();

            if (opponent instanceof EnhancedStickPlayer) {
                ((EnhancedStickPlayer)opponent).applyBleed(BLEED_DAMAGE, BLEED_DURATION);
            }

            // Directional knockback - FIXED for left side
            float knockbackX = (float)Math.cos(radAngle) * 7f;
            float knockbackY = (float)Math.sin(radAngle) * 5f;
            opponent.applyKnockback(knockbackX, knockbackY);

            if (player instanceof EnhancedStickPlayer) {
                ((EnhancedStickPlayer)player).registerHit();
            }
        }
    }

    private boolean lineRectIntersection(float x1, float y1, float x2, float y2,
                                         float rx, float ry, float rw, float rh) {
        return lineLineIntersection(x1, y1, x2, y2, rx, ry, rx + rw, ry) ||
            lineLineIntersection(x1, y1, x2, y2, rx + rw, ry, rx + rw, ry + rh) ||
            lineLineIntersection(x1, y1, x2, y2, rx + rw, ry + rh, rx, ry + rh) ||
            lineLineIntersection(x1, y1, x2, y2, rx, ry + rh, rx, ry);
    }

    private boolean lineLineIntersection(float x1, float y1, float x2, float y2,
                                         float x3, float y3, float x4, float y4) {
        float uA = ((x4-x3)*(y1-y3) - (y4-y3)*(x1-x3)) / ((y4-y3)*(x2-x1) - (x4-x3)*(y2-y1));
        float uB = ((x2-x1)*(y1-y3) - (y2-y1)*(x1-x3)) / ((y4-y3)*(x2-x1) - (x4-x3)*(y2-y1));
        return uA >= 0 && uA <= 1 && uB >= 0 && uB <= 1;
    }
}
