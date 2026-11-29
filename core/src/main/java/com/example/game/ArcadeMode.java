package com.example.game;

import com.badlogic.gdx.math.Vector2;

import java.util.ArrayList;
import java.util.List;

/**
 * Arcade Mode - 8 AI opponents with boss fights
 */
public class ArcadeMode {
    private List<EnhancedStickPlayer> opponents;
    private int currentOpponentIndex = 0;
    private int score = 0;
    private boolean isBossFight = false;
    private int round = 1;

    // Boss appears every 3 rounds
    private static final int BOSS_INTERVAL = 3;
    private static final int TOTAL_OPPONENTS = 8;

    public ArcadeMode() {
        initializeOpponents();
    }

    private void initializeOpponents() {
        opponents = new ArrayList<>();

        // Create 8 unique AI opponents with increasing difficulty
        for (int i = 0; i < TOTAL_OPPONENTS; i++) {
            EnhancedStickPlayer opponent = createOpponent(i + 1);
            opponents.add(opponent);
        }
    }

    private EnhancedStickPlayer createOpponent(int level) {
        Vector2 startPos = new Vector2(600f, 100f);
        EnhancedStickPlayer opponent = new EnhancedStickPlayer(startPos, false, getHealthForLevel(level));

        // Configure opponent based on level
        configureOpponent(opponent, level);

        return opponent;
    }

    private int getHealthForLevel(int level) {
        return 150 + (level * 25); // Increasing health: 175, 200, 225, etc.
    }

    private void configureOpponent(EnhancedStickPlayer opponent, int level) {
        // Set weapon based on level
        if (level <= 2) {
            opponent.switchWeapon(); // Stick -> AK47
        } else if (level <= 4) {
            opponent.switchWeapon(); // AK47 -> Katana
            opponent.switchWeapon(); // Katana -> Shotgun
        } else if (level <= 6) {
            // Keep shotgun for mid-level opponents
        } else {
            // High-level opponents get random weapons
            for (int i = 0; i < level % 4; i++) {
                opponent.switchWeapon();
            }
        }

        // Increase stats based on level
        opponent.setDamageMultiplier(0.8f + (level * 0.1f));
        opponent.setSpeedMultiplier(0.8f + (level * 0.05f));
    }

    public EnhancedStickPlayer getCurrentOpponent() {
        if (currentOpponentIndex < opponents.size()) {
            return opponents.get(currentOpponentIndex);
        }
        return null;
    }

    public boolean isBossRound() {
        return round % BOSS_INTERVAL == 0;
    }

    public void advanceToNextOpponent() {
        currentOpponentIndex++;
        round++;
        score += 100 * round;

        if (currentOpponentIndex < opponents.size()) {
            // Make next opponent slightly stronger
            EnhancedStickPlayer nextOpponent = opponents.get(currentOpponentIndex);
            nextOpponent.setBaseHealth(getHealthForLevel(currentOpponentIndex + 1));
            nextOpponent.setDamageMultiplier(0.8f + ((currentOpponentIndex + 1) * 0.1f));
        }
    }

    public boolean isArcadeComplete() {
        return currentOpponentIndex >= opponents.size();
    }

    public boolean hasCurrentOpponent() {
        return getCurrentOpponent() != null;
    }

    public void reset() {
        currentOpponentIndex = 0;
        score = 0;
        round = 1;
        initializeOpponents();
    }

    public int getScore() { return score; }
    public int getRound() { return round; }
    public int getCurrentOpponentNumber() { return currentOpponentIndex + 1; }
    public int getTotalOpponents() { return TOTAL_OPPONENTS; }
    public boolean isFinalBoss() { return currentOpponentIndex == TOTAL_OPPONENTS - 1; }
}
