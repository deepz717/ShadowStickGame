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
    protected float weaponEquipTimer;
    protected int weaponSpinDirection = 1;

    // Animation vars
    protected boolean isHit;
    protected float hitTimer;
    protected float hitFlashTimer;
    protected float walkAnimationTimer;
    protected float jumpAnimation;
    protected float crouchAmount;

    // Damage numbers list (static to share across instances)
    protected static final List<DamageNumber> damageNumbers = new ArrayList<>();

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
    protected final FighterPose fighterPose = new FighterPose();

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
        this.weaponEquipTimer = 0f;

        this.isHit = false;
        this.hitTimer = 0f;
        this.hitFlashTimer = 0f;
        this.walkAnimationTimer = 0f;
        this.jumpAnimation = 0f;
        this.crouchAmount = 0f;

        // Initialize with default stick weapon
        this.currentWeapon = new StickWeapon(this);
    }

    /** Sets the stable online visual identity without changing local input ownership. */
    public void setOnlineSlotAppearance(int serverSlot) {
        if (serverSlot == 0 || serverSlot == 1) isPlayer1 = serverSlot == 0;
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
        if (dt <= 0f) return;
        // Update weapon
        boolean deferKatanaUpdate = currentWeapon instanceof KatanaWeapon;
        if (currentWeapon != null && !deferKatanaUpdate) {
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

        // Ground collision. Always exit a flip on landing, even if its timer is still active.
        if (position.y <= GROUND_Y) {
            position.y = GROUND_Y;
            velocity.y = 0f;
            isJumping = false;
            jumpAnimation = 0f;
            if (isFlipping) {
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
        weaponEquipTimer = Math.max(0f, weaponEquipTimer - dt);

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
        fighterPose.update(this, dt);
        if (deferKatanaUpdate && currentWeapon != null) currentWeapon.update(dt, opponent);
    }

    FighterPose getFighterPose() { return fighterPose; }

    void updatePosePreview(float dt) {
        if (dt > 0f) fighterPose.update(this, Math.min(dt, 0.05f));
    }

    // UPDATED: takeDamage with visual feedback
    public void takeDamage(int damage) {
        if (damage <= 0) {
            health = Math.min(maxHealth, health - damage); // Healing
            return;
        }

        int actualDamage = damage;
        health = Math.max(0, health - actualDamage);
        ParticleEffect.bloodSplash(position.x, position.y + 30f, actualDamage);
        isHit = true;
        hitTimer = HIT_DURATION;
        hitFlashTimer = HIT_FLASH_DURATION;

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

        fighterPose.render(shapeRenderer, this);
        if (currentWeapon != null && !isSpecialAttacking) currentWeapon.render(shapeRenderer, fighterPose);

        // Draw health bar
        drawHealthBar(shapeRenderer, fighterPose.head.y);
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
        shapeRenderer.setColor(0.04f, 0.05f, 0.08f, 0.9f);
        shapeRenderer.rect(position.x - 27f, headY + 19f, 54f, 7f);
        shapeRenderer.setColor(0.25f, 0.08f, 0.1f, 1f);
        shapeRenderer.rect(position.x - 25f, headY + 21f, 50f, 3f);
        shapeRenderer.setColor(0.95f * healthPercent + 0.1f, 0.18f + 0.65f * healthPercent, 0.18f, 1f);
        shapeRenderer.rect(position.x - 25f, headY + 21f, 50f * healthPercent, 3f);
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
            velocity.x = facingRight ? -520f : 520f;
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
            velocity.x = facingRight ? 520f : -520f;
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
        weaponEquipTimer = 0.32f;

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

    public void applyNetworkState(float x, float y, int networkHealth, boolean attacking, boolean grounded,
                                  boolean blocking, boolean dodging, boolean flipping, int flipDirection,
                                  String weaponName, boolean facesRight,
                                  float networkVx, float networkAttackAngle, int attackVariant,
                                  boolean bulletActive, float bulletX, float bulletY, float bulletVx, float frameDelta) {
        float blend = Math.min(1f, Math.max(0f, frameDelta) * 15f);
        position.x += (x - position.x) * blend;
        // Server Y is height above the arena floor; player positions are world coordinates with GROUND_Y baseline.
        float worldY = GROUND_Y + Math.max(0f, y);
        position.y += (worldY - position.y) * blend;
        jumpAnimation = 0f;
        velocity.set(networkVx, 0f);
        if (Math.abs(networkVx) >= 300f) velocity.x = Math.copySign(301f, networkVx);
        int previousHealth = health;
        health = Math.max(0, Math.min(maxHealth, networkHealth));
        if (health < previousHealth) {
            int damage = previousHealth - health;
            ParticleEffect.bloodSplash(position.x, position.y + 30f, damage);
            isHit = true;
            hitTimer = HIT_DURATION;
            hitFlashTimer = HIT_FLASH_DURATION;
            addDamageNumber(position.x, position.y + 30f, damage);
        }
        facingRight = facesRight;
        attackAngle = Math.max(-45f, Math.min(45f, networkAttackAngle));
        isMoving = Math.abs(networkVx) > 5f;
        if (isMoving) walkAnimationTimer += Math.max(0f, frameDelta) * Math.min(1.3f, Math.abs(networkVx) / 220f) * 10f;
        else walkAnimationTimer = 0f;
        isJumping = !grounded;
        isCrouching = blocking;
        crouchAmount = blocking ? 1f : 0f;
        isFlipping = dodging || flipping;
        int rotationDirection = dodging ? 1 : (flipDirection < 0 ? -1 : 1);
        if (isFlipping) flipRotation += 720f * Math.max(0f, frameDelta) * rotationDirection;
        else flipRotation = 0f;
        weaponEquipTimer = Math.max(0f, weaponEquipTimer - frameDelta);
        if (isHit) {
            hitTimer = Math.max(0f, hitTimer - frameDelta);
            hitFlashTimer = Math.max(0f, hitFlashTimer - frameDelta);
            if (hitTimer <= 0f) isHit = false;
        }
        if (weaponName != null && currentWeapon != null && !weaponName.equals(currentWeapon.getWeaponName())) {
            switch (weaponName) {
                case "STICK": currentWeapon = new StickWeapon(this); weaponEquipTimer = 0.32f; break;
                case "AK47": currentWeapon = new AK47Weapon(this); weaponEquipTimer = 0.32f; break;
                case "KATANA": currentWeapon = new KatanaWeapon(this); weaponEquipTimer = 0.32f; break;
                case "SHOTGUN": currentWeapon = new ShotgunWeapon(this); weaponEquipTimer = 0.32f; break;
            }
        }
        if (currentWeapon instanceof AK47Weapon)
            ((AK47Weapon)currentWeapon).applyNetworkBullet(bulletActive, bulletX, bulletY + GROUND_Y, bulletVx);
        if (attacking && !isAttacking) {
            if (currentWeapon instanceof KatanaWeapon) ((KatanaWeapon)currentWeapon).playVisualAttack(attackVariant);
            else if (currentWeapon != null) currentWeapon.playVisualAttack();
        } else if (!attacking && !(currentWeapon instanceof KatanaWeapon)) {
            isAttacking = false;
        }
        fighterPose.update(this, Math.max(0f, Math.min(frameDelta, 0.05f)));
        if (currentWeapon != null) currentWeapon.updateVisual(frameDelta);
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
