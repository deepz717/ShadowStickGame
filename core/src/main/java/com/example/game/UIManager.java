package com.example.game;

import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Rectangle;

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

    // Settings button (top-right)
    private final Rectangle settingsButton = new Rectangle(750, 450, 40, 40);

    // Settings menu
    private final Rectangle settingsPanel = new Rectangle(200, 100, 400, 280);
    private final Rectangle closeSettingsButton = new Rectangle(550, 340, 40, 40);

    // Audio sliders
    private final Rectangle musicSlider = new Rectangle(250, 250, 200, 20);
    private final Rectangle sfxSlider = new Rectangle(250, 200, 200, 20);

    // Settings buttons
    private final Rectangle restartButtonSettings = new Rectangle(250, 150, 120, 40);
    private final Rectangle quitButton = new Rectangle(380, 150, 120, 40);

    // Restart button (game over)
    private final Rectangle restartButtonGameOver = new Rectangle(300, 180, 200, 60);

    public UIManager(GameScreen gameScreen) {
        this.gameScreen = gameScreen;

        this.bodyFont = new BitmapFont();
        this.bodyFont.getData().setScale(1.05f);

        this.titleFont = new BitmapFont();
        this.titleFont.getData().setScale(1.45f);

        this.layout = new GlyphLayout();
    }

    public void drawInGameUI() {
        SpriteBatch batch = gameScreen.getBatch();

        // Don't draw in-game UI if game is over, settings are open, or mode selection is open
        if (gameScreen.isGameOver() || gameScreen.isSettingsOpen() || gameScreen.isModeSelectionOpen()) {
            return;
        }

        batch.begin();

        // Settings hamburger icon
        if (!gameScreen.isGameOver() && !gameScreen.isSettingsOpen() && !gameScreen.isModeSelectionOpen()) {
            bodyFont.draw(batch, "☰", settingsButton.x + 10, settingsButton.y + 30);
        }

        // FIXED: Proper vertical spacing for left-side UI elements
        float startY = 450f; // Start from top
        float lineHeight = 20f; // Space between lines

        // Health displays - moved to top
        StickPlayer player1 = gameScreen.getPlayer1();
        StickPlayer player2 = gameScreen.getPlayer2();

        if (player1 != null) {
            bodyFont.draw(batch,
                "YOU: " + player1.getHealth() + "/" + player1.getMaxHealth(),
                20, startY);
        }

        // Show enemy health only in modes that have enemies
        GameMode currentMode = gameScreen.getCurrentGameMode();
        if (currentMode != null && currentMode != GameMode.TRAINING) {
            if (player2 != null) {
                bodyFont.draw(batch,
                    "ENEMY: " + player2.getHealth() + "/" + player2.getMaxHealth(),
                    580, startY);
            }
        }

        // Timer (countdown) - only show in versus mode
        startY -= lineHeight;
        if (currentMode == GameMode.VERSUS) {
            float timeLeft = gameScreen.getGameTimeLimit() - gameScreen.getGameTimer();
            if (timeLeft < 0f) timeLeft = 0f;
            int minutes = (int) (timeLeft / 60f);
            int seconds = (int) (timeLeft % 60f);

            if (timeLeft < 30f) {
                bodyFont.setColor(1f, 0f, 0f, 1f);
            } else {
                bodyFont.setColor(1f, 1f, 1f, 1f);
            }
            bodyFont.draw(batch, String.format("TIME: %02d:%02d", minutes, seconds), 350, startY);
            bodyFont.setColor(1f, 1f, 1f, 1f);
        } else {
            // For other modes, just show a separator or mode name
            bodyFont.setColor(0.8f, 0.8f, 0.8f, 1f);
            switch (currentMode) {
                case ARCADE:
                    bodyFont.draw(batch, "ARCADE MODE", 350, startY);
                    break;
                case SURVIVAL:
                    bodyFont.draw(batch, "SURVIVAL MODE", 350, startY);
                    break;
                case TRAINING:
                    bodyFont.draw(batch, "TRAINING MODE", 350, startY);
                    break;
                default:
                    break;
            }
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
        if (gameScreen.getSpecialCooldown() > 0f) {
            bodyFont.draw(batch,
                "SPECIAL: " + String.format("%.1f", gameScreen.getSpecialCooldown()) + "s",
                20, startY);
        } else if (currentMode != GameMode.TRAINING) {
            bodyFont.draw(batch, "SPECIAL: READY!", 20, startY);
        }

        // Charge indicator - moved further down
        startY -= lineHeight;
        if (gameScreen.getSpecialCharge() > 0f && gameScreen.getSpecialCooldown() <= 0f) {
            bodyFont.draw(batch,
                "CHARGE: " + String.format("%.0f", gameScreen.getSpecialCharge()) + "%",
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

        // Dark overlay
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        shapeRenderer.setColor(0f, 0f, 0f, 0.7f);
        shapeRenderer.rect(0f, 0f, 800f, 480f);
        shapeRenderer.end();

        // Button background and border
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        shapeRenderer.setColor(0.2f, 0.6f, 0.2f, 1f);
        shapeRenderer.rect(restartButtonGameOver.x, restartButtonGameOver.y,
            restartButtonGameOver.width, restartButtonGameOver.height);
        shapeRenderer.end();

        shapeRenderer.begin(ShapeRenderer.ShapeType.Line);
        shapeRenderer.setColor(1f, 1f, 1f, 1f);
        shapeRenderer.rect(restartButtonGameOver.x, restartButtonGameOver.y, restartButtonGameOver.width, restartButtonGameOver.height);
        shapeRenderer.end();

        batch.begin();

        // Draw centered title
        String message = gameScreen.getGameOverMessage();
        if (message == null) message = "GAME OVER";
        layout.setText(titleFont, message);
        titleFont.draw(batch, message, 400f - layout.width / 2f, 300f);

        // Final time (only for modes that have time limits)
        GameMode currentMode = gameScreen.getCurrentGameMode();
        if (currentMode == GameMode.VERSUS) {
            int minutes = (int) (gameScreen.getGameTimer() / 60f);
            int seconds = (int) (gameScreen.getGameTimer() % 60f);
            String timeText = String.format("Match Time: %02d:%02d", minutes, seconds);
            layout.setText(bodyFont, timeText);
            bodyFont.draw(batch, timeText, 400f - layout.width / 2f, 350f);
        }

        // Final score
        String scoreText = "Final Score: " + getCurrentScore();
        layout.setText(bodyFont, scoreText);
        bodyFont.draw(batch, scoreText, 400f - layout.width / 2f, 320f);

        // Button text centered inside restart rectangle
        String btn = "PLAY AGAIN";
        layout.setText(bodyFont, btn);
        bodyFont.draw(batch, btn,
            restartButtonGameOver.x + (restartButtonGameOver.width / 2f) - (layout.width / 2f),
            restartButtonGameOver.y + (restartButtonGameOver.height / 2f) + (layout.height / 2f));

        batch.end();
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
        shapeRenderer.rect(0f, 0f, 800f, 480f);

        // Panel
        shapeRenderer.setColor(0.3f, 0.3f, 0.4f, 1f);
        shapeRenderer.rect(settingsPanel.x, settingsPanel.y, settingsPanel.width, settingsPanel.height);

        // Close button
        shapeRenderer.setColor(0.8f, 0.2f, 0.2f, 1f);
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
        shapeRenderer.setColor(0.2f, 0.6f, 0.2f, 1f);
        shapeRenderer.rect(restartButtonSettings.x, restartButtonSettings.y, restartButtonSettings.width, restartButtonSettings.height);

        shapeRenderer.setColor(0.8f, 0.2f, 0.2f, 1f);
        shapeRenderer.rect(quitButton.x, quitButton.y, quitButton.width, quitButton.height);
        shapeRenderer.end();

        // Draw borders for buttons
        shapeRenderer.begin(ShapeRenderer.ShapeType.Line);
        shapeRenderer.setColor(1f, 1f, 1f, 1f);
        shapeRenderer.rect(restartButtonSettings.x, restartButtonSettings.y, restartButtonSettings.width, restartButtonSettings.height);
        shapeRenderer.rect(quitButton.x, quitButton.y, quitButton.width, quitButton.height);
        shapeRenderer.end();

        batch.begin();

        // Title
        titleFont.draw(batch, "SETTINGS", 320f, 360f);

        // Labels
        bodyFont.draw(batch, "Music Volume", 250f, 270f);
        bodyFont.draw(batch, "Sound Effects", 250f, 220f);

        // Percentages
        bodyFont.draw(batch, String.format("%.0f%%", musicVolume * 100f), 460f, 270f);
        bodyFont.draw(batch, String.format("%.0f%%", sfxVolume * 100f), 460f, 220f);

        // Buttons labels
        bodyFont.draw(batch, "RESTART", restartButtonSettings.x + 20f, restartButtonSettings.y + 25f);
        bodyFont.draw(batch, "QUIT", quitButton.x + 35f, quitButton.y + 25f);

        // Close X
        bodyFont.draw(batch, "X", closeSettingsButton.x + 15f, closeSettingsButton.y + 27f);

        batch.end();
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

        // Weapon switch button outline (SWITCH)
        shapeRenderer.setColor(1f, 1f, 1f, 0.3f);
        shapeRenderer.circle(input.getSwitchButtonPos().x, input.getSwitchButtonPos().y, input.getSwitchButtonRadius());
        shapeRenderer.circle(input.getSwitchButtonPos().x, input.getSwitchButtonPos().y, input.getSwitchButtonRadius() - 10f);

        // Kamehameha button outline (KAME) - glow when ready
        if (gameScreen.isSpecialReady()) {
            shapeRenderer.setColor(1f, 1f, 1f, 0.5f);
            shapeRenderer.circle(input.getKamehamehaButtonPos().x, input.getKamehamehaButtonPos().y, input.getKamehamehaButtonRadius() + 5f);
        }

        shapeRenderer.setColor(1f, 1f, 1f, gameScreen.getSpecialCooldown() > 0f ? 0.15f : 0.3f);
        shapeRenderer.circle(input.getKamehamehaButtonPos().x, input.getKamehamehaButtonPos().y, input.getKamehamehaButtonRadius());
        shapeRenderer.circle(input.getKamehamehaButtonPos().x, input.getKamehamehaButtonPos().y, input.getKamehamehaButtonRadius() - 10f);

        shapeRenderer.end();

        // Draw Kamehameha charge indicator arc (semi-transparent outline)
        StickPlayer player1 = gameScreen.getPlayer1();
        if (player1 instanceof EnhancedStickPlayer) {
            EnhancedStickPlayer enhancedPlayer = (EnhancedStickPlayer) player1;
            if (enhancedPlayer.isChargingKamehameha()) {
                shapeRenderer.begin(ShapeRenderer.ShapeType.Line);
                shapeRenderer.setColor(1f, 1f, 1f, 0.4f);
                float chargeAngle = 360f * enhancedPlayer.getKamehamehaChargeProgress();
                shapeRenderer.arc(input.getKamehamehaButtonPos().x, input.getKamehamehaButtonPos().y,
                    input.getKamehamehaButtonRadius() - 5f, 90f, chargeAngle);
                shapeRenderer.end();
            }
        }

        // Draw button labels (text)
        batch.begin();

        // Attack button label (HIT)
        bodyFont.setColor(1f, 1f, 1f, 0.5f);
        bodyFont.draw(batch, "HIT", input.getAttackButtonPos().x - 15f, input.getAttackButtonPos().y + 8f);

        // Switch button label (SWITCH)
        bodyFont.setColor(1f, 1f, 1f, 0.5f);
        bodyFont.draw(batch, "SWITCH", input.getSwitchButtonPos().x - 25f, input.getSwitchButtonPos().y + 8f);

        // Kamehameha button label (KAME)
        bodyFont.setColor(1f, 1f, 1f, gameScreen.getSpecialCooldown() > 0f ? 0.3f : 0.6f);
        bodyFont.draw(batch, "KAME", input.getKamehamehaButtonPos().x - 20f, input.getKamehamehaButtonPos().y + 8f);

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
    public Rectangle getRestartButtonGameOver() { return restartButtonGameOver; }

    // Dispose fonts
    public void dispose() {
        try { bodyFont.dispose(); } catch (Throwable ignored) {}
        try { titleFont.dispose(); } catch (Throwable ignored) {}
    }
}
