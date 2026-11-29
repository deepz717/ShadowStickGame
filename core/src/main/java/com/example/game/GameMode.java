package com.example.game;

/**
 * Game modes available in the game
 */
public enum GameMode {
    VERSUS("1v1 Versus", "Classic 1v1 combat"),
    ARCADE("Arcade Mode", "8 AI opponents + boss fights"),
    SURVIVAL("Survival Mode", "Endless waves with power-ups"),
    TRAINING("Training Mode", "Practice combos on a training dummy"),
    ONLINE("Online 1v1", "Fight another player over the internet"),
    TAG_TEAM("Tag Team Mode", "Switch between two characters");

    private final String displayName;
    private final String description;

    GameMode(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public String getDisplayName() { return displayName; }
    public String getDescription() { return description; }
}
