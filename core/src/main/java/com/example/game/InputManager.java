package com.example.game;

import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;

public class InputManager extends InputAdapter {
    private final GameScreen gameScreen;

    // Virtual D-Pad variables
    private Vector2 dpadCenter = new Vector2(120, 120);
    private float dpadRadius = 80;
    private Vector2 joystickPos = new Vector2();
    private boolean joystickActive = false;
    private int joystickPointer = -1;

    // Action buttons
    private Vector2 attackButtonPos = new Vector2(700, 120);
    private float attackButtonRadius = 60;
    private boolean attackPressed = false;
    private boolean onlineAttackQueued = false;
    private int attackPointer = -1;

    private Vector2 specialButtonPos = new Vector2(700, 220);
    private float specialButtonRadius = 50;
    private boolean specialPressed = false;
    private int specialPointer = -1;

    // Weapon switch button
    private Vector2 switchButtonPos = new Vector2(600, 120);
    private float switchButtonRadius = 40;
    private boolean switchPressed = false;
    private int switchPointer = -1;

    // Kamehameha charge button
    private Vector2 kamehamehaButtonPos = new Vector2(600, 220);
    private float kamehamehaButtonRadius = 50;
    private boolean kamehamehaPressed = false;
    private int kamehamehaPointer = -1;
    private int tankPointer = -1;
    private int settingsPointer = -1;
    private boolean musicSliderPointer = false;
    private final Vector2 joystickDirection = new Vector2();
    private final Vector3 touchPosition = new Vector3();

    public InputManager(GameScreen gameScreen) {
        this.gameScreen = gameScreen;
        joystickPos.set(dpadCenter);
    }

    /** Keep the original bottom-left joystick and anchor every action target to the bottom-right safe area. */
    public void updateLayout(float viewportWidth, float viewportHeight) {
        float right = viewportWidth - 92f;
        float bottom = 118f;
        dpadCenter.set(120f, 120f);
        dpadRadius = 80f;
        attackButtonPos.set(right, bottom);
        attackButtonRadius = 62f;
        switchButtonPos.set(right - 126f, bottom);
        switchButtonRadius = 46f;
        kamehamehaButtonPos.set(right, bottom + 126f);
        kamehamehaButtonRadius = 52f;
        specialButtonPos.set(right - 126f, bottom + 126f);
        specialButtonRadius = 48f;
        tankButtonPos.set(right - 126f, bottom + 252f);
    }



    @Override
    public boolean touchDragged(int screenX, int screenY, int pointer) {

        if (pointer == settingsPointer) {
            if (musicSliderPointer) gameScreen.handleMusicVolumeDrag(screenX, screenY);
            else gameScreen.handleSfxVolumeDrag(screenX, screenY);
            return true;
        }
        if (joystickActive && pointer == joystickPointer && !gameScreen.isGameOver()) {
            gameScreen.getCamera().unproject(touchPosition.set(screenX, screenY, 0));
            joystickDirection.set(touchPosition.x, touchPosition.y).sub(dpadCenter);
            float distance = joystickDirection.len();
            if (distance > dpadRadius) {
                joystickDirection.nor().scl(dpadRadius);
            }
            joystickPos.set(dpadCenter).add(joystickDirection);
            return true;
        }
        return false;
    }

    @Override
    public boolean touchUp(int screenX, int screenY, int pointer, int button) {
        if (pointer == settingsPointer) {
            settingsPointer = -1;
            musicSliderPointer = false;
            gameScreen.endSettingsDrag();
            return true;
        }
        if (pointer == joystickPointer) {
            joystickActive = false;
            joystickPointer = -1;
            joystickPos.set(dpadCenter);
            gameScreen.stopCrouch();
            return true;
        }
        if (pointer == attackPointer) {
            attackPressed = false;
            attackPointer = -1;
            return true;
        }
        if (pointer == specialPointer) {
            specialPressed = false;
            specialPointer = -1;
            return true;
        }
        if (pointer == switchPointer) {
            switchPressed = false;
            switchPointer = -1;
            return true;
        }
        if (pointer == kamehamehaPointer) {
            kamehamehaPressed = false;
            kamehamehaPointer = -1;
            if (!gameScreen.isOnlineMatchActive()) gameScreen.releaseKamehameha();
            return true;
        }
        if (pointer == tankPointer) {
            tankPressed = false;
            tankPointer = -1;
            return true;
        }
        return false;
    }
    // New method to check if any action is active
    public boolean isAnyActionActive() {
        return joystickActive || attackPressed || specialPressed ||
            switchPressed || kamehamehaPressed || tankPressed;
    }

    // In InputManager.java, replace the touchDown method:
    @Override
    public boolean touchDown(int screenX, int screenY, int pointer, int button) {
        Vector3 touchPos = gameScreen.getCamera().unproject(touchPosition.set(screenX, screenY, 0));

        if (gameScreen.handleAllTouches(screenX, screenY, pointer)) {
            if (gameScreen.isSettingsOpen() && (gameScreen.getUIManager().getMusicSlider().contains(touchPos.x, touchPos.y) ||
                gameScreen.getUIManager().getSfxSlider().contains(touchPos.x, touchPos.y))) {
                settingsPointer = pointer;
                musicSliderPointer = gameScreen.getUIManager().getMusicSlider().contains(touchPos.x, touchPos.y);
            }
            return true;
        }

        if (gameScreen.isGameOver()) {
            return gameScreen.handleGameOverTouch(touchPos);
        }

        if (gameScreen.isSettingsOpen()) {
            return gameScreen.handleSettingsTouch(touchPos);
        }

        // Check settings button
        if (gameScreen.getSettingsButton().contains(touchPos.x, touchPos.y)) {
            gameScreen.openSettings();
            return true;
        }

        if (gameScreen.isRoundIntroActive()) return true;

        // Check D-Pad touch
        if (isWithinRadius(touchPos.x, touchPos.y, dpadCenter, dpadRadius) && joystickPointer == -1) {
            joystickActive = true;
            joystickPointer = pointer;
            joystickPos.set(touchPos.x, touchPos.y);
            return true;
        }

        // Check attack button
        if (isWithinRadius(touchPos.x, touchPos.y, attackButtonPos, attackButtonRadius) && attackPointer == -1) {
            attackPressed = true;
            if (gameScreen.isOnlineMatchActive()) onlineAttackQueued = true;
            attackPointer = pointer;
            return true;
        }

        // Check weapon switch button
        if (isWithinRadius(touchPos.x, touchPos.y, switchButtonPos, switchButtonRadius) && switchPointer == -1) {
            switchPressed = true;
            switchPointer = pointer;
            gameScreen.switchWeapon();
            return true;
        }

        if (gameScreen.isOnlineMatchActive()) {
            if (isWithinRadius(touchPos.x, touchPos.y, tankButtonPos, tankButtonRadius) && tankPointer == -1) {
                tankPressed = true;
                tankPointer = pointer;
                return true;
            }
            if (isWithinRadius(touchPos.x, touchPos.y, specialButtonPos, specialButtonRadius) && specialPointer == -1) {
                specialPressed = true;
                specialPointer = pointer;
                return true;
            }
            if (isWithinRadius(touchPos.x, touchPos.y, kamehamehaButtonPos, kamehamehaButtonRadius) && kamehamehaPointer == -1) {
                kamehamehaPressed = true;
                kamehamehaPointer = pointer;
                return true;
            }
        }

        // Check Kamehameha button
        if (isWithinRadius(touchPos.x, touchPos.y, kamehamehaButtonPos, kamehamehaButtonRadius) &&
            kamehamehaPointer == -1 && gameScreen.isSpecialReady() && gameScreen.getPlayer1().isGrounded()) {
            kamehamehaPressed = true;
            kamehamehaPointer = pointer;
            gameScreen.startKamehamehaCharge();
            return true;
        }

        return false;
    }

    private boolean isWithinRadius(float x, float y, Vector2 center, float radius) {
        float dx = x - center.x;
        float dy = y - center.y;
        return dx * dx + dy * dy <= radius * radius;
    }

    public void clearActiveTouches() {
        boolean wasCharging = kamehamehaPressed;
        joystickActive = attackPressed = onlineAttackQueued = specialPressed = switchPressed = kamehamehaPressed = tankPressed = false;
        joystickPointer = attackPointer = specialPointer = switchPointer = kamehamehaPointer = tankPointer = -1;
        settingsPointer = -1;
        musicSliderPointer = false;
        joystickPos.set(dpadCenter);
        gameScreen.stopCrouch();
        if (wasCharging) gameScreen.cancelKamehamehaCharge();
        gameScreen.endSettingsDrag();
    }

    // New method for input validation
    public boolean isValidInputArea(float x, float y) {
        return x >= 0f && x <= gameScreen.getCamera().viewportWidth &&
            y >= 0f && y <= gameScreen.getCamera().viewportHeight;
    }

    // Getters for game screen
    public Vector2 getDpadCenter() { return dpadCenter; }
    public float getDpadRadius() { return dpadRadius; }
    public Vector2 getJoystickPos() { return joystickPos; }
    public boolean isJoystickActive() { return joystickActive; }
    public Vector2 getAttackButtonPos() { return attackButtonPos; }
    public float getAttackButtonRadius() { return attackButtonRadius; }
    public Vector2 getSpecialButtonPos() { return specialButtonPos; }
    public float getSpecialButtonRadius() { return specialButtonRadius; }
    public boolean isAttackPressed() { return attackPressed; }
    /** Consumes one online attack edge, including a tap released before the next fixed update. */
    public boolean consumeOnlineAttack() {
        boolean pressed = attackPressed || onlineAttackQueued;
        onlineAttackQueued = false;
        if (pressed) attackPressed = false;
        return pressed;
    }
    public boolean isSpecialPressed() { return specialPressed; }
    public Vector2 getBlockButtonPos() { return specialButtonPos; }
    public float getBlockButtonRadius() { return specialButtonRadius; }

    // New button getters
    public Vector2 getSwitchButtonPos() { return switchButtonPos; }
    public float getSwitchButtonRadius() { return switchButtonRadius; }
    public boolean isSwitchPressed() { return switchPressed; }
    // In InputManager.java - Add these fields
    private final Vector2 tankButtonPos = new Vector2(700, 400); // New button position
    private boolean tankPressed = false;
    private float tankButtonRadius = 40f;

    // Add getters
    public Vector2 getTankButtonPos() { return tankButtonPos; }
    public boolean isTankPressed() { return tankPressed; }
    public float getTankButtonRadius() { return tankButtonRadius; }

    // Add setter
    public void setTankPressed(boolean pressed) { this.tankPressed = pressed; }
    public Vector2 getKamehamehaButtonPos() { return kamehamehaButtonPos; }
    public float getKamehamehaButtonRadius() { return kamehamehaButtonRadius; }
    public boolean isKamehamehaPressed() { return kamehamehaPressed; }

    // Setters for game screen
    public void setAttackPressed(boolean pressed) { this.attackPressed = pressed; }
    public void setSpecialPressed(boolean pressed) { this.specialPressed = pressed; }
    public void setSwitchPressed(boolean pressed) { this.switchPressed = pressed; }
    public void setKamehamehaPressed(boolean pressed) { this.kamehamehaPressed = pressed; }
}
