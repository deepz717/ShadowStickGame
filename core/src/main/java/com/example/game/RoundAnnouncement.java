package com.example.game;

/** Short, deterministic round intro state shared by the round-based modes. */
public final class RoundAnnouncement {
    public static final float DURATION = 2.4f;
    private int roundNumber;
    private float elapsed;
    private boolean active;

    public void start(int number) {
        if (number < 1) return;
        roundNumber = number;
        elapsed = 0f;
        active = true;
    }

    public void update(float dt) {
        if (!active || dt <= 0f) return;
        elapsed += dt;
        if (elapsed >= DURATION) active = false;
    }

    public boolean isActive() { return active; }
    public void stop() { active = false; elapsed = 0f; }
    public int getRoundNumber() { return roundNumber; }
    public float getProgress() { return Math.min(1f, elapsed / DURATION); }
}
