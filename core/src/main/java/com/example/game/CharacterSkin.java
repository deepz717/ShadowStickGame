package com.example.game;

public class CharacterSkin {
    private String name;
    private float[] bodyColor;
    private float[] weaponColor;
    private float[] auraColor;
    private String specialEffect;
    private int unlockLevel;
    private int unlockScore;

    // Predefined skins
    public static final CharacterSkin DEFAULT = new CharacterSkin("Default",
        new float[]{1f, 1f, 1f}, new float[]{0.5f, 0.3f, 0.1f},
        new float[]{1f, 1f, 1f}, "none", 1, 0);

    public static final CharacterSkin GOLD = new CharacterSkin("Gold",
        new float[]{1f, 0.85f, 0.2f}, new float[]{1f, 0.7f, 0.1f},
        new float[]{1f, 0.9f, 0.3f}, "gold_trail", 5, 5000);

    public static final CharacterSkin NINJA = new CharacterSkin("Ninja",
        new float[]{0.1f, 0.1f, 0.1f}, new float[]{0.2f, 0.2f, 0.2f},
        new float[]{0.3f, 0.3f, 0.3f}, "smoke_trail", 10, 10000);

    public static final CharacterSkin FLAME = new CharacterSkin("Flame",
        new float[]{1f, 0.4f, 0.2f}, new float[]{1f, 0.5f, 0.2f},
        new float[]{1f, 0.3f, 0.1f}, "fire_trail", 15, 20000);

    public static final CharacterSkin ICE = new CharacterSkin("Ice",
        new float[]{0.3f, 0.8f, 1f}, new float[]{0.4f, 0.7f, 1f},
        new float[]{0.5f, 0.9f, 1f}, "ice_trail", 20, 35000);

    public static final CharacterSkin LEGEND = new CharacterSkin("Legend",
        new float[]{0.8f, 0.3f, 0.8f}, new float[]{0.9f, 0.4f, 0.9f},
        new float[]{0.7f, 0.2f, 0.7f}, "rainbow_trail", 30, 50000);

    public static final CharacterSkin[] ALL_SKINS = {DEFAULT, GOLD, NINJA, FLAME, ICE, LEGEND};

    public CharacterSkin(String name, float[] bodyColor, float[] weaponColor,
                         float[] auraColor, String specialEffect, int unlockLevel, int unlockScore) {
        this.name = name;
        this.bodyColor = bodyColor;
        this.weaponColor = weaponColor;
        this.auraColor = auraColor;
        this.specialEffect = specialEffect;
        this.unlockLevel = unlockLevel;
        this.unlockScore = unlockScore;
    }

    public boolean isUnlocked(int playerLevel, int highScore) {
        return playerLevel >= unlockLevel || highScore >= unlockScore;
    }

    // Getters
    public String getName() { return name; }
    public float[] getBodyColor() { return bodyColor; }
    public float[] getWeaponColor() { return weaponColor; }
    public float[] getAuraColor() { return auraColor; }
    public String getSpecialEffect() { return specialEffect; }
    public int getUnlockLevel() { return unlockLevel; }
    public int getUnlockScore() { return unlockScore; }
}
