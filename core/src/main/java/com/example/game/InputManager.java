package com.example.game;

import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;

public class InputManager extends InputAdapter {
    private GameScreen gameScreen;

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

    public InputManager(GameScreen gameScreen) {
        this.gameScreen = gameScreen;
        joystickPos.set(dpadCenter);
    }



    @Override
    public boolean touchDragged(int screenX, int screenY, int pointer) {

        // Let GameScreen handle all UI touches first
        if (gameScreen.handleAllTouches(screenX, screenY, pointer)) {
            return true;
        }
        if (joystickActive && pointer == joystickPointer && !gameScreen.isGameOver()) {
            Vector3 touchPos = gameScreen.getCamera().unproject(new Vector3(screenX, screenY, 0));

            if (isTouchOnWallBoundary(touchPos)) {
                return true;
            }

            Vector2 direction = new Vector2(touchPos.x, touchPos.y).sub(dpadCenter);
            float distance = direction.len();
            if (distance > dpadRadius) {
                direction.nor().scl(dpadRadius);
            }
            joystickPos.set(dpadCenter).add(direction);
            return true;
        }
        return false;
    }

    @Override
    public boolean touchUp(int screenX, int screenY, int pointer, int button) {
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
            gameScreen.releaseKamehameha();
            return true;
        }
        return false;
    }
    // New method to check if any action is active
    public boolean isAnyActionActive() {
        return joystickActive || attackPressed || specialPressed ||
            switchPressed || kamehamehaPressed;
    }

    // In InputManager.java, replace the touchDown method:
    @Override
    public boolean touchDown(int screenX, int screenY, int pointer, int button) {
        Vector3 touchPos = gameScreen.getCamera().unproject(new Vector3(screenX, screenY, 0));

        // Let GameScreen handle all UI touches first
        if (gameScreen.handleAllTouches(screenX, screenY, pointer)) {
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

        // Check if touch is on wall boundaries
        if (isTouchOnWallBoundary(touchPos)) {
            return false;
        }

        // Check D-Pad touch
        if (touchPos.dst(dpadCenter.x, dpadCenter.y, 0) <= dpadRadius && joystickPointer == -1) {
            joystickActive = true;
            joystickPointer = pointer;
            joystickPos.set(touchPos.x, touchPos.y);
            return true;
        }

        // Check attack button
        if (touchPos.dst(attackButtonPos.x, attackButtonPos.y, 0) <= attackButtonRadius && attackPointer == -1) {
            attackPressed = true;
            attackPointer = pointer;
            return true;
        }

        // Check weapon switch button
        if (touchPos.dst(switchButtonPos.x, switchButtonPos.y, 0) <= switchButtonRadius && switchPointer == -1) {
            switchPressed = true;
            switchPointer = pointer;
            gameScreen.switchWeapon();
            return true;
        }

        // Check Kamehameha button
        if (touchPos.dst(kamehamehaButtonPos.x, kamehamehaButtonPos.y, 0) <= kamehamehaButtonRadius &&
            kamehamehaPointer == -1 && gameScreen.isSpecialReady() && gameScreen.getPlayer1().isGrounded()) {
            kamehamehaPressed = true;
            kamehamehaPointer = pointer;
            gameScreen.startKamehamehaCharge();
            return true;
        }

        return false;
    }

    // New method for input validation
    public boolean isValidInputArea(float x, float y) {
        return !isTouchOnWallBoundary(new Vector3(x, y, 0));
    }
    private boolean isTouchOnWallBoundary(Vector3 touchPos) {
        float leftWall = 0;
        float rightWall = 800;
        float wallWidth = 20;

        return (touchPos.x >= leftWall && touchPos.x <= leftWall + wallWidth) ||
            (touchPos.x <= rightWall && touchPos.x >= rightWall - wallWidth);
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
    public boolean isSpecialPressed() { return specialPressed; }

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
