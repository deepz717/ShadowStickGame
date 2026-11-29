package com.example.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.math.Vector2;

import java.util.ArrayList;
import java.util.List;

/**
 * Survival Mode - INFINITE rounds with automatically increasing difficulty
 */
public class SurvivalMode {
    private int currentWave = 1;
    private int score = 0;
    private int enemiesDefeated = 0;

    private final List<EnhancedStickPlayer> activeEnemies;
    private final List<EnhancedStickPlayer> readOnlyActiveEnemies;
    private float waveTimer = 0f;
    private boolean betweenWaves = true;
    private static final float WAVE_COOLDOWN = 5f; // 5 seconds between waves

    // Difficulty scaling
    private float globalDifficultyMultiplier = 1.0f;
    private static final float DIFFICULTY_INCREASE_PER_WAVE = 0.15f;
    private static final int MAX_ENEMIES_PER_WAVE = 8; // Cap to prevent performance issues

    // Power-up spawn chances
    private static final float POWER_UP_SPAWN_CHANCE = 0.3f;

    // Boss wave every certain number of waves
    private static final int BOSS_WAVE_INTERVAL = 5;

    public SurvivalMode() {
        activeEnemies = new ArrayList<>();
        readOnlyActiveEnemies = java.util.Collections.unmodifiableList(activeEnemies);
        startNextWave();
    }

    public void update(float dt, List<PowerUp> powerUps, Vector2 playerPosition) {
        if (dt <= 0f || powerUps == null || playerPosition == null) return;
        if (betweenWaves) {
            waveTimer -= dt;
            if (waveTimer <= 0) {
                betweenWaves = false;
                spawnWaveEnemies();
            }
        } else {
            // Chance to spawn power-up during wave (scales with difficulty)
            float spawnChance = POWER_UP_SPAWN_CHANCE * dt * (1f + (globalDifficultyMultiplier * 0.5f));
            if (Math.random() < spawnChance) {
                spawnRandomPowerUp(powerUps, playerPosition);
            }
        }

    }

    public void onEnemiesUpdated() {
        if (betweenWaves || !activeEnemies.isEmpty()) return;
        betweenWaves = true;
        waveTimer = WAVE_COOLDOWN;
        currentWave++;
        globalDifficultyMultiplier = 1.0f + ((currentWave - 1) * DIFFICULTY_INCREASE_PER_WAVE);
        score += (500 * currentWave) + (int)(currentWave * 100 * globalDifficultyMultiplier);
        Gdx.app.log("Survival", "Wave " + currentWave + " completed! Difficulty: " +
            String.format("%.2f", globalDifficultyMultiplier));
    }

    public void removeDefeatedEnemies() {
        activeEnemies.removeIf(enemy -> enemy.getHealth() <= 0);
    }

    private void startNextWave() {
        betweenWaves = true;
        waveTimer = WAVE_COOLDOWN;
    }

    private void spawnWaveEnemies() {
        activeEnemies.clear();

        // Calculate enemy count with scaling - capped to prevent performance issues
        int baseEnemyCount = 1 + (currentWave / 2);
        int enemyCount = Math.min(MAX_ENEMIES_PER_WAVE,
            (int)(baseEnemyCount * (1f + (globalDifficultyMultiplier * 0.5f))));

        // Ensure at least 1 enemy
        enemyCount = Math.max(1, enemyCount);

        // Check if this is a boss wave
        boolean isBossWave = (currentWave % BOSS_WAVE_INTERVAL == 0);

        if (isBossWave) {
            spawnBossWave(enemyCount);
        } else {
            spawnNormalWave(enemyCount);
        }

        Gdx.app.log("Survival", "Wave " + currentWave + " started! Enemies: " + enemyCount +
            (isBossWave ? " (BOSS WAVE)" : ""));
    }

    private void spawnNormalWave(int enemyCount) {
        for (int i = 0; i < enemyCount; i++) {
            EnhancedStickPlayer enemy = createWaveEnemy(i, enemyCount);
            activeEnemies.add(enemy);
        }
    }

    private void spawnBossWave(int enemyCount) {
        // Boss waves have fewer but stronger enemies
        int bossCount = Math.max(1, enemyCount / 2);

        for (int i = 0; i < bossCount; i++) {
            EnhancedStickPlayer boss = createBossEnemy(i, bossCount);
            activeEnemies.add(boss);
        }
    }

    private EnhancedStickPlayer createWaveEnemy(int index, int totalEnemies) {
        // Spread enemies out across the right side of screen
        float xPos = 600f + (index * (150f / totalEnemies));
        Vector2 startPos = new Vector2(xPos, 100f);

        // Health scales with wave and difficulty
        int baseHealth = 100 + (currentWave * 25);
        int scaledHealth = (int)(baseHealth * globalDifficultyMultiplier);
        EnhancedStickPlayer enemy = new EnhancedStickPlayer(startPos, false, scaledHealth);

        // Configure enemy based on wave and difficulty
        configureWaveEnemy(enemy, currentWave);

        return enemy;
    }

    private EnhancedStickPlayer createBossEnemy(int index, int totalBosses) {
        // Bosses spawn further apart
        float xPos = 550f + (index * 100f);
        Vector2 startPos = new Vector2(xPos, 100f);

        // Bosses have significantly more health
        int bossHealth = (int)((200 + (currentWave * 50)) * globalDifficultyMultiplier * 1.5f);
        EnhancedStickPlayer boss = new EnhancedStickPlayer(startPos, false, bossHealth);

        // Bosses get special configuration
        configureBossEnemy(boss, currentWave);

        return boss;
    }

    private void configureWaveEnemy(EnhancedStickPlayer enemy, int wave) {
        // Set weapon based on wave with some randomness for variety
        int weaponTier = Math.min(4, 1 + (wave / 3));

        // Add some random variation to weapons
        int weaponCycles = weaponTier + (Math.random() < 0.3f ? 1 : 0);
        for (int i = 0; i < weaponCycles; i++) {
            enemy.switchWeapon();
        }

        // Increase stats based on wave and difficulty
        float damageMultiplier = (0.7f + (wave * 0.1f)) * globalDifficultyMultiplier;
        float speedMultiplier = Math.min(1.5f, (0.8f + (wave * 0.03f)) * globalDifficultyMultiplier);

        enemy.setDamageMultiplier(damageMultiplier);
        enemy.setSpeedMultiplier(speedMultiplier);

        // Chance for special abilities in higher waves
        if (wave > 10 && Math.random() < 0.3f) {
            // This enemy might have special behavior - you can extend this
            enemy.setDamageMultiplier(damageMultiplier * 1.2f); // Elite enemy
        }
    }

    private void configureBossEnemy(EnhancedStickPlayer boss, int wave) {
        // Bosses always get the best weapons
        int maxWeaponCycles = 3 + (wave / BOSS_WAVE_INTERVAL);
        for (int i = 0; i < maxWeaponCycles; i++) {
            boss.switchWeapon();
        }

        // Bosses are significantly stronger
        float bossDamageMultiplier = (1.0f + (wave * 0.15f)) * globalDifficultyMultiplier;
        float bossSpeedMultiplier = Math.min(1.8f, (1.0f + (wave * 0.05f)) * globalDifficultyMultiplier);

        boss.setDamageMultiplier(bossDamageMultiplier);
        boss.setSpeedMultiplier(bossSpeedMultiplier);

        // Bosses have a chance to use Kamehameha in higher waves
        if (wave > 15) {
            // You could add special boss behaviors here
        }
    }

    private void spawnRandomPowerUp(List<PowerUp> powerUps, Vector2 playerPosition) {
        // Spawn power-up away from player
        float x = 100f + (float)Math.random() * 600f;
        float y = 120f;

        // Ensure power-up doesn't spawn too close to player
        while (Math.abs(x - playerPosition.x) < 100f) {
            x = 100f + (float)Math.random() * 600f;
        }

        PowerUp.Type[] types = PowerUp.Type.values();

        // Higher waves have better chance for rare power-ups
        PowerUp.Type powerUpType;
        double rareChance = Math.min(0.75f, 0.1f + (currentWave * 0.01f));

        if (Math.random() < rareChance && currentWave > 5) {
            // Rare power-up (damage or weapon)
            powerUpType = Math.random() < 0.5f ? PowerUp.Type.DAMAGE : PowerUp.Type.WEAPON;
        } else {
            // Common power-up
            powerUpType = types[(int)(Math.random() * types.length)];
        }

        powerUps.add(new PowerUp(x, y, powerUpType));
    }

    public void registerEnemyDefeat() {
        enemiesDefeated++;

        // Score scales with wave and difficulty
        int basePoints = 100 * currentWave;
        int bonusPoints = (int)(currentWave * 50 * globalDifficultyMultiplier);
        score += basePoints + bonusPoints;

        // Boss kills give extra points
        if (currentWave % BOSS_WAVE_INTERVAL == 0) {
            score += 1000 * (currentWave / BOSS_WAVE_INTERVAL);
        }
    }

    // New method to get wave info for UI
    public String getWaveInfo() {
        if (isBossWave()) {
            return "BOSS WAVE " + currentWave;
        } else {
            return "Wave " + currentWave;
        }
    }

    public boolean isBossWave() {
        return currentWave % BOSS_WAVE_INTERVAL == 0;
    }

    public float getDifficultyMultiplier() {
        return globalDifficultyMultiplier;
    }

    public int getEnemiesRemaining() {
        return activeEnemies.size();
    }

    public List<EnhancedStickPlayer> getActiveEnemies() { return readOnlyActiveEnemies; }
    public int getCurrentWave() { return currentWave; }
    public int getScore() { return score; }
    public int getEnemiesDefeated() { return enemiesDefeated; }
    public boolean isBetweenWaves() { return betweenWaves; }
    public float getWaveTimer() { return waveTimer; }
}
