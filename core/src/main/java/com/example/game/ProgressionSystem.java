package com.example.game;

import java.util.ArrayList;
import java.util.List;

public class ProgressionSystem {
    private int level = 1;
    private int xp = 0;
    private int xpToNextLevel = 100;
    private List<String> unlockedAbilities = new ArrayList<>();
    private float damageBonus = 1.0f;
    private float healthBonus = 1.0f;
    private float speedBonus = 1.0f;

    public ProgressionSystem() {
        updateBonuses();
    }

    public void addXP(int amount, StickPlayer player) {
        xp += amount;

        // Check for level up
        while (xp >= xpToNextLevel) {
            levelUp(player);
        }

        // Update bonuses based on level
        updateBonuses();
    }

    private void levelUp(StickPlayer player) {
        level++;
        xp -= xpToNextLevel;
        xpToNextLevel = (int)(xpToNextLevel * 1.2f);

        // Unlock new ability based on level
        if (level == 3 && !unlockedAbilities.contains("AIR_DASH")) {
            unlockedAbilities.add("AIR_DASH");
        } else if (level == 6 && !unlockedAbilities.contains("DOUBLE_JUMP")) {
            unlockedAbilities.add("DOUBLE_JUMP");
        } else if (level == 10 && !unlockedAbilities.contains("SUPER_ARMOR")) {
            unlockedAbilities.add("SUPER_ARMOR");
        } else if (level == 15 && !unlockedAbilities.contains("HEAL_ON_HIT")) {
            unlockedAbilities.add("HEAL_ON_HIT");
        } else if (level == 20 && !unlockedAbilities.contains("RAPID_FIRE")) {
            unlockedAbilities.add("RAPID_FIRE");
        }

        // Add particle effect
        ParticleEffect.levelUpSparkles(player.getPosition().x, player.getPosition().y + 50f);

        // Heal player on level up
        player.takeDamage(-50);
    }

    private void updateBonuses() {
        damageBonus = 1.0f + (level - 1) * 0.05f;
        healthBonus = 1.0f + (level - 1) * 0.1f;
        speedBonus = 1.0f + (level - 1) * 0.03f;
    }

    public boolean hasAbility(String ability) {
        return unlockedAbilities.contains(ability);
    }

    public float getDamageBonus() { return damageBonus; }
    public float getHealthBonus() { return healthBonus; }
    public float getSpeedBonus() { return speedBonus; }
    public int getLevel() { return level; }
    public int getXp() { return xp; }
    public int getXpToNextLevel() { return xpToNextLevel; }
    public float getXpProgress() { return (float)xp / xpToNextLevel; }
    public List<String> getUnlockedAbilities() { return unlockedAbilities; }

    public String getNextAbilityPreview() {
        if (level < 3) return "Level 3: AIR_DASH";
        if (level < 6) return "Level 6: DOUBLE_JUMP";
        if (level < 10) return "Level 10: SUPER_ARMOR";
        if (level < 15) return "Level 15: HEAL_ON_HIT";
        if (level < 20) return "Level 20: RAPID_FIRE";
        return "MAX LEVEL";
    }
}
