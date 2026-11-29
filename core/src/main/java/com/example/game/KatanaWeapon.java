package com.example.game;

import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;

/**
 * Realistic Katana - Properly sized with authentic Japanese sword design
 * FIXED: Left-side animation now swings correctly from the left side
 */
public class KatanaWeapon extends Weapon {
    private static final float LIGHT_ATTACK_DURATION = 0.62f;
    private static final float HEAVY_ATTACK_DURATION = 0.98f;
    private static final float COMBO_WINDOW = 1.3f;
    private static final int DAMAGE = 15;
    private static final int HEAVY_STAGE_DAMAGE = 10;
    private static final int BLEED_DAMAGE = 3;
    private static final float BLEED_DURATION = 3f;

    // PROPERLY SIZED katana proportions (scaled for stick figure game)
    private static final float BLADE_LENGTH = 45f;        // Reduced from 60f
    private static final float KISSAKI_LENGTH = 6f;       // Tip length
    private static final float NAKAGO_LENGTH = 10f;       // Tang length (inside handle)
    private static final float TSUKA_LENGTH = 15f;        // SHORTENED handle length (from 24f)
    private static final float TSUBA_WIDTH = 5.5f;
    private static final float BLADE_WIDTH = 3.4f;
    private static final float TIP_WIDTH = 0.6f;

    private float attackTimer = 0f;
    private float attackDuration = LIGHT_ATTACK_DURATION;
    private float comboWindowTimer;
    private int nextComboStep;
    private int hitStageMask;
    private AttackStyle attackStyle = AttackStyle.FORWARD_HORIZONTAL;
    private boolean isAttacking = false;
    private float swingArc = 0f;
    private float impactTimer;
    private float impactX, impactY;

    public enum AttackStyle {
        FORWARD_HORIZONTAL,
        BACKWARD_HORIZONTAL,
        DIAGONAL_UP,
        DIAGONAL_DOWN,
        OVERHEAD,
        HEAVY_TWO_STAGE
    }

    public KatanaWeapon(StickPlayer player) {
        super(player);
    }

    @Override
    public void update(float dt, StickPlayer opponent) {
        impactTimer = Math.max(0f, impactTimer - dt);
        if (comboWindowTimer > 0f && !isAttacking) {
            comboWindowTimer = Math.max(0f, comboWindowTimer - dt);
            if (comboWindowTimer == 0f) nextComboStep = 0;
        }
        if (isAttacking) {
            attackTimer -= dt;
            swingArc = getAttackProgress();
            player.attackTimer = Math.max(0f, attackTimer);

            if (attackTimer <= 0f) {
                isAttacking = false;
                player.isAttacking = false;
                player.attackTimer = 0f;
                swingArc = 0f;
                comboWindowTimer = COMBO_WINDOW;
            }

            int hitStage = getActiveHitStage(swingArc);
            if (hitStage != 0 && !hasHitStage(hitStage) && checkAttackCollision(opponent,
                attackStyle == AttackStyle.HEAVY_TWO_STAGE ? HEAVY_STAGE_DAMAGE : DAMAGE)) {
                hitStageMask |= 1 << (hitStage - 1);
            }
        }
    }

    @Override
    public void updateVisual(float dt) {
        impactTimer = Math.max(0f, impactTimer - dt);
        if (!isAttacking) return;
        attackTimer -= dt;
        swingArc = getAttackProgress();
        player.attackTimer = Math.max(0f, attackTimer);
        if (attackTimer <= 0f) {
            isAttacking = false;
            player.isAttacking = false;
            player.attackTimer = 0f;
            swingArc = 0f;
        }
    }

    @Override
    public void playVisualAttack() {
        startAttack(AttackStyle.FORWARD_HORIZONTAL);
    }

    public void playVisualAttack(int serverAttackVariant) {
        AttackStyle[] styles = AttackStyle.values();
        int index = Math.max(0, Math.min(styles.length - 1, serverAttackVariant));
        startAttack(styles[index]);
    }

    @Override
    public void render(ShapeRenderer shapeRenderer, FighterPose pose) {
        float armDirection = player.isFacingRight() ? 1f : -1f;
        float handX = pose.frontHand.x;
        float handY = pose.frontHand.y;

        if (isAttacking) {
            renderAttackingKatana(shapeRenderer, handX, handY, armDirection);
        } else {
            renderIdleKatana(shapeRenderer, handX, handY, armDirection);
        }
        if (impactTimer > 0f) drawImpactSparks(shapeRenderer);
    }

    private void drawImpactSparks(ShapeRenderer sr) {
        float fade = impactTimer / 0.16f;
        sr.setColor(1f, 0.82f, 0.32f, fade);
        for (int i = 0; i < 6; i++) {
            float angle = (float)Math.toRadians(i * 60f + swingArc * 80f);
            float dx = (float)Math.cos(angle), dy = (float)Math.sin(angle);
            sr.rectLine(impactX + dx * 3f, impactY + dy * 3f,
                impactX + dx * (8f + (1f - fade) * 10f), impactY + dy * (8f + (1f - fade) * 10f), 1.5f);
        }
    }

    private void renderAttackingKatana(ShapeRenderer shapeRenderer, float handX, float handY, float armDirection) {
        float bladeAngle = getSwingAngle();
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
        if (player.isCrouching()) {
            renderGuardKatana(shapeRenderer, handX, handY, armDirection);
            return;
        }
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

    private void renderGuardKatana(ShapeRenderer sr, float handX, float handY, float armDirection) {
        float bladeAngle = armDirection > 0f ? 28f : 152f;
        float radians = MathUtils.degreesToRadians * bladeAngle;
        float endX = handX + (float)Math.cos(radians) * BLADE_LENGTH;
        float endY = handY + (float)Math.sin(radians) * BLADE_LENGTH;
        drawKatanaBlade(sr, handX, handY, endX, endY, armDirection, false);
        sr.setColor(0.2f, 0.78f, 1f, 0.9f);
        sr.circle(handX, handY, 4.4f);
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
        shapeRenderer.setColor(0.16f, 0.085f, 0.045f, 1f);
        shapeRenderer.rectLine(tsukaStartX, tsukaStartY,
            tsukaStartX - bladeDirX * TSUKA_LENGTH, tsukaStartY - bladeDirY * TSUKA_LENGTH,
            4.8f);
        shapeRenderer.setColor(0.52f, 0.28f, 0.14f, 1f);
        shapeRenderer.rectLine(tsukaStartX, tsukaStartY,
            tsukaStartX - bladeDirX * TSUKA_LENGTH, tsukaStartY - bladeDirY * TSUKA_LENGTH, 2.8f);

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
        shapeRenderer.setColor(0.86f, 0.68f, 0.25f, 1f);
        float tsubaX = startX;
        float tsubaY = startY;
        shapeRenderer.rectLine(tsubaX - perpX * TSUBA_WIDTH, tsubaY - perpY * TSUBA_WIDTH,
            tsubaX + perpX * TSUBA_WIDTH, tsubaY + perpY * TSUBA_WIDTH,
            2.8f);
        float pommelX = startX - bladeDirX * TSUKA_LENGTH;
        float pommelY = startY - bladeDirY * TSUKA_LENGTH;
        shapeRenderer.setColor(0.86f, 0.68f, 0.25f, 1f);
        shapeRenderer.circle(pommelX, pommelY, 2.8f);

        // 4. NAKAGO (Tang - inside handle)
        shapeRenderer.setColor(0.35f, 0.3f, 0.25f, 1f); // Dark steel
        shapeRenderer.rectLine(startX, startY,
            startX + bladeDirX * nakagoStart, startY + bladeDirY * nakagoStart,
            1.5f); // Thinner tang

        // Full tapered blade face: dark steel edge, cool metal body and a bright ridge.
        float bladeBaseX = startX + bladeDirX * nakagoStart;
        float bladeBaseY = startY + bladeDirY * nakagoStart;
        float bladeTipBaseX = startX + bladeDirX * kissakiStart;
        float bladeTipBaseY = startY + bladeDirY * kissakiStart;
        shapeRenderer.setColor(0.19f, 0.28f, 0.38f, 1f);
        shapeRenderer.triangle(bladeBaseX - perpX * BLADE_WIDTH, bladeBaseY - perpY * BLADE_WIDTH,
            bladeBaseX + perpX * BLADE_WIDTH, bladeBaseY + perpY * BLADE_WIDTH, endX, endY);
        shapeRenderer.setColor(0.76f, 0.84f, 0.91f, 1f);
        shapeRenderer.triangle(bladeBaseX - perpX * (BLADE_WIDTH * 0.54f), bladeBaseY - perpY * (BLADE_WIDTH * 0.54f),
            bladeBaseX + perpX * (BLADE_WIDTH * 0.54f), bladeBaseY + perpY * (BLADE_WIDTH * 0.54f),
            bladeTipBaseX + perpX * TIP_WIDTH, bladeTipBaseY + perpY * TIP_WIDTH);
        shapeRenderer.setColor(0.95f, 0.98f, 1f, 1f);
        shapeRenderer.rectLine(bladeBaseX + perpX * 0.55f, bladeBaseY + perpY * 0.55f,
            bladeTipBaseX + perpX * 0.1f, bladeTipBaseY + perpY * 0.1f, 0.9f);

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
        if (getActiveHitStage(swingProgress) != 0) {
            float angle = (float)Math.atan2(endY - startY, endX - startX);
            float sign = getSwingDirection();
            float radius = BLADE_LENGTH * 0.82f;
            float arc = attackStyle == AttackStyle.HEAVY_TWO_STAGE ? 0.9f : 0.68f;
            float previousX = startX + (float)Math.cos(angle - sign * arc) * radius;
            float previousY = startY + (float)Math.sin(angle - sign * arc) * radius;
            for (int i = 1; i <= 9; i++) {
                float a = angle - sign * (arc - i * (arc / 9f));
                float x = startX + (float)Math.cos(a) * radius;
                float y = startY + (float)Math.sin(a) * radius;
                float alpha = (1f - i / 10f) * (0.28f + (1f - Math.abs(swingProgress - 0.5f) * 2f) * 0.42f);
                if (attackStyle == AttackStyle.HEAVY_TWO_STAGE) shapeRenderer.setColor(1f, 0.66f, 0.24f, alpha);
                else if (attackStyle == AttackStyle.DIAGONAL_UP) shapeRenderer.setColor(0.48f, 0.86f, 1f, alpha);
                else shapeRenderer.setColor(0.28f, 0.72f, 1f, alpha);
                shapeRenderer.rectLine(previousX, previousY, x, y,
                    (attackStyle == AttackStyle.HEAVY_TWO_STAGE ? 3.3f : 2.8f) - i * 0.17f);
                previousX = x;
                previousY = y;
            }
        }
    }

    @Override
    public void attack() {
        if (!isAttacking && !player.isSpecialAttacking) {
            startAttack(nextComboStyle());
        }
    }

    @Override
    public void directionalAttack(float angle) {
        if (!isAttacking && !player.isSpecialAttacking) {
            if (angle > 18f) startAttack(AttackStyle.DIAGONAL_UP);
            else if (angle < -18f) startAttack(AttackStyle.DIAGONAL_DOWN);
            else startAttack(nextComboStyle());
        }
    }

    private AttackStyle nextComboStyle() {
        if (comboWindowTimer <= 0f) nextComboStep = 0;
        AttackStyle[] sequence = AttackStyle.values();
        AttackStyle selected = sequence[nextComboStep];
        nextComboStep = (nextComboStep + 1) % sequence.length;
        comboWindowTimer = COMBO_WINDOW;
        return selected;
    }

    private void startAttack(AttackStyle style) {
        attackStyle = style;
        isAttacking = true;
        attackDuration = style == AttackStyle.HEAVY_TWO_STAGE ? HEAVY_ATTACK_DURATION : LIGHT_ATTACK_DURATION;
        attackTimer = attackDuration;
        player.isAttacking = true;
        player.attackTimer = attackDuration;
        swingArc = 0f;
        hitStageMask = 0;
        comboWindowTimer = COMBO_WINDOW;
    }

    public float getAttackProgress() {
        return isAttacking && attackDuration > 0f
            ? MathUtils.clamp(1f - attackTimer / attackDuration, 0f, 1f) : swingArc;
    }

    public AttackStyle getAttackStyle() { return attackStyle; }
    public boolean isHeavyAttack() { return attackStyle == AttackStyle.HEAVY_TWO_STAGE; }
    public int getNextComboStep() { return nextComboStep; }

    public float getSwingAngle() {
        float progress = getAttackProgress();
        float angle;
        switch (attackStyle) {
            case BACKWARD_HORIZONTAL:
                angle = interpolateArc(145f, 255f, progress, 0.2f, 0.76f);
                break;
            case DIAGONAL_UP:
                angle = interpolateArc(-145f, 48f, progress, 0.2f, 0.76f);
                break;
            case DIAGONAL_DOWN:
                angle = interpolateArc(48f, -145f, progress, 0.2f, 0.76f);
                break;
            case OVERHEAD:
                angle = interpolateArc(145f, -55f, progress, 0.2f, 0.76f);
                break;
            case HEAVY_TWO_STAGE:
                if (progress < 0.28f) angle = -150f + smooth(progress / 0.28f) * 20f;
                else if (progress < 0.46f) angle = interpolateArc(-130f, -10f, progress, 0.28f, 0.46f);
                else if (progress < 0.58f) angle = -10f;
                else angle = interpolateArc(-10f, 74f, progress, 0.58f, 0.82f);
                break;
            case FORWARD_HORIZONTAL:
            default:
                angle = interpolateArc(-112f, 12f, progress, 0.2f, 0.76f);
                break;
        }
        return player.isFacingRight() ? angle : 180f - angle;
    }

    public float getSwingDirection() {
        float direction = attackStyle == AttackStyle.DIAGONAL_DOWN || attackStyle == AttackStyle.OVERHEAD ? -1f : 1f;
        return player.isFacingRight() ? direction : -direction;
    }

    public float getAnticipation() {
        return 1f - smooth(MathUtils.clamp(getAttackProgress() / 0.24f, 0f, 1f));
    }

    public float getBodyLift() {
        switch (attackStyle) {
            case DIAGONAL_UP: return 1f;
            case DIAGONAL_DOWN: return -1f;
            case OVERHEAD: return -0.45f;
            case HEAVY_TWO_STAGE: return 0.65f;
            default: return 0f;
        }
    }

    private float interpolateArc(float from, float to, float progress, float start, float end) {
        float t = MathUtils.clamp((progress - start) / (end - start), 0f, 1f);
        return from + (to - from) * smooth(t);
    }

    private float smooth(float t) { return t * t * (3f - 2f * t); }

    private int getActiveHitStage(float progress) {
        if (attackStyle == AttackStyle.HEAVY_TWO_STAGE) {
            if (progress >= 0.29f && progress <= 0.45f) return 1;
            if (progress >= 0.60f && progress <= 0.79f) return 2;
            return 0;
        }
        return progress >= 0.25f && progress <= 0.74f ? 1 : 0;
    }

    private boolean hasHitStage(int stage) { return (hitStageMask & (1 << (stage - 1))) != 0; }

    @Override
    public String getWeaponName() {
        return "KATANA";
    }

    private boolean checkAttackCollision(StickPlayer opponent, int damage) {
        if (opponent == null || opponent.isUnstoppable()) return false;

        FighterPose pose = player.getFighterPose();
        pose.build(player);
        float bladeStartX = pose.frontHand.x;
        float bladeStartY = pose.frontHand.y;
        float radAngle = MathUtils.degreesToRadians * getSwingAngle();
        float bladeEndX = bladeStartX + (float)Math.cos(radAngle) * BLADE_LENGTH;
        float bladeEndY = bladeStartY + (float)Math.sin(radAngle) * BLADE_LENGTH;

        // Opponent hitbox
        float bx = opponent.getPosition().x - 15f;
        float by = opponent.getPosition().y - 10f;
        float bw = 30f;
        float bh = 50f;

        // Check line-rectangle collision
        if (lineRectIntersection(bladeStartX, bladeStartY, bladeEndX, bladeEndY, bx, by, bw, bh)) {
            impactX = MathUtils.clamp(bladeEndX, bx, bx + bw);
            impactY = MathUtils.clamp(bladeEndY, by, by + bh);
            impactTimer = 0.16f;
            opponent.takeDamage(damage);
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
            if (player.screenShake != null) player.screenShake.shake(isHeavyAttack() ? 4.5f : 2.2f, isHeavyAttack() ? 0.18f : 0.1f);
            return true;
        }
        return false;
    }

    private boolean lineRectIntersection(float x1, float y1, float x2, float y2,
                                         float rx, float ry, float rw, float rh) {
        if (x1 >= rx && x1 <= rx + rw && y1 >= ry && y1 <= ry + rh) return true;
        if (x2 >= rx && x2 <= rx + rw && y2 >= ry && y2 <= ry + rh) return true;
        return lineLineIntersection(x1, y1, x2, y2, rx, ry, rx + rw, ry) ||
            lineLineIntersection(x1, y1, x2, y2, rx + rw, ry, rx + rw, ry + rh) ||
            lineLineIntersection(x1, y1, x2, y2, rx + rw, ry + rh, rx, ry + rh) ||
            lineLineIntersection(x1, y1, x2, y2, rx, ry + rh, rx, ry);
    }

    private boolean lineLineIntersection(float x1, float y1, float x2, float y2,
                                         float x3, float y3, float x4, float y4) {
        float denominator = ((y4-y3)*(x2-x1) - (x4-x3)*(y2-y1));
        if (Math.abs(denominator) < 0.0001f) return false;
        float uA = ((x4-x3)*(y1-y3) - (y4-y3)*(x1-x3)) / denominator;
        float uB = ((x2-x1)*(y1-y3) - (y2-y1)*(x1-x3)) / denominator;
        return uA >= 0 && uA <= 1 && uB >= 0 && uB <= 1;
    }
}
