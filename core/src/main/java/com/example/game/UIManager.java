package com.example.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;

/**
 * Complete UIManager with all drawing methods.
 * - Uses two cached fonts and a GlyphLayout to avoid allocations.
 * - Draws in-game HUD, virtual controls, settings menu, and game-over UI.
 * - Settings icon is a hamburger (☰) for reliable rendering.
 * - Updated for new weapon system and Kamehameha indicators
 * - FIXED: Proper text positioning to prevent overlapping
 * - FIXED: ShapeRenderer state management
 * - UPDATED: All buttons now have INVISIBLE style (just outlines) like joystick
 * - ADDED: Training mode support with hit counter and DPS display
 */
public class UIManager {
    private final GameScreen gameScreen;
    private final BitmapFont bodyFont;
    private final BitmapFont titleFont;
    private final GlyphLayout layout;
    private float weaponSwitchPulse;

    // Settings button (top-right)
    private final Rectangle settingsButton = new Rectangle();

    // Settings menu
    private final Rectangle settingsPanel = new Rectangle();
    private final Rectangle closeSettingsButton = new Rectangle();

    // Audio sliders
    private final Rectangle musicSlider = new Rectangle();
    private final Rectangle sfxSlider = new Rectangle();

    // Settings buttons
    private final Rectangle restartButtonSettings = new Rectangle();
    private final Rectangle quitButton = new Rectangle();
    private final Rectangle homeButton = new Rectangle();
    private final Rectangle profileButton = new Rectangle();
    private final Rectangle previewArenasButton = new Rectangle();
    private final Rectangle homeConfirmButton = new Rectangle();
    private final Rectangle homeCancelButton = new Rectangle();

    // Restart button (game over)
    private final Rectangle restartButtonGameOver = new Rectangle();

    public UIManager(GameScreen gameScreen) {
        this.gameScreen = gameScreen;

        this.bodyFont = new BitmapFont();
        this.bodyFont.getData().setScale(1.05f);

        this.titleFont = new BitmapFont();
        this.titleFont.getData().setScale(1.45f);

        this.layout = new GlyphLayout();
        updateLayout();
    }

    public void updateLayout() {
        float width = gameScreen.getCamera().viewportWidth;
        float height = gameScreen.getCamera().viewportHeight;
        settingsButton.set(width - 50f, height - 100f, 40f, 40f);
        float panelWidth = Math.min(520f, Math.max(360f, width - 80f));
        float panelHeight = Math.min(340f, Math.max(280f, height - 50f));
        settingsPanel.set((width - panelWidth) / 2f, (height - panelHeight) / 2f, panelWidth, panelHeight);
        closeSettingsButton.set(settingsPanel.x + settingsPanel.width - 48f,
            settingsPanel.y + settingsPanel.height - 48f, 36f, 36f);
        float sliderWidth = settingsPanel.width - 150f;
        musicSlider.set(settingsPanel.x + 60f, settingsPanel.y + 210f, sliderWidth, 18f);
        sfxSlider.set(settingsPanel.x + 60f, settingsPanel.y + 160f, sliderWidth, 18f);
        restartButtonSettings.set(settingsPanel.x + 55f, settingsPanel.y + 55f, 110f, 42f);
        homeButton.set(settingsPanel.x + (settingsPanel.width - 110f) / 2f, settingsPanel.y + 55f, 110f, 42f);
        quitButton.set(settingsPanel.x + settingsPanel.width - 165f, settingsPanel.y + 55f, 110f, 42f);
        profileButton.set(settingsPanel.x + 35f, settingsPanel.y + 105f, (settingsPanel.width - 90f) / 2f, 42f);
        previewArenasButton.set(settingsPanel.x + settingsPanel.width / 2f + 10f, settingsPanel.y + 105f, (settingsPanel.width - 90f) / 2f, 42f);
        homeConfirmButton.set(settingsPanel.x + settingsPanel.width / 2f + 8f, settingsPanel.y + 80f, 180f, 48f);
        homeCancelButton.set(settingsPanel.x + settingsPanel.width / 2f - 188f, settingsPanel.y + 80f, 180f, 48f);
        restartButtonGameOver.set(width / 2f - 100f, height / 2f - 60f, 200f, 60f);
    }

    public void drawInGameUI() {
        SpriteBatch batch = gameScreen.getBatch();

        // Don't draw in-game UI if game is over, settings are open, or mode selection is open
        if (gameScreen.isGameOver() || gameScreen.isSettingsOpen() || gameScreen.isModeSelectionOpen()) {
            return;
        }

        StickPlayer player1 = gameScreen.getPlayer1();
        StickPlayer player2 = gameScreen.getPlayer2();
        GameMode currentMode = gameScreen.getCurrentGameMode();
        ShapeRenderer sr = gameScreen.getShapeRenderer();
        float width = gameScreen.getCamera().viewportWidth;
        float height = gameScreen.getCamera().viewportHeight;
        sr.begin(ShapeRenderer.ShapeType.Filled);
        sr.setColor(0.025f, 0.035f, 0.06f, 0.82f);
        sr.rect(0f, height - 54f, width, 54f);
        if (player1 != null) {
            int health = currentMode == GameMode.ONLINE && gameScreen.isOnlineMatchActive() ? gameScreen.getOnlineHealthBySlot(0) : player1.getHealth();
            drawHudHealthBar(sr, 20f, height - 37f, Math.min(220f, width * 0.29f), health, player1.getMaxHealth(), 0.12f, 0.72f, 1f);
        }
        if (player2 != null && currentMode != GameMode.TRAINING) {
            float barWidth = Math.min(220f, width * 0.29f);
            int health = currentMode == GameMode.ONLINE && gameScreen.isOnlineMatchActive() ? gameScreen.getOnlineHealthBySlot(1) : player2.getHealth();
            drawHudHealthBar(sr, width - barWidth - 20f, height - 37f, barWidth, health, player2.getMaxHealth(), 1f, 0.28f, 0.3f);
        }
        sr.setColor(0.12f, 0.16f, 0.24f, 1f);
        sr.rect(width / 2f - 44f, height - 43f, 88f, 26f);
        sr.setColor(0.3f, 0.65f, 0.95f, 1f);
        sr.rect(width / 2f - 44f, height - 43f, 88f, 2f);
        drawSettingsGear(sr);
        sr.end();

        batch.begin();

        // FIXED: Proper vertical spacing for left-side UI elements
        float startY = gameScreen.getCamera().viewportHeight - 15f;
        float lineHeight = 20f; // Space between lines

        // Health displays - moved to top
        if (player1 != null) {
            if (currentMode == GameMode.ONLINE && gameScreen.isOnlineMatchActive()) {
                drawFittedText(batch, gameScreen.getOnlineGamerTagBySlot(0), 20f, height - 7f, Math.min(220f, width * 0.29f), 1.05f);
            } else bodyFont.draw(batch, "YOU: " + player1.getHealth() + "/" + player1.getMaxHealth(), 20, startY);
        }

        // Show enemy health only in modes that have enemies
        if (currentMode != null && currentMode != GameMode.TRAINING) {
            if (player2 != null) {
                if (currentMode == GameMode.ONLINE && gameScreen.isOnlineMatchActive()) {
                    float barWidth = Math.min(220f, width * 0.29f);
                    String tag = gameScreen.getOnlineGamerTagBySlot(1);
                    layout.setText(bodyFont, tag);
                    drawFittedText(batch, tag, width - barWidth - 20f, height - 7f, barWidth, 1.05f);
                } else bodyFont.draw(batch, "ENEMY: " + player2.getHealth() + "/" + player2.getMaxHealth(), 580, startY);
            }
        }

        // Timer (countdown) - only show in versus mode
        startY -= lineHeight;
        if (currentMode == GameMode.VERSUS || currentMode == GameMode.ONLINE) {
            float timeLeft = currentMode == GameMode.ONLINE ? gameScreen.getOnlineRemainingMs() / 1000f :
                gameScreen.getGameTimeLimit() - gameScreen.getGameTimer();
            if (timeLeft < 0f) timeLeft = 0f;
            int minutes = (int) (timeLeft / 60f);
            int seconds = (int) (timeLeft % 60f);

            if (timeLeft < 30f) {
                bodyFont.setColor(1f, 0f, 0f, 1f);
            } else {
                bodyFont.setColor(1f, 1f, 1f, 1f);
            }
            bodyFont.draw(batch, String.format("TIME: %02d:%02d", minutes, seconds),
                gameScreen.getCamera().viewportWidth / 2f - 50f, startY);
            bodyFont.setColor(1f, 1f, 1f, 1f);
        } else if (currentMode != null) {
            // For other modes, just show a separator or mode name
            bodyFont.setColor(0.8f, 0.8f, 0.8f, 1f);
            switch (currentMode) {
                case ARCADE:
                    bodyFont.draw(batch, "ARCADE MODE", gameScreen.getCamera().viewportWidth / 2f - 50f, startY);
                    break;
                case SURVIVAL:
                    bodyFont.draw(batch, "SURVIVAL MODE", gameScreen.getCamera().viewportWidth / 2f - 50f, startY);
                    break;
                case TRAINING:
                    bodyFont.draw(batch, "TRAINING MODE", gameScreen.getCamera().viewportWidth / 2f - 50f, startY);
                    break;
                case ONLINE:
                    long latency = gameScreen.getOnlineLatencyMs();
                    String onlineLabel;
                    if (gameScreen.isOnlineConnected()) {
                        onlineLabel = "ONLINE 1v1 · " + (latency < 0 ? "PING…" : latency + " ms");
                    } else {
                        String status = gameScreen.getOnlineStatus();
                        if (status.contains("Retrying")) onlineLabel = "RECONNECTING…";
                        else if (status.contains("timed out") || status.contains("waking")) onlineLabel = "SERVER WAKING…";
                        else if (status.contains("error") || status.contains("failed")) onlineLabel = "CONNECTION ERROR";
                        else onlineLabel = "CONNECTING…";
                    }
                    bodyFont.draw(batch, onlineLabel, gameScreen.getCamera().viewportWidth / 2f - 72f, startY);
                    break;
                default:
                    break;
            }
            bodyFont.setColor(1f, 1f, 1f, 1f);
        }

        if (currentMode == GameMode.ONLINE && gameScreen.isOnlineMatchActive()) {
            startY -= lineHeight;
            bodyFont.setColor(0.55f, 0.88f, 1f, 1f);
            bodyFont.draw(batch, "ROUND " + gameScreen.getOnlineRoundNumber() + "   YOU " +
                gameScreen.getOnlineLocalRoundWins() + " - " + gameScreen.getOnlineOpponentRoundWins() + " OPPONENT",
                gameScreen.getCamera().viewportWidth * 0.5f - 100f, startY);
            bodyFont.setColor(1f, 1f, 1f, 1f);
        }

        // Game mode specific UI - moved further down
        startY -= lineHeight;
        if (currentMode != null) {
            switch (currentMode) {
                case ARCADE:
                    ArcadeMode arcade = gameScreen.getArcadeMode();
                    if (arcade != null) {
                        bodyFont.draw(batch, "ARCADE: " + arcade.getCurrentOpponentNumber() + "/" + arcade.getTotalOpponents(),
                            20, startY);
                        startY -= lineHeight;
                        if (arcade.isBossRound()) {
                            bodyFont.setColor(1f, 0.5f, 0f, 1f);
                            bodyFont.draw(batch, "BOSS FIGHT!", 350, startY);
                            bodyFont.setColor(1f, 1f, 1f, 1f);
                        }
                    }
                    break;

                case SURVIVAL:
                    SurvivalMode survival = gameScreen.getSurvivalMode();
                    if (survival != null) {
                        if (survival.isBossWave()) {
                            bodyFont.setColor(1f, 0.5f, 0f, 1f);
                            bodyFont.draw(batch, "BOSS WAVE: " + survival.getCurrentWave(), 20, startY);
                            bodyFont.setColor(1f, 1f, 1f, 1f);
                        } else {
                            bodyFont.draw(batch, "WAVE: " + survival.getCurrentWave(), 20, startY);
                        }
                        startY -= lineHeight;
                        bodyFont.draw(batch, "KILLS: " + survival.getEnemiesDefeated(), 20, startY);
                        startY -= lineHeight;
                        bodyFont.draw(batch, "ENEMIES: " + survival.getEnemiesRemaining(), 20, startY);
                        startY -= lineHeight;
                        bodyFont.draw(batch, "DIFFICULTY: " + String.format("%.1f", survival.getDifficultyMultiplier()) + "x",
                            20, startY);

                        if (survival.isBetweenWaves()) {
                            bodyFont.setColor(0f, 1f, 0f, 1f);
                            bodyFont.draw(batch, "NEXT WAVE: " + String.format("%.1f", survival.getWaveTimer()), 350, startY);
                            bodyFont.setColor(1f, 1f, 1f, 1f);
                        }
                    }
                    break;

                case TRAINING:
                    TrainingDummy dummy = gameScreen.getTrainingDummy();
                    if (dummy != null) {
                        bodyFont.draw(batch, "HITS: " + dummy.getHitCounter(), 20, startY);
                        startY -= lineHeight;
                        bodyFont.draw(batch, "TOTAL DMG: " + (int)dummy.getTotalDamageTaken(), 20, startY);
                        startY -= lineHeight;
                        bodyFont.draw(batch, "DPS: " + String.format("%.1f", dummy.getDPS()), 20, startY);

                        // Tips for training mode (only show if space allows)
                        if (startY > 200) {
                            startY -= lineHeight;
                            bodyFont.setColor(0.8f, 0.8f, 0.8f, 1f);
                            bodyFont.draw(batch, "Tips:", 20, startY);
                            startY -= lineHeight;
                            bodyFont.draw(batch, "- Practice combos to increase damage", 20, startY);
                            startY -= lineHeight;
                            bodyFont.draw(batch, "- Use Kamehameha for big hits", 20, startY);
                            startY -= lineHeight;
                            bodyFont.draw(batch, "- Switch weapons to try different attacks", 20, startY);
                            bodyFont.setColor(1f, 1f, 1f, 1f);
                        }
                    }
                    break;

                case VERSUS:
                    // Versus mode doesn't need extra info here
                    break;
            }
        }

        // Special move indicators - moved further down
        startY -= lineHeight;
        if (currentMode == GameMode.ONLINE && gameScreen.getOnlineSpecialCooldownMs() > 0) {
            bodyFont.draw(batch, "SPECIAL: " + String.format("%.1f", gameScreen.getOnlineSpecialCooldownMs() / 1000f) + "s", 20, startY);
        } else if (currentMode == GameMode.ONLINE && gameScreen.isOnlineSpecialCharging()) {
            bodyFont.setColor(1f, 0.78f, 0.38f, 1f);
            bodyFont.draw(batch, "SPECIAL: CHARGING " + String.format("%.0f", gameScreen.getOnlineSpecialCharge() * 100f) + "%", 20, startY);
            bodyFont.setColor(1f, 1f, 1f, 1f);
        } else if (currentMode == GameMode.ONLINE) {
            bodyFont.draw(batch, "SPECIAL: READY", 20, startY);
        } else if (gameScreen.getSpecialCooldown() > 0f) {
            bodyFont.draw(batch,
                "SPECIAL: " + String.format("%.1f", gameScreen.getSpecialCooldown()) + "s",
                20, startY);
        } else if (gameScreen.isSpecialReady() && currentMode != GameMode.TRAINING) {
            bodyFont.draw(batch, "SPECIAL: READY!", 20, startY);
        } else if (currentMode != GameMode.TRAINING) {
            bodyFont.draw(batch, "SPECIAL: CHARGING", 20, startY);
        }

        // Charge indicator - moved further down
        startY -= lineHeight;
        float charge = currentMode == GameMode.ONLINE ? gameScreen.getOnlineSpecialCharge() : gameScreen.getSpecialCharge();
        if (charge > 0f && (currentMode == GameMode.ONLINE || gameScreen.getSpecialCooldown() <= 0f)) {
            bodyFont.draw(batch,
                "CHARGE: " + String.format("%.0f", charge * (currentMode == GameMode.ONLINE ? 100f : 1f)) + "%",
                20, startY);
        }

        // Weapon display - moved further down
        if (player1 != null) {
            startY -= lineHeight;
            Weapon currentWeapon = player1.getCurrentWeapon();
            String weaponText = "WEAPON: " + (currentWeapon != null ? currentWeapon.getWeaponName() : "NONE");
            bodyFont.draw(batch, weaponText, 20, startY);
        }

        // Kamehameha charge indicator - moved to bottom
        if (player1 instanceof EnhancedStickPlayer) {
            startY -= lineHeight;
            EnhancedStickPlayer enhancedPlayer = (EnhancedStickPlayer) player1;
            if (enhancedPlayer.isChargingKamehameha()) {
                float chargePercent = enhancedPlayer.getKamehamehaChargeProgress() * 100f;
                bodyFont.setColor(0.2f, 0.6f, 1f, 1f);
                bodyFont.draw(batch, "KAMEHAMEHA: " + String.format("%.0f", chargePercent) + "%", 20, startY);
                bodyFont.setColor(1f, 1f, 1f, 1f);
            }

            // Kamehameha active indicator on next line if needed
            if (enhancedPlayer.isThrowingKamehameha()) {
                startY -= lineHeight;
                bodyFont.setColor(0.2f, 0.6f, 1f, 1f);
                bodyFont.draw(batch, "KAMEHAMEHA ACTIVE!", 20, startY);
                bodyFont.setColor(1f, 1f, 1f, 1f);
            }
        }

        // Score display - moved to bottom left
        startY -= lineHeight;
        bodyFont.draw(batch, "SCORE: " + getCurrentScore(), 20, startY);

        batch.end();
    }

    public void drawSettingsIcon() {
        ShapeRenderer sr = gameScreen.getShapeRenderer();
        sr.begin(ShapeRenderer.ShapeType.Filled);
        sr.setColor(0.045f, 0.08f, 0.13f, 1f);
        sr.circle(settingsButton.x + settingsButton.width / 2f, settingsButton.y + settingsButton.height / 2f, 19f);
        drawSettingsGear(sr);
        sr.end();
    }

    private void drawSettingsGear(ShapeRenderer sr) {
        float gearX = settingsButton.x + settingsButton.width / 2f;
        float gearY = settingsButton.y + settingsButton.height / 2f;
        sr.setColor(0.55f, 0.8f, 0.95f, 1f);
        for (int i = 0; i < 8; i++) {
            float angle = (float)Math.toRadians(i * 45f);
            sr.rectLine(gearX + (float)Math.cos(angle) * 6f, gearY + (float)Math.sin(angle) * 6f,
                gearX + (float)Math.cos(angle) * 12f, gearY + (float)Math.sin(angle) * 12f, 4f);
        }
        sr.circle(gearX, gearY, 8f);
        sr.setColor(0.025f, 0.035f, 0.06f, 1f);
        sr.circle(gearX, gearY, 3.5f);
    }

    // Helper method to get the current score based on game mode
    private int getCurrentScore() {
        GameMode currentMode = gameScreen.getCurrentGameMode();
        if (currentMode == null) return 0;

        switch (currentMode) {
            case ARCADE:
                ArcadeMode arcade = gameScreen.getArcadeMode();
                return arcade != null ? arcade.getScore() : 0;
            case SURVIVAL:
                SurvivalMode survival = gameScreen.getSurvivalMode();
                return survival != null ? survival.getScore() : 0;
            case VERSUS:
                return (int)gameScreen.getGameTimer(); // Use timer as score in versus
            case TRAINING:
                TrainingDummy dummy = gameScreen.getTrainingDummy();
                return dummy != null ? dummy.getHitCounter() : 0; // Show hits as score
            default:
                return 0;
        }
    }

    // --- Game Over overlay + restart button ---
    public void drawGameOverUI() {
        SpriteBatch batch = gameScreen.getBatch();
        ShapeRenderer shapeRenderer = gameScreen.getShapeRenderer();

        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        float panelX = gameScreen.getCamera().viewportWidth / 2f - 245f;
        float panelY = gameScreen.getCamera().viewportHeight / 2f - 128f;
        shapeRenderer.setColor(0.025f, 0.045f, 0.075f, 1f);
        shapeRenderer.rect(panelX, panelY, 490f, 256f);
        shapeRenderer.setColor(0.1f, 0.72f, 0.95f, 1f);
        shapeRenderer.rect(panelX, panelY + 252f, 490f, 4f);
        shapeRenderer.end();

        // Button background and border
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        shapeRenderer.setColor(0.07f, 0.28f, 0.34f, 1f);
        shapeRenderer.rect(restartButtonGameOver.x, restartButtonGameOver.y,
            restartButtonGameOver.width, restartButtonGameOver.height);
        shapeRenderer.setColor(0.15f, 0.78f, 0.92f, 1f);
        shapeRenderer.rect(restartButtonGameOver.x, restartButtonGameOver.y + restartButtonGameOver.height - 4f,
            restartButtonGameOver.width, 4f);
        shapeRenderer.end();

        shapeRenderer.begin(ShapeRenderer.ShapeType.Line);
        shapeRenderer.setColor(1f, 1f, 1f, 1f);
        shapeRenderer.rect(restartButtonGameOver.x, restartButtonGameOver.y, restartButtonGameOver.width, restartButtonGameOver.height);
        shapeRenderer.end();

        batch.begin();

        // Draw centered title
        String message = gameScreen.getGameOverMessage();
        if (message == null) message = "GAME OVER";
        titleFont.setColor(message.contains("WIN") || message.contains("COMPLETE")
            ? 0.55f : 1f, message.contains("WIN") || message.contains("COMPLETE") ? 0.92f : 0.92f,
            1f, 1f);
        layout.setText(titleFont, message);
        float centerX = gameScreen.getCamera().viewportWidth / 2f;
        float centerY = gameScreen.getCamera().viewportHeight / 2f;
        titleFont.draw(batch, message, centerX - layout.width / 2f, centerY + 60f);

        // Final time (only for modes that have time limits)
        GameMode currentMode = gameScreen.getCurrentGameMode();
        if (currentMode == GameMode.VERSUS) {
            int minutes = (int) (gameScreen.getGameTimer() / 60f);
            int seconds = (int) (gameScreen.getGameTimer() % 60f);
            String timeText = String.format("Match Time: %02d:%02d", minutes, seconds);
            layout.setText(bodyFont, timeText);
            bodyFont.draw(batch, timeText, centerX - layout.width / 2f, centerY + 25f);
        }

        // Final score
        String scoreText = gameScreen.getCurrentGameMode() == GameMode.ONLINE
            ? "Rounds: " + gameScreen.getOnlineFinalScore() : "Final Score: " + getCurrentScore();
        layout.setText(bodyFont, scoreText);
        bodyFont.draw(batch, scoreText, centerX - layout.width / 2f, centerY - 5f);

        // Button text centered inside restart rectangle
        String btn = gameScreen.isOnlineMatchActive() ? "RETURN TO LOBBY" : "PLAY AGAIN";
        layout.setText(bodyFont, btn);
        bodyFont.draw(batch, btn,
            restartButtonGameOver.x + (restartButtonGameOver.width / 2f) - (layout.width / 2f),
            restartButtonGameOver.y + (restartButtonGameOver.height / 2f) + (layout.height / 2f));

        batch.end();
        titleFont.setColor(1f, 1f, 1f, 1f);
    }

    // --- Settings panel with sliders and action buttons ---
    public void drawSettingsMenu() {
        SpriteBatch batch = gameScreen.getBatch();
        ShapeRenderer shapeRenderer = gameScreen.getShapeRenderer();
        float musicVolume = gameScreen.getMusicVolume();
        float sfxVolume = gameScreen.getSfxVolume();

        // Background overlay
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        shapeRenderer.setColor(0f, 0f, 0f, 0.8f);
        shapeRenderer.rect(0f, 0f, gameScreen.getCamera().viewportWidth, gameScreen.getCamera().viewportHeight);

        // Panel
        shapeRenderer.setColor(0.045f, 0.06f, 0.1f, 1f);
        shapeRenderer.rect(settingsPanel.x, settingsPanel.y, settingsPanel.width, settingsPanel.height);
        shapeRenderer.setColor(0.12f, 0.65f, 0.95f, 1f);
        shapeRenderer.rect(settingsPanel.x, settingsPanel.y + settingsPanel.height - 5f, settingsPanel.width, 5f);

        // Close button
        shapeRenderer.setColor(0.42f, 0.1f, 0.14f, 1f);
        shapeRenderer.rect(closeSettingsButton.x, closeSettingsButton.y, closeSettingsButton.width, closeSettingsButton.height);

        // Slider backgrounds
        shapeRenderer.setColor(0.2f, 0.2f, 0.3f, 1f);
        shapeRenderer.rect(musicSlider.x, musicSlider.y, musicSlider.width, musicSlider.height);
        shapeRenderer.rect(sfxSlider.x, sfxSlider.y, sfxSlider.width, sfxSlider.height);

        // Slider fills
        shapeRenderer.setColor(0.2f, 0.6f, 0.8f, 1f);
        shapeRenderer.rect(musicSlider.x, musicSlider.y, musicSlider.width * musicVolume, musicSlider.height);
        shapeRenderer.rect(sfxSlider.x, sfxSlider.y, sfxSlider.width * sfxVolume, sfxSlider.height);

        // Slider handles
        shapeRenderer.setColor(1f, 1f, 1f, 1f);
        shapeRenderer.rect(musicSlider.x + musicSlider.width * musicVolume - 5f, musicSlider.y - 5f, 10f, 30f);
        shapeRenderer.rect(sfxSlider.x + sfxSlider.width * sfxVolume - 5f, sfxSlider.y - 5f, 10f, 30f);

        // Action buttons
        shapeRenderer.setColor(0.07f, 0.28f, 0.34f, 1f);
        shapeRenderer.rect(restartButtonSettings.x, restartButtonSettings.y, restartButtonSettings.width, restartButtonSettings.height);
        shapeRenderer.setColor(0.035f, 0.16f, 0.24f, 1f);
        shapeRenderer.rect(profileButton.x, profileButton.y, profileButton.width, profileButton.height);
        shapeRenderer.rect(previewArenasButton.x, previewArenasButton.y, previewArenasButton.width, previewArenasButton.height);
        shapeRenderer.line(homeButton.x + 17f, homeButton.y + 23f, homeButton.x + 28f, homeButton.y + 34f);
        shapeRenderer.line(homeButton.x + 28f, homeButton.y + 34f, homeButton.x + 39f, homeButton.y + 23f);
        shapeRenderer.rect(homeButton.x + 20f, homeButton.y + 12f, 16f, 12f);
        shapeRenderer.setColor(0.12f, 0.66f, 0.82f, 1f);
        shapeRenderer.rect(homeButton.x, homeButton.y, homeButton.width, homeButton.height);

        shapeRenderer.setColor(0.42f, 0.1f, 0.14f, 1f);
        shapeRenderer.rect(quitButton.x, quitButton.y, quitButton.width, quitButton.height);
        shapeRenderer.end();

        // Draw borders for buttons
        shapeRenderer.begin(ShapeRenderer.ShapeType.Line);
        shapeRenderer.setColor(1f, 1f, 1f, 1f);
        shapeRenderer.rect(restartButtonSettings.x, restartButtonSettings.y, restartButtonSettings.width, restartButtonSettings.height);
        shapeRenderer.rect(homeButton.x, homeButton.y, homeButton.width, homeButton.height);
        shapeRenderer.rect(quitButton.x, quitButton.y, quitButton.width, quitButton.height);
        shapeRenderer.rect(profileButton.x, profileButton.y, profileButton.width, profileButton.height);
        shapeRenderer.rect(previewArenasButton.x, previewArenasButton.y, previewArenasButton.width, previewArenasButton.height);
        shapeRenderer.end();

        batch.begin();

        // Title
        layout.setText(titleFont, "SETTINGS");
        titleFont.draw(batch, "SETTINGS", settingsPanel.x + (settingsPanel.width - layout.width) / 2f,
            settingsPanel.y + settingsPanel.height - 20f);

        // Labels
        bodyFont.draw(batch, "Music Volume", musicSlider.x, musicSlider.y + musicSlider.height + 20f);
        bodyFont.draw(batch, "Sound Effects", sfxSlider.x, sfxSlider.y + sfxSlider.height + 20f);

        // Percentages
        bodyFont.draw(batch, String.format("%.0f%%", musicVolume * 100f), musicSlider.x + musicSlider.width + 10f, musicSlider.y + musicSlider.height + 20f);
        bodyFont.draw(batch, String.format("%.0f%%", sfxVolume * 100f), sfxSlider.x + sfxSlider.width + 10f, sfxSlider.y + sfxSlider.height + 20f);

        // Buttons labels
        bodyFont.draw(batch, "RESTART", restartButtonSettings.x + 20f, restartButtonSettings.y + 25f);
        bodyFont.draw(batch, "HOME", homeButton.x + 47f, homeButton.y + 25f);
        bodyFont.draw(batch, "EXIT", quitButton.x + 35f, quitButton.y + 25f);
        String profile = gameScreen.getGamerTag().isEmpty() ? "SET GAMER TAG" : "TAG: " + gameScreen.getGamerTag();
        drawFittedText(batch, profile, profileButton.x + 10f, profileButton.y + 26f, profileButton.width - 20f, 1.05f);
        bodyFont.draw(batch, "ARENA PREVIEW", previewArenasButton.x + 14f, previewArenasButton.y + 26f);
        if (!gameScreen.getGamerTagFeedback().isEmpty()) {
            bodyFont.setColor(1f, 0.62f, 0.48f, 1f);
            drawFittedText(batch, gameScreen.getGamerTagFeedback(), settingsPanel.x + 24f, settingsPanel.y + 220f, settingsPanel.width - 48f, 0.85f);
            bodyFont.setColor(1f, 1f, 1f, 1f);
        }

        // Close X
        bodyFont.draw(batch, "X", closeSettingsButton.x + 15f, closeSettingsButton.y + 27f);

        batch.end();
    }

    public void drawHomeConfirmation() {
        ShapeRenderer sr = gameScreen.getShapeRenderer();
        SpriteBatch batch = gameScreen.getBatch();
        sr.begin(ShapeRenderer.ShapeType.Filled);
        sr.setColor(0f, 0f, 0f, 0.78f);
        sr.rect(0f, 0f, gameScreen.getCamera().viewportWidth, gameScreen.getCamera().viewportHeight);
        sr.setColor(0.035f, 0.055f, 0.09f, 1f);
        sr.rect(settingsPanel.x + 30f, settingsPanel.y + 55f, settingsPanel.width - 60f, settingsPanel.height - 110f);
        sr.setColor(0.12f, 0.65f, 0.95f, 1f);
        sr.rect(settingsPanel.x + 30f, settingsPanel.y + settingsPanel.height - 55f, settingsPanel.width - 60f, 4f);
        sr.setColor(0.18f, 0.22f, 0.3f, 1f);
        sr.rect(homeCancelButton.x, homeCancelButton.y, homeCancelButton.width, homeCancelButton.height);
        sr.setColor(0.04f, 0.42f, 0.55f, 1f);
        sr.rect(homeConfirmButton.x, homeConfirmButton.y, homeConfirmButton.width, homeConfirmButton.height);
        sr.end();
        batch.begin();
        titleFont.draw(batch, "Return to Main Menu?", settingsPanel.x + 112f, settingsPanel.y + settingsPanel.height - 100f);
        bodyFont.draw(batch, "The current match will end.", settingsPanel.x + 132f, settingsPanel.y + settingsPanel.height - 145f);
        bodyFont.draw(batch, "CANCEL", homeCancelButton.x + 53f, homeCancelButton.y + 29f);
        bodyFont.draw(batch, "YES, GO HOME", homeConfirmButton.x + 28f, homeConfirmButton.y + 29f);
        batch.end();
    }

    private void drawFittedText(SpriteBatch batch, String text, float x, float y, float maxWidth, float baseScale) {
        layout.setText(bodyFont, text);
        float scale = Math.min(baseScale, maxWidth / Math.max(1f, layout.width));
        bodyFont.getData().setScale(scale);
        bodyFont.draw(batch, text, x, y);
        bodyFont.getData().setScale(1.05f);
    }

    // --- On-screen virtual controls - INVISIBLE BUTTONS (just outlines like joystick) ---
    public void drawVirtualControls() {
        // Don't draw controls in mode selection, settings, or game over
        if (gameScreen.isModeSelectionOpen() || gameScreen.isSettingsOpen() || gameScreen.isGameOver()) {
            return;
        }

        InputManager input = gameScreen.getInputManager();
        ShapeRenderer shapeRenderer = gameScreen.getShapeRenderer();
        SpriteBatch batch = gameScreen.getBatch();

        // Draw all button OUTLINES only (like joystick)
        shapeRenderer.begin(ShapeRenderer.ShapeType.Line);

        // D-pad outline
        shapeRenderer.setColor(1f, 1f, 1f, 0.3f);
        shapeRenderer.circle(input.getDpadCenter().x, input.getDpadCenter().y, input.getDpadRadius());

        // Joystick knob outline
        if (input.isJoystickActive()) {
            shapeRenderer.setColor(1f, 1f, 1f, 0.6f);
            shapeRenderer.circle(input.getJoystickPos().x, input.getJoystickPos().y, 30f);
        } else {
            shapeRenderer.setColor(1f, 1f, 1f, 0.3f);
            shapeRenderer.circle(input.getDpadCenter().x, input.getDpadCenter().y, 30f);
        }

        // Attack button outline (HIT)
        shapeRenderer.setColor(1f, 1f, 1f, 0.3f);
        shapeRenderer.circle(input.getAttackButtonPos().x, input.getAttackButtonPos().y, input.getAttackButtonRadius());
        shapeRenderer.circle(input.getAttackButtonPos().x, input.getAttackButtonPos().y, input.getAttackButtonRadius() - 15f);

        if (gameScreen.isOnlineMatchActive()) {
            shapeRenderer.setColor(0.28f, 0.84f, 1f, 0.45f);
            shapeRenderer.circle(input.getBlockButtonPos().x, input.getBlockButtonPos().y, input.getBlockButtonRadius());
            shapeRenderer.circle(input.getBlockButtonPos().x, input.getBlockButtonPos().y, input.getBlockButtonRadius() - 10f);
            shapeRenderer.setColor(1f, 0.72f, 0.28f, gameScreen.isOnlineSpecialCharging() ? 0.9f : 0.42f);
            shapeRenderer.circle(input.getTankButtonPos().x, input.getTankButtonPos().y, input.getTankButtonRadius());
            shapeRenderer.circle(input.getTankButtonPos().x, input.getTankButtonPos().y, input.getTankButtonRadius() - 8f);
        }

        // Kamehameha button outline (KAME) - glow when ready
        if ((!gameScreen.isOnlineMatchActive() && gameScreen.isSpecialReady()) ||
            (gameScreen.isOnlineMatchActive() && gameScreen.getOnlineSpecialCooldownMs() == 0)) {
            shapeRenderer.setColor(1f, 1f, 1f, 0.5f);
            shapeRenderer.circle(input.getKamehamehaButtonPos().x, input.getKamehamehaButtonPos().y, input.getKamehamehaButtonRadius() + 5f);
        }

        shapeRenderer.setColor(1f, 1f, 1f, !gameScreen.isOnlineMatchActive() && gameScreen.getSpecialCooldown() > 0f ? 0.15f : 0.3f);
        shapeRenderer.circle(input.getKamehamehaButtonPos().x, input.getKamehamehaButtonPos().y, input.getKamehamehaButtonRadius());
        shapeRenderer.circle(input.getKamehamehaButtonPos().x, input.getKamehamehaButtonPos().y, input.getKamehamehaButtonRadius() - 10f);

        shapeRenderer.end();

        drawWeaponSwitchButton(input);

        // Draw Kamehameha charge indicator arc (semi-transparent outline)
        StickPlayer player1 = gameScreen.getPlayer1();
        if (player1 instanceof EnhancedStickPlayer) {
            EnhancedStickPlayer enhancedPlayer = (EnhancedStickPlayer) player1;
            if (enhancedPlayer.isChargingKamehameha()) {
                shapeRenderer.begin(ShapeRenderer.ShapeType.Line);
                shapeRenderer.setColor(1f, 1f, 1f, 0.4f);
                Vector2 chargeButton = gameScreen.isOnlineMatchActive() ? input.getTankButtonPos() : input.getKamehamehaButtonPos();
                float chargeRadius = gameScreen.isOnlineMatchActive() ? input.getTankButtonRadius() : input.getKamehamehaButtonRadius();
                float progress = gameScreen.isOnlineMatchActive() ? gameScreen.getOnlineSpecialCharge() : enhancedPlayer.getKamehamehaChargeProgress();
                float chargeAngle = 360f * progress;
                shapeRenderer.arc(chargeButton.x, chargeButton.y, chargeRadius - 5f, 90f, chargeAngle);
                shapeRenderer.end();
            }
        }

        // Draw button labels (text)
        batch.begin();

        // Attack button label (HIT)
        bodyFont.setColor(1f, 1f, 1f, 0.5f);
        bodyFont.draw(batch, "HIT", input.getAttackButtonPos().x - 15f, input.getAttackButtonPos().y + 8f);

        // Kamehameha button label (KAME)
        bodyFont.setColor(1f, 1f, 1f, gameScreen.getSpecialCooldown() > 0f ? 0.3f : 0.6f);
        bodyFont.draw(batch, gameScreen.isOnlineMatchActive() ? "DODGE" : "KAME",
            input.getKamehamehaButtonPos().x - (gameScreen.isOnlineMatchActive() ? 25f : 20f), input.getKamehamehaButtonPos().y + 8f);
        if (gameScreen.isOnlineMatchActive()) {
            bodyFont.setColor(0.55f, 0.9f, 1f, 0.75f);
            bodyFont.draw(batch, "BLOCK", input.getBlockButtonPos().x - 22f, input.getBlockButtonPos().y + 8f);
            bodyFont.setColor(1f, 0.82f, 0.48f, 0.9f);
            bodyFont.draw(batch, "KAME", input.getTankButtonPos().x - 18f, input.getTankButtonPos().y + 5f);
        }

        bodyFont.setColor(1f, 1f, 1f, 1f);
        batch.end();
    }

    public void notifyWeaponSwitched() { weaponSwitchPulse = 0.55f; }

    private void drawWeaponSwitchButton(InputManager input) {
        ShapeRenderer shapeRenderer = gameScreen.getShapeRenderer();
        SpriteBatch batch = gameScreen.getBatch();
        float cx = input.getSwitchButtonPos().x, cy = input.getSwitchButtonPos().y;
        float radius = input.getSwitchButtonRadius();
        if (weaponSwitchPulse > 0f) weaponSwitchPulse = Math.max(0f, weaponSwitchPulse - Gdx.graphics.getDeltaTime());
        float pulse = weaponSwitchPulse > 0f ? (float)Math.sin((0.55f - weaponSwitchPulse) * 18f) * 0.5f + 0.5f : 0f;
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        shapeRenderer.setColor(0.025f, 0.055f, 0.095f, 0.94f);
        shapeRenderer.circle(cx, cy, radius);
        shapeRenderer.setColor(0.08f, 0.15f, 0.22f, 0.98f);
        shapeRenderer.circle(cx, cy, radius - 4f);

        // Compact katana mark: polygon blade, cross guard, wrapped handle and pommel.
        float bx = cx + 5f, by = cy + 4f;
        shapeRenderer.setColor(0.78f, 0.89f, 0.98f, 1f);
        shapeRenderer.triangle(bx - 3.4f, by - 5f, bx + 1.4f, by - 2.6f, bx + 20f, by + 22f);
        shapeRenderer.setColor(0.26f, 0.65f, 0.85f, 1f);
        shapeRenderer.triangle(bx - 1f, by - 3.6f, bx + 1.4f, by - 2.6f, bx + 20f, by + 22f);
        shapeRenderer.setColor(0.93f, 0.69f, 0.27f, 1f);
        shapeRenderer.rectLine(bx - 8f, by + 1f, bx + 2f, by - 5f, 3f);
        shapeRenderer.setColor(0.63f, 0.19f, 0.2f, 1f);
        shapeRenderer.rectLine(bx - 2f, by - 4f, bx - 11f, by - 12f, 4.5f);
        shapeRenderer.setColor(0.9f, 0.77f, 0.53f, 1f);
        shapeRenderer.circle(bx - 12f, by - 13f, 2.4f);
        shapeRenderer.end();

        shapeRenderer.begin(ShapeRenderer.ShapeType.Line);
        shapeRenderer.setColor(0.22f, 0.8f, 1f, 0.5f + pulse * 0.5f);
        shapeRenderer.circle(cx, cy, radius - 1f + pulse * 2f);
        shapeRenderer.end();

        StickPlayer player = gameScreen.getPlayer1();
        String weapon = player == null || player.currentWeapon == null ? "WEAPON" : player.currentWeapon.getWeaponName();
        batch.begin();
        bodyFont.getData().setScale(0.56f);
        layout.setText(bodyFont, weapon);
        bodyFont.setColor(0.72f, 0.92f, 1f, 1f);
        bodyFont.draw(batch, weapon, cx - layout.width * 0.5f, cy - radius + 11f);
        bodyFont.getData().setScale(1.05f);
        bodyFont.setColor(1f, 1f, 1f, 0.72f);
        bodyFont.draw(batch, "SWITCH", cx - 25f, cy + radius + 13f);
        bodyFont.setColor(1f, 1f, 1f, 1f);
        batch.end();
    }

    public void drawRoundAnnouncement(RoundAnnouncement announcement) {
        if (announcement == null || !announcement.isActive()) return;
        float progress = announcement.getProgress();
        float fade = Math.min(1f, Math.min(progress / 0.12f, (1f - progress) / 0.14f));
        fade = Math.max(0f, fade);
        float cx = gameScreen.getCamera().viewportWidth * 0.5f;
        float cy = gameScreen.getCamera().viewportHeight * 0.56f;
        float eased = progress < 0.5f ? progress * 2f : (1f - progress) * 2f;

        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        ShapeRenderer sr = gameScreen.getShapeRenderer();
        sr.begin(ShapeRenderer.ShapeType.Filled);
        sr.setColor(0.015f, 0.028f, 0.055f, 0.58f * fade);
        sr.rect(0f, 0f, gameScreen.getCamera().viewportWidth, gameScreen.getCamera().viewportHeight);
        sr.end();
        sr.begin(ShapeRenderer.ShapeType.Line);
        sr.setColor(0.22f, 0.78f, 1f, 0.55f * fade);
        sr.circle(cx, cy, 42f + (1f - eased) * 72f);
        sr.setColor(0.9f, 0.68f, 0.28f, 0.52f * fade);
        sr.circle(cx, cy, 35f + (1f - eased) * 60f);
        sr.end();

        SpriteBatch batch = gameScreen.getBatch();
        batch.begin();
        float oldX = titleFont.getData().scaleX, oldY = titleFont.getData().scaleY;
        titleFont.getData().setScale(oldX * (1.1f + eased * 0.16f), oldY * (1.1f + eased * 0.16f));
        String title = "ROUND " + announcement.getRoundNumber();
        layout.setText(titleFont, title);
        titleFont.setColor(0.82f, 0.95f, 1f, fade);
        titleFont.draw(batch, title, cx - layout.width * 0.5f, cy + layout.height * 0.5f);
        titleFont.getData().setScale(oldX, oldY);
        bodyFont.setColor(1f, 0.76f, 0.34f, fade);
        layout.setText(bodyFont, "FIGHT!");
        bodyFont.draw(batch, "FIGHT!", cx - layout.width * 0.5f, cy - 32f);
        bodyFont.setColor(1f, 1f, 1f, 1f);
        batch.end();
    }

    public void drawOnlineCountdown(int round, long millisRemaining) {
        float cx = gameScreen.getCamera().viewportWidth * 0.5f;
        float cy = gameScreen.getCamera().viewportHeight * 0.56f;
        String message = "ROUND " + round + "  ·  FIGHT IN " + Math.max(1, (millisRemaining + 999) / 1000);
        SpriteBatch batch = gameScreen.getBatch();
        batch.begin();
        layout.setText(titleFont, message);
        titleFont.setColor(0.85f, 0.96f, 1f, 1f);
        titleFont.draw(batch, message, cx - layout.width * 0.5f, cy);
        titleFont.setColor(1f, 1f, 1f, 1f);
        batch.end();
    }

    public void drawOnlineRoundResult(int round, int wins0, int wins1, String winnerId,
                                      String localPlayerId, long transitionMs) {
        float cx = gameScreen.getCamera().viewportWidth * 0.5f;
        float cy = gameScreen.getCamera().viewportHeight * 0.56f;
        boolean draw = "DRAW".equals(winnerId);
        boolean localWon = winnerId.equals(localPlayerId);
        String result = draw ? "ROUND DRAW" : localWon ? "ROUND WON" : "ROUND LOST";
        String score = "SCORE  " + wins0 + " - " + wins1 + "     NEXT ROUND IN " + Math.max(1, (transitionMs + 999) / 1000);
        ShapeRenderer sr = gameScreen.getShapeRenderer();
        sr.begin(ShapeRenderer.ShapeType.Filled);
        sr.setColor(0.015f, 0.028f, 0.055f, 0.58f);
        sr.rect(0f, 0f, gameScreen.getCamera().viewportWidth, gameScreen.getCamera().viewportHeight);
        sr.end();
        SpriteBatch batch = gameScreen.getBatch();
        batch.begin();
        String title = "ROUND " + round + "  ·  " + result;
        layout.setText(titleFont, title);
        titleFont.setColor(draw ? 0.9f : localWon ? 0.55f : 1f,
            draw ? 0.9f : localWon ? 0.95f : 0.45f, 1f, 1f);
        titleFont.draw(batch, title, cx - layout.width * 0.5f, cy + 20f);
        layout.setText(bodyFont, score);
        bodyFont.setColor(1f, 0.82f, 0.48f, 1f);
        bodyFont.draw(batch, score, cx - layout.width * 0.5f, cy - 25f);
        titleFont.setColor(1f, 1f, 1f, 1f);
        bodyFont.setColor(1f, 1f, 1f, 1f);
        batch.end();
    }

    // Add getters for fonts:
    public BitmapFont getTitleFont() { return titleFont; }
    public BitmapFont getBodyFont() { return bodyFont; }

    // --- Getters for UI elements ---
    public Rectangle getSettingsButton() { return settingsButton; }
    public Rectangle getSettingsPanel() { return settingsPanel; }
    public Rectangle getCloseSettingsButton() { return closeSettingsButton; }
    public Rectangle getMusicSlider() { return musicSlider; }
    public Rectangle getSfxSlider() { return sfxSlider; }
    public Rectangle getRestartButtonSettings() { return restartButtonSettings; }
    public Rectangle getQuitButton() { return quitButton; }
    public Rectangle getHomeButton() { return homeButton; }
    public Rectangle getProfileButton() { return profileButton; }
    public Rectangle getPreviewArenasButton() { return previewArenasButton; }
    public Rectangle getHomeConfirmButton() { return homeConfirmButton; }
    public Rectangle getHomeCancelButton() { return homeCancelButton; }
    public Rectangle getRestartButtonGameOver() { return restartButtonGameOver; }

    private void drawHudHealthBar(ShapeRenderer sr, float x, float y, float width, int health, int maxHealth,
                                 float red, float green, float blue) {
        float ratio = maxHealth <= 0 ? 0f : Math.max(0f, Math.min(1f, health / (float)maxHealth));
        sr.setColor(0.09f, 0.11f, 0.16f, 1f);
        sr.rect(x, y, width, 14f);
        sr.setColor(0.22f, 0.06f, 0.09f, 1f);
        sr.rect(x + 2f, y + 2f, width - 4f, 10f);
        sr.setColor(red, green, blue, 1f);
        sr.rect(x + 2f, y + 2f, (width - 4f) * ratio, 10f);
    }

    // Dispose fonts
    public void dispose() {
        try { bodyFont.dispose(); } catch (Throwable ignored) {}
        try { titleFont.dispose(); } catch (Throwable ignored) {}
    }
}
