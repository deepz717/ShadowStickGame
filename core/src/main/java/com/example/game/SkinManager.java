
package com.example.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;

public class SkinManager {
    private static final String PREFS_NAME = "stickfighter_skins";
    private static Preferences prefs;
    private static CharacterSkin currentSkin = CharacterSkin.DEFAULT;
    private static int currentPlayerLevel = 1;
    private static int currentHighScore = 0;

    public static void init() {
        prefs = Gdx.app.getPreferences(PREFS_NAME);
        loadUnlockedSkins();
        loadCurrentSkin();
    }

    private static void loadUnlockedSkins() {
        // Load which skins are unlocked from preferences
        for (CharacterSkin skin : CharacterSkin.ALL_SKINS) {
            String key = "unlocked_" + skin.getName();
            if (!prefs.contains(key)) {
                prefs.putBoolean(key, skin.getName().equals("Default"));
            }
        }
        prefs.flush();
    }

    public static boolean isSkinUnlocked(CharacterSkin skin) {
        return prefs.getBoolean("unlocked_" + skin.getName(), false);
    }

    public static void unlockSkin(CharacterSkin skin) {
        if (!isSkinUnlocked(skin)) {
            prefs.putBoolean("unlocked_" + skin.getName(), true);
            prefs.flush();
        }
    }

    public static void setCurrentSkin(CharacterSkin skin) {
        if (isSkinUnlocked(skin)) {
            currentSkin = skin;
            prefs.putString("current_skin", skin.getName());
            prefs.flush();
        }
    }

    private static void loadCurrentSkin() {
        String skinName = prefs.getString("current_skin", "Default");
        for (CharacterSkin skin : CharacterSkin.ALL_SKINS) {
            if (skin.getName().equals(skinName) && isSkinUnlocked(skin)) {
                currentSkin = skin;
                return;
            }
        }
        currentSkin = CharacterSkin.DEFAULT;
    }

    public static void updateUnlocks(int playerLevel, int highScore) {
        currentPlayerLevel = playerLevel;
        currentHighScore = highScore;

        for (CharacterSkin skin : CharacterSkin.ALL_SKINS) {
            if (!isSkinUnlocked(skin) && skin.isUnlocked(playerLevel, highScore)) {
                unlockSkin(skin);
            }
        }
    }

    public static CharacterSkin getCurrentSkin() { return currentSkin; }
    public static void applySkinToPlayer(StickPlayer player) {
        if (player instanceof EnhancedStickPlayer) {
            EnhancedStickPlayer enhanced = (EnhancedStickPlayer) player;
            enhanced.setSkin(currentSkin);
        }
    }
}
