package com.example.game;

import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Vector2;

/** Reusable, procedural, joint-based pose shared by the fighter and its weapon. */
public final class FighterPose {
    public enum State { IDLE, WALK, RUN, JUMP, LAND, ATTACK, EQUIP, HIT, KNOCKBACK, BLOCK, DODGE, DEATH }

    public final Vector2 head = new Vector2(), neck = new Vector2(), chest = new Vector2(), pelvis = new Vector2();
    public final Vector2 frontShoulder = new Vector2(), frontElbow = new Vector2(), frontHand = new Vector2();
    public final Vector2 backShoulder = new Vector2(), backElbow = new Vector2(), backHand = new Vector2();
    public final Vector2 frontHip = new Vector2(), frontKnee = new Vector2(), frontAnkle = new Vector2(), frontFoot = new Vector2();
    public final Vector2 backHip = new Vector2(), backKnee = new Vector2(), backAnkle = new Vector2(), backFoot = new Vector2();
    public State state = State.IDLE;
    public float weaponAngle;
    private float clock, landTime;
    private boolean wasAirborne;
    private float torsoLean;

    public void update(StickPlayer p, float dt) {
        clock += dt;
        boolean airborne = p.isJumping || p.position.y > StickPlayer.GROUND_Y + 0.5f;
        if (wasAirborne && !airborne) landTime = 0.16f;
        wasAirborne = airborne;
        landTime = Math.max(0f, landTime - dt);
        if (p.health <= 0) state = State.DEATH;
        else if (p.isHit) state = Math.abs(p.velocity.x) > 180f ? State.KNOCKBACK : State.HIT;
        else if (p.isFlipping) state = State.DODGE;
        else if (airborne) state = State.JUMP;
        else if (p.isAttacking || p.isSpecialAttacking) state = State.ATTACK;
        else if (p.weaponEquipTimer > 0f) state = State.EQUIP;
        else if (p.isCrouching) state = State.BLOCK;
        else if (landTime > 0f) state = State.LAND;
        else if (Math.abs(p.velocity.x) > 300f) state = State.RUN;
        else if (p.isMoving) state = State.WALK;
        else state = State.IDLE;
        float targetLean = p.isHit ? -0.32f : p.isAttacking ? 0.34f : p.isJumping ? 0.07f : 0f;
        torsoLean += (targetLean - torsoLean) * Math.min(1f, dt * 10f);
    }

    public void build(StickPlayer p) {
        final float dir = p.facingRight ? 1f : -1f;
        final float phase = p.walkAnimationTimer;
        float stride = p.isMoving && !p.isJumping ? Math.min(1f, Math.abs(p.velocity.x) / 260f) : 0f;
        float breath = (float)Math.sin(clock * 2.2f) * 1.2f;
        float bounce = (float)Math.abs(Math.sin(phase)) * stride * 2.2f;
        float crouch = p.crouchAmount * 8f;
        float baseX = p.position.x, baseY = p.position.y + p.jumpAnimation;
        float attackDuration = 0.25f;
        if (p.currentWeapon instanceof KatanaWeapon) {
            attackDuration = ((KatanaWeapon) p.currentWeapon).isHeavyAttack() ? 0.98f : 0.62f;
        }
        else if (p.currentWeapon != null && "SHOTGUN".equals(p.currentWeapon.getWeaponName())) attackDuration = 0.4f;
        float attack = p.isAttacking ? Math.max(0f, Math.min(1f, 1f - p.attackTimer / attackDuration)) : 0f;
        float recoil = p.isHit ? 5f : (p.isAttacking && ("AK47".equals(p.currentWeapon.getWeaponName()) || "SHOTGUN".equals(p.currentWeapon.getWeaponName())) ? 2f : 0f);
        float katanaAnticipation = p.currentWeapon instanceof KatanaWeapon && p.isAttacking
            ? ((KatanaWeapon) p.currentWeapon).getAnticipation() : 0f;
        float katanaLift = p.currentWeapon instanceof KatanaWeapon && p.isAttacking
            ? ((KatanaWeapon) p.currentWeapon).getBodyLift() : 0f;
        float katanaProgress = p.currentWeapon instanceof KatanaWeapon && p.isAttacking
            ? ((KatanaWeapon) p.currentWeapon).getAttackProgress() : 0f;
        float katanaDrive = p.isAttacking && p.currentWeapon instanceof KatanaWeapon
            ? (float)Math.sin(katanaProgress * Math.PI) : 0f;
        float lean = torsoLean * dir + (katanaAnticipation * -0.19f + katanaDrive * 0.21f) * dir;
        pelvis.set(baseX, baseY + 8f - crouch - bounce);
        chest.set(baseX + lean * 8f, baseY + 22f - crouch * 0.45f + breath - bounce + katanaLift * katanaDrive * 3f);
        neck.set(chest.x + lean * 2f, chest.y + 5f);
        head.set(neck.x + lean * 4f, neck.y + 7f + breath * 0.35f);
        frontShoulder.set(chest.x + dir * 2f, chest.y - 1f);
        backShoulder.set(chest.x - dir * 2f, chest.y - 1f);
        frontHip.set(pelvis.x + dir * 2.5f, pelvis.y);
        backHip.set(pelvis.x - dir * 2.5f, pelvis.y);

        boolean firearm = p.currentWeapon != null && ("AK47".equals(p.currentWeapon.getWeaponName()) || "SHOTGUN".equals(p.currentWeapon.getWeaponName()));
        float armLift = firearm ? 4f : 0f;
        float armReach = 10f + attack * 7f;
        frontElbow.set(frontShoulder.x + dir * (5f + armReach * 0.45f) - dir * recoil * 0.4f,
            frontShoulder.y - 6f + armLift + attack * 4f);
        frontHand.set(frontElbow.x + dir * (7f + armReach * 0.45f) - dir * recoil,
            frontElbow.y - 2f + (float)Math.sin(phase) * stride * 2f + armLift);
        if (p.weaponEquipTimer > 0f) {
            float equipProgress = 1f - p.weaponEquipTimer / 0.32f;
            float equipEase = equipProgress * equipProgress * (3f - 2f * equipProgress);
            frontHand.y -= (1f - equipEase) * 10f;
            frontElbow.y -= (1f - equipEase) * 4f;
        }
        if (p.isAttacking && p.currentWeapon != null && "STICK".equals(p.currentWeapon.getWeaponName())) {
            float spin = (dir < 0f ? 180f : 0f) + p.attackAngle + p.weaponSpinDirection * attack * 900f;
            frontHand.set(frontElbow.x + (float)Math.cos(Math.toRadians(spin)) * 12f,
                frontElbow.y + (float)Math.sin(Math.toRadians(spin)) * 12f);
        } else if (p.isAttacking && p.currentWeapon != null && "KATANA".equals(p.currentWeapon.getWeaponName())) {
            float anticipation = ((KatanaWeapon)p.currentWeapon).getAnticipation();
            float swing = (float)Math.sin(katanaProgress * Math.PI);
            frontElbow.set(frontShoulder.x + dir * (8f + swing * 5f - anticipation * 3f),
                frontShoulder.y - 4f + katanaLift * swing * 3f);
            frontHand.set(frontElbow.x + dir * (8f + swing * 7f), frontElbow.y + 3f + katanaLift * swing * 4f);
        } else if (p.isCrouching() && p.currentWeapon instanceof KatanaWeapon) {
            frontElbow.set(frontShoulder.x + dir * 9f, frontShoulder.y - 3f);
            frontHand.set(frontElbow.x + dir * 5f, frontElbow.y + 5f);
        }
        if (firearm) {
            backElbow.set(backShoulder.x + dir * 8f, backShoulder.y - 8f);
            backHand.set(frontHand.x - dir * 8f, frontHand.y - 2f);
        } else {
            float swing = (float)Math.sin(phase + Math.PI) * stride * 6f;
            backElbow.set(backShoulder.x - dir * 4f + swing, backShoulder.y - 7f);
            backHand.set(backElbow.x - dir * 5f + swing * 0.4f, backElbow.y - 5f);
        }
        float jumpTuck = p.isJumping ? 5f : 0f;
        float landingBend = state == State.LAND ? 5f * Math.min(1f, landTime / 0.16f) : 0f;
        float kick1 = (float)Math.sin(phase) * stride * 9f;
        float kick2 = (float)Math.sin(phase + Math.PI) * stride * 9f;
        frontKnee.set(frontHip.x + dir * (kick1 + 2f), frontHip.y - 9f + jumpTuck + landingBend);
        frontAnkle.set(frontKnee.x + dir * (kick1 - 1f), frontKnee.y - 9f - jumpTuck * 0.5f);
        backKnee.set(backHip.x + dir * (kick2 - 2f), backHip.y - 9f + jumpTuck + landingBend);
        backAnkle.set(backKnee.x + dir * (kick2 + 1f), backKnee.y - 9f - jumpTuck * 0.5f);
        frontFoot.set(frontAnkle.x + dir * 4f, frontAnkle.y - 1f);
        backFoot.set(backAnkle.x + dir * 4f, backAnkle.y - 1f);
        weaponAngle = firearm ? (p.attackAngle - recoil * 0.7f) : p.attackAngle;
        if (p.isAttacking && p.currentWeapon != null && "STICK".equals(p.currentWeapon.getWeaponName()))
            weaponAngle = (dir < 0f ? 180f : 0f) + p.attackAngle + p.weaponSpinDirection * attack * 900f;
        else if (p.isAttacking && p.currentWeapon instanceof KatanaWeapon)
            weaponAngle = ((KatanaWeapon)p.currentWeapon).getSwingAngle();
        if (p.isHit) weaponAngle -= 20f * dir;
        if (p.isFlipping) {
            float radians = (float)Math.toRadians(p.flipRotation);
            float cos = (float)Math.cos(radians), sin = (float)Math.sin(radians);
            rotate(head, pelvis.x, pelvis.y, cos, sin); rotate(neck, pelvis.x, pelvis.y, cos, sin);
            rotate(chest, pelvis.x, pelvis.y, cos, sin);
            rotate(frontShoulder, pelvis.x, pelvis.y, cos, sin); rotate(frontElbow, pelvis.x, pelvis.y, cos, sin);
            rotate(frontHand, pelvis.x, pelvis.y, cos, sin); rotate(backShoulder, pelvis.x, pelvis.y, cos, sin);
            rotate(backElbow, pelvis.x, pelvis.y, cos, sin); rotate(backHand, pelvis.x, pelvis.y, cos, sin);
            rotate(frontHip, pelvis.x, pelvis.y, cos, sin); rotate(frontKnee, pelvis.x, pelvis.y, cos, sin);
            rotate(frontAnkle, pelvis.x, pelvis.y, cos, sin); rotate(frontFoot, pelvis.x, pelvis.y, cos, sin);
            rotate(backHip, pelvis.x, pelvis.y, cos, sin); rotate(backKnee, pelvis.x, pelvis.y, cos, sin);
            rotate(backAnkle, pelvis.x, pelvis.y, cos, sin); rotate(backFoot, pelvis.x, pelvis.y, cos, sin);
            weaponAngle += p.flipRotation;
        }
    }

    public void render(ShapeRenderer sr, StickPlayer p) {
        build(p);
        Color source = sr.getColor();
        float r = source.r, g = source.g, b = source.b;
        if (!p.isPlayer1 && !p.isHit) { r = 0.07f; g = 0.09f; b = 0.14f; }
        if (state == State.DEATH) {
            head.x += (p.facingRight ? 1f : -1f) * 9f;
            head.y -= 9f; chest.x += (p.facingRight ? 1f : -1f) * 5f;
            chest.y -= 6f; pelvis.y -= 3f;
            frontElbow.y -= 4f; backElbow.y -= 4f;
        }
        float gait = state == State.RUN ? 1.18f : 1f;

        // Far-side limbs first; capsules and overlapping joints make a continuous silhouette.
        sr.setColor(r * 0.58f, g * 0.62f, b * 0.72f, 1f);
        taperedLimb(sr, backHip, backKnee, 5.2f, 4.2f);
        taperedLimb(sr, backKnee, backAnkle, 4.2f, 2.8f);
        taperedLimb(sr, backAnkle, backFoot, 3.0f, 3.2f);
        taperedLimb(sr, backShoulder, backElbow, 4.2f, 3.3f);
        taperedLimb(sr, backElbow, backHand, 3.3f, 2.5f);

        // Broad trapezius, tapered waist and pelvis overlap the limb sockets.
        sr.setColor(r, g, b, 1f);
        filledQuad(sr, chest.x - 8.2f, chest.y + 1f, chest.x + 8.2f, chest.y + 1f,
            chest.x + 5.1f, pelvis.y + 1f, chest.x - 5.1f, pelvis.y + 1f);
        sr.setColor(r * 0.78f + 0.08f, g * 0.82f + 0.06f, b * 0.9f + 0.03f, 1f);
        filledQuad(sr, chest.x - 5.8f, chest.y - 2f, chest.x + 5.8f, chest.y - 2f,
            pelvis.x + 3.2f, pelvis.y + 3f, pelvis.x - 3.2f, pelvis.y + 3f);
        sr.setColor(r, g, b, 1f);
        taperedLimb(sr, chest, neck, 4.1f, 3.3f);
        sr.ellipse(head.x - 7.4f, head.y - 8.6f, 14.8f, 17.2f);
        // Brow ridge / face plane and shoulder masses define an athletic, masked fighter.
        sr.setColor(Math.min(1f, r + 0.18f), Math.min(1f, g + 0.2f), Math.min(1f, b + 0.22f), 1f);
        sr.rectLine(head.x + (p.facingRight ? 1f : -5f), head.y + 1.4f,
            head.x + (p.facingRight ? 5.5f : -1f), head.y + 1.4f, 1.4f);
        sr.setColor(r, g, b, 1f);
        sr.circle(frontShoulder.x, frontShoulder.y, 5.2f);
        sr.circle(backShoulder.x, backShoulder.y, 4.8f);

        // Near-side limbs are broader, then gloves and shoes round the silhouette.
        sr.setColor(Math.min(1f, r + 0.03f), Math.min(1f, g + 0.03f), Math.min(1f, b + 0.03f), 1f);
        taperedLimb(sr, frontHip, frontKnee, 5.6f * gait, 4.5f * gait);
        taperedLimb(sr, frontKnee, frontAnkle, 4.5f * gait, 3.1f);
        taperedLimb(sr, frontAnkle, frontFoot, 3.2f, 3.5f);
        taperedLimb(sr, frontShoulder, frontElbow, 4.7f, 3.7f);
        taperedLimb(sr, frontElbow, frontHand, 3.7f, 3.0f);
        sr.ellipse(frontHand.x - 4.1f, frontHand.y - 3.5f, 8.2f, 7f);
        sr.ellipse(backHand.x - 3.5f, backHand.y - 3f, 7f, 6f);
        sr.ellipse(frontFoot.x - 5.3f, frontFoot.y - 2.6f, 10.6f, 5.2f);
        sr.ellipse(backFoot.x - 5f, backFoot.y - 2.4f, 10f, 4.8f);

        // Colored bracers and waist sash add character identity without exposing bone-like joints.
        sr.setColor(p.isPlayer1 ? 0.12f : 0.82f, p.isPlayer1 ? 0.72f : 0.34f,
            p.isPlayer1 ? 1f : 0.18f, 1f);
        sr.rectLine(chest.x - 4.8f, chest.y - 6f, chest.x + 4.8f, chest.y - 6f, 2f);
        sr.rectLine(frontElbow.x, frontElbow.y, frontElbow.x + (frontHand.x - frontElbow.x) * 0.28f,
            frontElbow.y + (frontHand.y - frontElbow.y) * 0.28f, 4f);
        if (state == State.LAND) {
            float dust = Math.min(1f, landTime / 0.16f) * 0.25f;
            sr.setColor(0.78f, 0.86f, 0.95f, dust);
            sr.circle(frontFoot.x, p.position.y + 1f, 3f + (1f - dust) * 5f);
            sr.circle(backFoot.x, p.position.y + 1f, 3f + (1f - dust) * 5f);
        }
    }

    private static void taperedLimb(ShapeRenderer sr, Vector2 a, Vector2 b, float startRadius, float endRadius) {
        float dx = b.x - a.x, dy = b.y - a.y;
        float length = (float)Math.sqrt(dx * dx + dy * dy);
        if (length < 0.001f) return;
        float nx = -dy / length, ny = dx / length;
        float ax1 = a.x + nx * startRadius, ay1 = a.y + ny * startRadius;
        float ax2 = a.x - nx * startRadius, ay2 = a.y - ny * startRadius;
        float bx1 = b.x + nx * endRadius, by1 = b.y + ny * endRadius;
        float bx2 = b.x - nx * endRadius, by2 = b.y - ny * endRadius;
        sr.triangle(ax1, ay1, ax2, ay2, bx1, by1);
        sr.triangle(ax2, ay2, bx2, by2, bx1, by1);
        sr.circle(a.x, a.y, startRadius);
        sr.circle(b.x, b.y, endRadius);
    }

    private static void filledQuad(ShapeRenderer sr, float ax, float ay, float bx, float by,
                                   float cx, float cy, float dx, float dy) {
        sr.triangle(ax, ay, bx, by, cx, cy);
        sr.triangle(ax, ay, cx, cy, dx, dy);
    }

    private static void rotate(Vector2 point, float cx, float cy, float cos, float sin) {
        float x = point.x - cx, y = point.y - cy;
        point.set(cx + x * cos - y * sin, cy + x * sin + y * cos);
    }
}
