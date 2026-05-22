package com.example.game;

import com.badlogic.gdx.graphics.OrthographicCamera;

/**
 * Screen shake effect for impactful hits
 */
public class ScreenShake {
    private float intensity = 0f;
    private float duration = 0f;
    private float originalX, originalY;
    private OrthographicCamera camera;

    public ScreenShake(OrthographicCamera camera) {
        this.camera = camera;
        this.originalX = camera.position.x;
        this.originalY = camera.position.y;
    }

    public void shake(float intensity, float duration) {
        this.intensity = Math.max(this.intensity, intensity);
        this.duration = Math.max(this.duration, duration);
    }

    public void update(float dt) {
        if (duration > 0) {
            duration -= dt;

            // Apply random shake to camera
            float shakeX = (float)(Math.random() - 0.5) * intensity * 2;
            float shakeY = (float)(Math.random() - 0.5) * intensity * 2;
            camera.translate(shakeX, shakeY, 0);

            // Reduce intensity over time
            intensity *= (1 - dt * 5f);

            if (duration <= 0) {
                // Reset camera to original position
                camera.position.x = originalX;
                camera.position.y = originalY;
                intensity = 0f;
            }
        }
    }

    public void reset() {
        camera.position.x = originalX;
        camera.position.y = originalY;
        intensity = 0f;
        duration = 0f;
    }

    public void setOriginalPosition(float x, float y) {
        this.originalX = x;
        this.originalY = y;
    }

    public boolean isShaking() {
        return duration > 0;
    }
}
