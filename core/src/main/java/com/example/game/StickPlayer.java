package com.example.game;

import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Vector2;
import java.util.ArrayList;
import java.util.List;

/**
 * Base StickPlayer class - handles character movement, animations, and health
 * OPTIMIZED: Reduced object creation and added performance improvements
 * UPDATED: Added damage numbers and screen shake support
 */
public class StickPlayer {
    protected final Vector2 position;
    protected final Vector2 velocity;
    protected boolean facingRight;
    protected int health;
    protected final int maxHealth;

    // State flags
    protected boolean isAttacking;
    protected boolean isSpecialAttacking;
    protected boolean isJumping;
    protected boolean isCrouching;
    protected boolean isFlipping;
    protected boolean isMoving;
    protected boolean isPlayer1;

    // Weapon system
    protected Weapon currentWeapon;
    // Add to StickPlayer fields
    protected boolean canWallJump = false;
    protected float wallJumpCooldown = 0f;
    protected static final float WALL_JUMP_COOLDOWN = 0.5f;
    protected static final float WALL_JUMP_FORCE_X = 450f;
    protected static final float WALL_JUMP_FORCE_Y = 650f;

    // Flip data
    protected float flipTimer;
    protected int flipDirection = 1;
    protected float flipRotation;

    // Timers and params
    protected float attackTimer;
    protected float specialAttackTimer;
    protected float attackAngle;

    // Animation vars
    protected boolean isHit;
    protected float hitTimer;
    protected float hitFlashTimer;
    protected float walkAnimationTimer;
    protected float jumpAnimation;
    protected float crouchAmount;

    // Damage numbers list (static to share across instances)
    protected static List<DamageNumber> damageNumbers = new ArrayList<>();

    // Reference to screen shake (set by GameScreen)
    protected static ScreenShake screenShake;

    // Gameplay tuning constants
    protected static final float GRAVITY = -1500f;
    protected static final float JUMP_FORCE = 700f;
    protected static final float HIGH_JUMP_FORCE = 950f;
    protected static final float MAX_FALL_SPEED = -2000f;
    protected static final float MAX_KNOCKBACK_HEIGHT = 300f;

    protected static final float SPECIAL_ATTACK_DURATION = 0.5f;
    protected static final float HIT_DURATION = 0.3f;
    protected static final float HIT_FLASH_DURATION = 0.1f;
    protected static final float FLIP_DURATION = 0.8f;
    protected static final float FLIP_ROTATION_SPEED = 720f;
    protected static final float GROUND_Y = 100f;

    // OPTIMIZED: Reusable vectors instead of creating new ones each frame
    protected final Vector2 reusableHead = new Vector2();
    protected final Vector2 reusableBodyTop = new Vector2();
    protected final Vector2 reusableBodyBottom = new Vector2();
    protected final Vector2 reusableArmStart = new Vector2();
    protected final Vector2 reusableArmEnd = new Vector2();
    protected final Vector2 reusableLeg1 = new Vector2();
    protected final Vector2 reusableLeg2 = new Vector2();
    protected final Vector2 reusableStickStart = new Vector2();
    protected final Vector2 reusableStickEnd = new Vector2();
    protected final Vector2 reusableHb = new Vector2();

    public StickPlayer(Vector2 startPosition, boolean isPlayer1, int maxHealth) {
        this.position = new Vector2(startPosition);
        this.velocity = new Vector2();
        this.facingRight = isPlayer1;
        this.isPlayer1 = isPlayer1;
        this.maxHealth = maxHealth;
        this.health = maxHealth;

        this.isAttacking = false;
        this.isSpecialAttacking = false;
        this.isJumping = false;
        this.isCrouching = false;
        this.isFlipping = false;
        this.isMoving = false;

        this.attackTimer = 0f;
        this.specialAttackTimer = 0f;
        this.flipTimer = 0f;
        this.flipRotation = 0f;
        this.attackAngle = 0f;

        this.isHit = false;
        this.hitTimer = 0f;
        this.hitFlashTimer = 0f;
        this.walkAnimationTimer = 0f;
        this.jumpAnimation = 0f;
        this.crouchAmount = 0f;

        // Initialize with default stick weapon
        this.currentWeapon = new StickWeapon(this);
    }

    // Static method to set screen shake reference
    public static void setScreenShake(ScreenShake shake) {
        screenShake = shake;
    }

    // Static method to update all damage numbers
    public static void updateDamageNumbers(float dt) {
        for (int i = damageNumbers.size() - 1; i >= 0; i--) {
            if (!damageNumbers.get(i).update(dt)) {
                damageNumbers.remove(i);
            }
        }
    }

    // Static method to render all damage numbers
    public static void renderDamageNumbers(SpriteBatch batch, BitmapFont font) {
        for (DamageNumber dn : damageNumbers) {
            dn.render(batch, font);
        }
    }

    // Static method to clear damage numbers (when resetting game)
    public static void clearDamageNumbers() {
        damageNumbers.clear();
    }

    public void update(float dt, StickPlayer opponent) {
        // Update weapon
        if (currentWeapon != null) {
            currentWeapon.update(dt, opponent);
        }

        // Gravity integration (unless unstoppable during special move)
        if (!isUnstoppable()) {
            velocity.y += GRAVITY * dt;
            if (velocity.y < MAX_FALL_SPEED) velocity.y = MAX_FALL_SPEED;
        }

        // Integrate position
        position.x += velocity.x * dt;
        position.y += velocity.y * dt;

        // Limit maximum height to prevent going too high
        if (position.y > GROUND_Y + MAX_KNOCKBACK_HEIGHT) {
            position.y = GROUND_Y + MAX_KNOCKBACK_HEIGHT;
            if (velocity.y > 0) velocity.y = 0;
        }

        // Ground collision
        if (position.y <= GROUND_Y) {
            position.y = GROUND_Y;
            velocity.y = 0f;
            isJumping = false;
            jumpAnimation = 0f;
            if (isFlipping && flipTimer <= 0f) {
                endFlip();
            }
        } else {
            isJumping = true;
            jumpAnimation = Math.min(12f, Math.abs(velocity.y) * 0.02f);
        }

        // Flip logic
        if (isFlipping) {
            flipTimer -= dt;
            flipRotation += FLIP_ROTATION_SPEED * dt * flipDirection;
            if (flipTimer <= 0f) {
                float spins = Math.round(flipRotation / 360f);
                flipRotation = spins * 360f;
                isFlipping = false;
            }
        }

        // Screen boundaries
        if (position.x < 50f) {
            position.x = 50f;
            velocity.x = 0f;
        }
        if (position.x > 750f) {
            position.x = 750f;
            velocity.x = 0f;
        }

        // Movement state
        isMoving = Math.abs(velocity.x) > 0.25f;

        // Walk animation
        if (isMoving && !isJumping) {
            walkAnimationTimer += dt * 10f;
        } else {
            walkAnimationTimer = 0f;
        }

        // Crouch smoothing
        if (isCrouching) {
            crouchAmount = Math.min(crouchAmount + dt * 6f, 1f);
        } else {
            crouchAmount = Math.max(crouchAmount - dt * 6f, 0f);
        }

        // Hit animation timers
        if (isHit) {
            hitTimer -= dt;
            hitFlashTimer -= dt;
            if (hitFlashTimer <= 0f) hitFlashTimer = HIT_FLASH_DURATION;
            if (hitTimer <= 0f) isHit = false;
        }

        // Horizontal damping (unless unstoppable during special move)
        if (!isUnstoppable()) {
            velocity.x *= 0.92f;
            if (Math.abs(velocity.x) < 0.5f) velocity.x = 0f;
        }
    }

    // UPDATED: takeDamage with visual feedback
    public void takeDamage(int damage) {
        if (damage <= 0) {
            health = Math.min(maxHealth, health - damage); // Healing
            return;
        }

        int actualDamage = damage;
        health = Math.max(0, health - actualDamage);

        // Add damage number for visual feedback
        addDamageNumber(position.x, position.y + 30f, actualDamage);

        // Add screen shake based on damage amount
        if (screenShake != null) {
            float shakeIntensity = Math.min(8f, actualDamage / 5f);
            float shakeDuration = Math.min(0.3f, actualDamage / 50f + 0.1f);
            screenShake.shake(shakeIntensity, shakeDuration);
        }
    }

    // Helper method to add damage number
    protected void addDamageNumber(float x, float y, int damage) {
        DamageNumber dn = new DamageNumber(x, y, damage);
        damageNumbers.add(dn);
    }

    public void render(ShapeRenderer shapeRenderer) {
        // PERFORMANCE OPTIMIZATION: Only render if on screen
        if (!isOnScreen()) return;

        // Color selection - Player 1 white, Player 2 black
        if (isPlayer1) {
            if (isHit && hitFlashTimer > HIT_FLASH_DURATION / 2f) {
                shapeRenderer.setColor(1f, 0.3f, 0.3f, 1f);
            } else {
                shapeRenderer.setColor(1f, 1f, 1f, 1f);
            }
        } else {
            if (isHit && hitFlashTimer > HIT_FLASH_DURATION / 2f) {
                shapeRenderer.setColor(0.5f, 0.1f, 0.1f, 1f);
            } else {
                shapeRenderer.setColor(0f, 0f, 0f, 1f);
            }
        }

        // Base coordinates
        float headY = position.y + 30f + jumpAnimation - (crouchAmount * 10f);
        float bodyTopY = position.y + 20f + jumpAnimation - (crouchAmount * 10f);
        float bodyBottomY = position.y + jumpAnimation - (crouchAmount * 15f);

        float bodySway = (float)Math.sin(walkAnimationTimer) * 2f * (1f - crouchAmount);
        float armDirection = facingRight ? 1f : -1f;
        float armSway = (float)Math.sin(walkAnimationTimer + (facingRight ? 0 : Math.PI)) * 5f * (1f - crouchAmount);

        // Render weapon
        if (currentWeapon != null && !isSpecialAttacking) {
            currentWeapon.render(shapeRenderer, bodyBottomY, armDirection);
        }

        // Rotation center
        float cx = position.x;
        float cy = bodyTopY;

        if (isFlipping) {
            drawFlippedCharacter(shapeRenderer, headY, bodyTopY, bodyBottomY, bodySway, armDirection, armSway, cx, cy);
        } else {
            drawNormalCharacter(shapeRenderer, headY, bodyTopY, bodyBottomY, bodySway, armDirection, armSway);
        }

        // Draw health bar
        drawHealthBar(shapeRenderer, headY);
    }

    // Rest of your existing methods remain the same...
    protected void drawFlippedCharacter(ShapeRenderer shapeRenderer, float headY, float bodyTopY, float bodyBottomY,
                                        float bodySway, float armDirection, float armSway, float cx, float cy) {
        // Head - REUSE vectors
        rotatePoint(position.x, headY, cx, cy, flipRotation, reusableHead);
        shapeRenderer.circle(reusableHead.x, reusableHead.y, 10f - (crouchAmount * 3f));

        // Body - REUSE vectors
        rotatePoint(position.x, bodyTopY, cx, cy, flipRotation, reusableBodyTop);
        rotatePoint(position.x + bodySway, bodyBottomY, cx, cy, flipRotation, reusableBodyBottom);
        shapeRenderer.rectLine(reusableBodyTop.x, reusableBodyTop.y, reusableBodyBottom.x, reusableBodyBottom.y, 3f);

        // Arms - REUSE vectors
        float armX = position.x + (15f * armDirection) + armSway;
        rotatePoint(position.x, bodyTopY - 5f, cx, cy, flipRotation, reusableArmStart);
        rotatePoint(armX, bodyBottomY + 5f, cx, cy, flipRotation, reusableArmEnd);
        shapeRenderer.rectLine(reusableArmStart.x, reusableArmStart.y, reusableArmEnd.x, reusableArmEnd.y, 2f);

        // Legs - REUSE vectors
        float legSway1 = (float)Math.sin(walkAnimationTimer) * 8f * (1f - crouchAmount);
        float legSway2 = (float)Math.sin(walkAnimationTimer + Math.PI) * 8f * (1f - crouchAmount);
        rotatePoint(position.x - 10f + legSway1, bodyBottomY - 20f + (crouchAmount * 10f), cx, cy, flipRotation, reusableLeg1);
        rotatePoint(position.x + 10f + legSway2, bodyBottomY - 20f + (crouchAmount * 10f), cx, cy, flipRotation, reusableLeg2);
        shapeRenderer.rectLine(reusableBodyBottom.x, reusableBodyBottom.y, reusableLeg1.x, reusableLeg1.y, 2f);
        shapeRenderer.rectLine(reusableBodyBottom.x, reusableBodyBottom.y, reusableLeg2.x, reusableLeg2.y, 2f);
    }

    protected void drawNormalCharacter(ShapeRenderer shapeRenderer, float headY, float bodyTopY, float bodyBottomY,
                                       float bodySway, float armDirection, float armSway) {
        // Head
        shapeRenderer.circle(position.x, headY, 10f - (crouchAmount * 3f));

        // Body
        shapeRenderer.rectLine(position.x, bodyTopY, position.x + bodySway, bodyBottomY, 3f);

        // Arms
        shapeRenderer.rectLine(position.x, bodyTopY - 5f, position.x + (15f * armDirection) + armSway, bodyBottomY + 5f, 2f);

        // Legs
        float legSway1 = (float)Math.sin(walkAnimationTimer) * 8f * (1f - crouchAmount);
        float legSway2 = (float)Math.sin(walkAnimationTimer + Math.PI) * 8f * (1f - crouchAmount);
        shapeRenderer.rectLine(position.x + bodySway, bodyBottomY, position.x - 10f + legSway1, bodyBottomY - 20f + (crouchAmount * 10f), 2f);
        shapeRenderer.rectLine(position.x + bodySway, bodyBottomY, position.x + 10f + legSway2, bodyBottomY - 20f + (crouchAmount * 10f), 2f);
    }

    protected void drawHealthBar(ShapeRenderer shapeRenderer, float headY) {
        float healthPercent = (float)health / (float)maxHealth;
        shapeRenderer.setColor(1f, 0f, 0f, 1f);
        shapeRenderer.rect(position.x - 25f, headY + 20f, 50f, 5f);
        shapeRenderer.setColor(0f, 1f, 0f, 1f);
        shapeRenderer.rect(position.x - 25f, headY + 20f, 50f * healthPercent, 5f);
    }

    protected static void rotatePoint(float ox, float oy, float cx, float cy, float angleDeg, Vector2 out) {
        double rad = Math.toRadians(angleDeg);
        double s = Math.sin(rad), c = Math.cos(rad);
        float tx = ox - cx;
        float ty = oy - cy;
        out.x = (float)(tx * c - ty * s) + cx;
        out.y = (float)(tx * s + ty * c) + cy;
    }

    // PERFORMANCE OPTIMIZATION: View frustum culling
    public boolean isOnScreen() {
        return position.x > -100 && position.x < 900 &&
            position.y > -100 && position.y < 580;
    }

    // Movement and action methods
    public void move(float x, float y) {
        velocity.x = x;
        if (x > 0.01f) facingRight = true;
        if (x < -0.01f) facingRight = false;
        isMoving = Math.abs(x) > 0.1f;
    }

    public void setAttackAngle(float angle) {
        this.attackAngle = angle;
    }

    public void jump() {
        if (!isJumping && !isFlipping && !isUnstoppable()) {
            velocity.y = JUMP_FORCE;
            isJumping = true;
        }
    }

    public void highJump() {
        if (!isJumping && !isFlipping && !isUnstoppable()) {
            velocity.y = HIGH_JUMP_FORCE;
            isJumping = true;
        }
    }

    public void crouch() {
        if (!isJumping && !isFlipping && !isUnstoppable()) {
            isCrouching = true;
        }
    }

    public void stopCrouch() {
        isCrouching = false;
    }

    public void backFlip() {
        if (!isFlipping && !isJumping && !isUnstoppable()) {
            isFlipping = true;
            flipTimer = FLIP_DURATION;
            flipDirection = -1;
            flipRotation = 0f;
            isJumping = true;
            velocity.y = JUMP_FORCE * 0.9f;
            velocity.x = facingRight ? -520f : -520f;
        }
    }

    public void frontFlip() {
        if (!isFlipping && !isJumping && !isUnstoppable()) {
            isFlipping = true;
            flipTimer = FLIP_DURATION;
            flipDirection = 1;
            flipRotation = 0f;
            isJumping = true;
            velocity.y = JUMP_FORCE * 0.9f;
            velocity.x = facingRight ? 520f : 520f;
        }
    }

    public void takeHit() {
        if (isUnstoppable()) return;

        isHit = true;
        hitTimer = HIT_DURATION;
        hitFlashTimer = HIT_FLASH_DURATION;

        velocity.x += (facingRight ? -250f : 250f);
        velocity.y += 220f;
    }

    public void specialAttack() {
        if (!isAttacking && !isSpecialAttacking && !isUnstoppable()) {
            isSpecialAttacking = true;
            specialAttackTimer = SPECIAL_ATTACK_DURATION;
        }
    }

    public void startKamehamehaCharge() {
        // Base implementation does nothing - only EnhancedStickPlayer has Kamehameha
    }

    public void releaseKamehameha() {
        // Base implementation does nothing - only EnhancedStickPlayer has Kamehameha
    }

    public boolean isChargingKamehameha() { return false; }
    public boolean isThrowingKamehameha() { return false; }
    public float getKamehamehaChargeProgress() { return 0f; }
    public float getKamehamehaActiveTime() { return 0f; }

    public void applyKnockback(float x, float y) {
        velocity.x += x * 40f;
        velocity.y += y * 30f;
    }

    private void endFlip() {
        isFlipping = false;
        float spins = Math.round(flipRotation / 360f);
        flipRotation = spins * 360f;
    }

    public void switchWeapon() {
        if (currentWeapon == null) {
            currentWeapon = new StickWeapon(this);
            return;
        }

        String currentWeaponName = currentWeapon.getWeaponName();

        switch (currentWeaponName) {
            case "STICK":
                currentWeapon = new AK47Weapon(this);
                break;
            case "AK47":
                currentWeapon = new KatanaWeapon(this);
                break;
            case "KATANA":
                currentWeapon = new ShotgunWeapon(this);
                break;
            case "SHOTGUN":
                currentWeapon = new StickWeapon(this);
                break;
            default:
                currentWeapon = new StickWeapon(this);
                break;
        }

        // Reset attack state when switching weapons
        isAttacking = false;
        attackTimer = 0f;
    }

    public void attack() {
        if (currentWeapon != null) {
            currentWeapon.attack();
        }
    }

    public void directionalAttack(float angle) {
        if (currentWeapon != null) {
            currentWeapon.directionalAttack(angle);
        }
    }

    // Getters
    public int getHealth() { return health; }
    public int getMaxHealth() { return maxHealth; }
    public Vector2 getPosition() { return position; }
    public boolean isFacingRight() { return facingRight; }
    public boolean isAttacking() { return isAttacking; }
    public boolean isJumping() { return isJumping; }
    public boolean isGrounded() { return position.y <= GROUND_Y + 0.01f; }
    public boolean isSpecialAttacking() { return isSpecialAttacking; }
    public boolean isCrouching() { return isCrouching; }
    public boolean isFlipping() { return isFlipping; }
    public boolean isMoving() { return isMoving; }
    public boolean isHit() { return isHit; }
    public boolean isUnstoppable() { return isSpecialAttacking; }
    public Weapon getCurrentWeapon() { return currentWeapon; }
}
