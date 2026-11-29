package com.example.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Complete GameScreen with multiple game modes + TRAINING MODE
 */
public class GameScreen implements Screen {
    private final Main game;
    private final OrthographicCamera camera;
    private final ShapeRenderer shapeRenderer;
    private final SpriteBatch batch;
    private final SoundManager soundManager;
    private final InputManager inputManager;
    private final UIManager uiManager;
    private final RoundAnnouncement roundAnnouncement = new RoundAnnouncement();

    // Game objects
    private EnhancedStickPlayer player1;
    private EnhancedStickPlayer player2;
    private TrainingDummy trainingDummy;
    private Texture groundTexture;
    private final ArenaBackgroundManager arenaBackgrounds = new ArenaBackgroundManager();
    // NEW: Screen shake effect
    private ScreenShake screenShake;
    // Game modes
    private GameMode currentGameMode = GameMode.VERSUS;
    private ArcadeMode arcadeMode;
    private SurvivalMode survivalMode;

    // Power-up system
    private List<PowerUp> powerUps = new ArrayList<>();
    private float powerUpSpawnTimer = 0f;
    private static final float POWER_UP_SPAWN_TIME = 15f;

    // Game state
    private boolean gameOver = false;
    private String gameOverMessage = "";
    private float gameTimer = 0f;
    private static final float GAME_TIME_LIMIT = 180f;

    // Settings state
    private boolean showSettings = false;
    private boolean showHomeConfirmation;
    private boolean showArenaPreview;
    private boolean disposed = false;
    private boolean showModeSelection = true;
    private boolean adjustingMusic = false;
    private boolean adjustingSfx = false;
    private float musicVolume = 1.0f;
    private float sfxVolume = 0.47f;

    // Special move
    private float specialCooldown = 0f;
    private float specialCharge = 0f;

    // Fixed timestep fields
    private static final float TIME_STEP = 1f / 60f;
    private float accumulator = 0f;

    // Reusable temps
    private final Vector2 tmpVec = new Vector2();
    private final Vector3 touchPosition = new Vector3();

    // Mode selection buttons - TRAINING BUTTON instead of ONLINE
    private final com.badlogic.gdx.math.Rectangle versusButton = new com.badlogic.gdx.math.Rectangle(250, 300, 300, 60);
    private final com.badlogic.gdx.math.Rectangle arcadeButton = new com.badlogic.gdx.math.Rectangle(250, 220, 300, 60);
    private final com.badlogic.gdx.math.Rectangle survivalButton = new com.badlogic.gdx.math.Rectangle(250, 140, 300, 60);
    private final com.badlogic.gdx.math.Rectangle trainingButton = new com.badlogic.gdx.math.Rectangle(250, 60, 300, 60); // TRAINING BUTTON
    private final com.badlogic.gdx.math.Rectangle offlineVersusButton = new com.badlogic.gdx.math.Rectangle();
    private final com.badlogic.gdx.math.Rectangle onlineButton = new com.badlogic.gdx.math.Rectangle();
    private final com.badlogic.gdx.math.Rectangle onlineQuickButton = new com.badlogic.gdx.math.Rectangle();
    private final com.badlogic.gdx.math.Rectangle onlineCreateButton = new com.badlogic.gdx.math.Rectangle();
    private final com.badlogic.gdx.math.Rectangle onlineJoinButton = new com.badlogic.gdx.math.Rectangle();
    private final com.badlogic.gdx.math.Rectangle onlineServerButton = new com.badlogic.gdx.math.Rectangle();
    private final com.badlogic.gdx.math.Rectangle onlineProfileButton = new com.badlogic.gdx.math.Rectangle();
    private final com.badlogic.gdx.math.Rectangle onlineBackButton = new com.badlogic.gdx.math.Rectangle();
    private final com.badlogic.gdx.math.Rectangle arenaPreviousButton = new com.badlogic.gdx.math.Rectangle();
    private final com.badlogic.gdx.math.Rectangle arenaNextButton = new com.badlogic.gdx.math.Rectangle();
    private final com.badlogic.gdx.math.Rectangle arenaPreviewCloseButton = new com.badlogic.gdx.math.Rectangle();
    private boolean showOnlineLobby;
    private boolean onlineMatchActive;
    private volatile String onlineStatus = "Set a server URL to play online";
    private volatile JsonValue latestOnlineState;
    private volatile String localOnlinePlayerId = "";
    private String pendingOnlineWeapon;
    private int lastAnnouncedOnlineRound;
    private int lastLocalOnlineHealth = 200, lastRemoteOnlineHealth = 200;
    private boolean lastLocalOnlineAttack, lastRemoteOnlineAttack, lastLocalOnlineGrounded = true;
    private String lastOnlinePhase = "";
    private String onlineServerUrl = "";
    private volatile String gamerTag = "";
    private volatile String gamerTagFeedback = "";
    private volatile boolean awaitingFirstGamerTag;
    private OnlineMultiplayerClient onlineClient;

    public GameScreen(Main game) {
        this.game = game;
        this.batch = game.batch;

        camera = new OrthographicCamera();
        camera.setToOrtho(false, 800, 480);
        // NEW: Initialize screen shake
        screenShake = new ScreenShake(camera);

        // NEW: Set screen shake reference in StickPlayer
        StickPlayer.setScreenShake(screenShake);
        shapeRenderer = new ShapeRenderer();
        ParticleEffect.init(shapeRenderer);
        soundManager = new SoundManager();
        inputManager = new InputManager(this);
        uiManager = new UIManager(this);
        if (Gdx.app != null) {
            com.badlogic.gdx.Preferences onlinePreferences = Gdx.app.getPreferences("ShadowStickOnline");
            gamerTag = GamerTag.normalize(onlinePreferences.getString("gamerTag", ""));
            if (!onlinePreferences.getBoolean("serverUrlInitialized", false)) {
                onlineServerUrl = OnlineMultiplayerClient.DEFAULT_SERVER_URL;
                onlinePreferences.putString("serverUrl", onlineServerUrl);
                onlinePreferences.putBoolean("serverUrlInitialized", true);
                onlinePreferences.flush();
            } else {
                onlineServerUrl = onlinePreferences.getString("serverUrl", OnlineMultiplayerClient.DEFAULT_SERVER_URL);
                if (onlineServerUrl.trim().isEmpty()) {
                    onlineServerUrl = OnlineMultiplayerClient.DEFAULT_SERVER_URL;
                    onlinePreferences.putString("serverUrl", onlineServerUrl).flush();
                }
            }
        } else {
            onlineServerUrl = OnlineMultiplayerClient.DEFAULT_SERVER_URL;
        }
        inputManager.updateLayout(camera.viewportWidth, camera.viewportHeight);

        soundManager.setMusicVolume(musicVolume);
        soundManager.setSoundVolume(sfxVolume);
        loadTextures();
        arenaBackgrounds.selectRandom();
        initializePlayers();
        setupInput();

        soundManager.startBackgroundMusic();
    }

    private void loadTextures() {
        try {
            if (Gdx.files.internal("backgrounds/ground.png").exists()) {
                groundTexture = new Texture(Gdx.files.internal("backgrounds/ground.png"));
            } else {
                groundTexture = createColorTexture(0.3f, 0.6f, 0.2f);
                Gdx.app.log("GameScreen", "ground.png not found, using colored fallback");
            }
        } catch (Exception e) {
            Gdx.app.error("GameScreen", "Error loading textures: " + e.getMessage());
            groundTexture = createColorTexture(0.3f, 0.6f, 0.2f);
        }
    }

    private Texture createColorTexture(float r, float g, float b) {
        Pixmap pixmap = new Pixmap(64, 64, Pixmap.Format.RGBA8888);
        pixmap.setColor(r, g, b, 1f);
        pixmap.fill();
        Texture texture = new Texture(pixmap);
        pixmap.dispose();
        return texture;
    }

    private void setupInput() {
        Gdx.input.setInputProcessor(inputManager);
    }

    @Override
    public void render(float rawDelta) {
        float delta = Math.min(rawDelta, 0.25f);
        ParticleEffect.update(delta);
        updateOnlineSnapshot(delta);
        if (roundAnnouncement.isActive()) {
            roundAnnouncement.update(delta);
            accumulator = 0f;
        } else {
        accumulator += delta;
        while (accumulator >= TIME_STEP) {
            if (!gameOver && !showSettings && !showArenaPreview && !showHomeConfirmation && !showModeSelection) {
                fixedUpdate(TIME_STEP);
            }
            accumulator -= TIME_STEP;
        }
        }
        // NEW: Update screen shake
        screenShake.update(delta);
        // Render
        Gdx.gl.glClearColor(0.1f, 0.1f, 0.2f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        camera.update();
        batch.setProjectionMatrix(camera.combined);
        shapeRenderer.setProjectionMatrix(camera.combined);

        drawBackground();

        if (!showModeSelection && !gameOver) {
            drawShadows();

            // Draw power-ups first (in background)
            shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
            for (PowerUp powerUp : powerUps) powerUp.render(shapeRenderer);
            shapeRenderer.end();

            // Draw players and enemies
            shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);

            // Draw AI opponents based on game mode
            if (currentGameMode == GameMode.ARCADE && arcadeMode != null) {
                EnhancedStickPlayer arcadeOpponent = arcadeMode.getCurrentOpponent();
                if (arcadeOpponent != null) {
                    arcadeOpponent.render(shapeRenderer);
                }
            } else if (currentGameMode == GameMode.SURVIVAL && survivalMode != null) {
                for (EnhancedStickPlayer enemy : survivalMode.getActiveEnemies()) {
                    enemy.render(shapeRenderer);
                }
            } else if (currentGameMode == GameMode.TRAINING && trainingDummy != null) {
                trainingDummy.render(shapeRenderer);
            } else if ((currentGameMode == GameMode.VERSUS || currentGameMode == GameMode.ONLINE) && player2 != null) {
                // Versus mode
                player2.render(shapeRenderer);
            }

            if (player1 != null) player1.render(shapeRenderer);
            shapeRenderer.end();
        } else if (showModeSelection && !gameOver) {
            // Present the current fighters behind the mode cards while the arena idles.
            if (player1 != null) {
                player1.getPosition().set(112f, 100f);
                player1.velocity.setZero();
                player1.facingRight = true;
                player1.updatePosePreview(delta);
            }
            if (player2 != null) {
                player2.getPosition().set(camera.viewportWidth - 112f, 100f);
                player2.velocity.setZero();
                player2.facingRight = false;
                player2.updatePosePreview(delta);
            }
            shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
            if (player2 != null) player2.render(shapeRenderer);
            if (player1 != null) player1.render(shapeRenderer);
            shapeRenderer.end();
        } else if (gameOver) {
            shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
            if (currentGameMode == GameMode.ARCADE && arcadeMode != null && arcadeMode.getCurrentOpponent() != null)
                arcadeMode.getCurrentOpponent().render(shapeRenderer);
            else if (currentGameMode == GameMode.SURVIVAL && survivalMode != null)
                for (EnhancedStickPlayer enemy : survivalMode.getActiveEnemies()) enemy.render(shapeRenderer);
            else if ((currentGameMode == GameMode.VERSUS || currentGameMode == GameMode.ONLINE) && player2 != null) player2.render(shapeRenderer);
            if (player1 != null) player1.render(shapeRenderer);
            shapeRenderer.end();
        }

        if (!showModeSelection && !gameOver) {
            shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
            ParticleEffect.render();
            shapeRenderer.end();
        }

        if (!gameOver && !showSettings && !showModeSelection && (!onlineMatchActive || latestOnlineState == null ||
            "RUNNING".equals(latestOnlineState.getString("phase", "")))) {
            uiManager.drawVirtualControls();
        }

        drawUI();
        // NEW: Render damage numbers on top of everything
        batch.begin();
        StickPlayer.renderDamageNumbers(batch, uiManager.getBodyFont());
        batch.end();
        if (showSettings) {
            uiManager.drawSettingsMenu();
        }
        if (roundAnnouncement.isActive() && (!onlineMatchActive || latestOnlineState == null ||
            "RUNNING".equals(latestOnlineState.getString("phase", "")))) uiManager.drawRoundAnnouncement(roundAnnouncement);
        if (onlineMatchActive && latestOnlineState != null && "COUNTDOWN".equals(latestOnlineState.getString("phase", "")))
            uiManager.drawOnlineCountdown(latestOnlineState.getInt("round", 1), latestOnlineState.getLong("countdownMs", 0));
        else if (onlineMatchActive && latestOnlineState != null && "ROUND_OVER".equals(latestOnlineState.getString("phase", "")))
            uiManager.drawOnlineRoundResult(getOnlineRoundNumber(), getOnlineLocalRoundWins(), getOnlineOpponentRoundWins(),
                latestOnlineState.getString("roundWinner", ""), localOnlinePlayerId, latestOnlineState.getLong("transitionMs", 0));

        if (showModeSelection && !showSettings) {
            drawModeSelectionMenu(); // UPDATED TO INCLUDE TRAINING BUTTON
            if (showOnlineLobby) drawOnlineLobby();
        }
        if (showArenaPreview) drawArenaPreview();
        if (showHomeConfirmation) uiManager.drawHomeConfirmation();
    }

    private void drawUI() {
        if (showArenaPreview || showHomeConfirmation) return;
        if (gameOver && player1 != null) {
            uiManager.drawGameOverUI();
        } else if (!showSettings && !showModeSelection) {
            // UIManager owns the complete HUD for every mode.
            uiManager.drawInGameUI();
        }
    }

    private void drawArcadeUI() {
        if (arcadeMode == null) return;
        batch.begin();
        float top = camera.viewportHeight;
        uiManager.getBodyFont().draw(batch, "ARCADE: " + arcadeMode.getCurrentOpponentNumber() + "/" + arcadeMode.getTotalOpponents(), 20, top - 10);
        uiManager.getBodyFont().draw(batch, "SCORE: " + arcadeMode.getScore(), 20, top - 30);
        if (arcadeMode.isBossRound()) {
            uiManager.getBodyFont().setColor(1f, 0.5f, 0f, 1f);
            uiManager.getBodyFont().draw(batch, "BOSS FIGHT!", camera.viewportWidth / 2f - 50f, top - 10);
            uiManager.getBodyFont().setColor(1f, 1f, 1f, 1f);
        }
        batch.end();
    }

    private void drawTrainingUI() {
        if (trainingDummy == null) return;
        batch.begin();
        float top = camera.viewportHeight;
        uiManager.getBodyFont().draw(batch, "TRAINING MODE", 20, top - 10);
        uiManager.getBodyFont().draw(batch, "HITS: " + trainingDummy.getHitCounter(), 20, top - 30);
        uiManager.getBodyFont().draw(batch, "TOTAL DMG: " + (int)trainingDummy.getTotalDamageTaken(), 20, top - 50);
        uiManager.getBodyFont().draw(batch, "DPS: " + String.format("%.1f", trainingDummy.getDPS()), 20, top - 70);

        // Tips for training mode
        uiManager.getBodyFont().setColor(0.8f, 0.8f, 0.8f, 1f);
        uiManager.getBodyFont().draw(batch, "Tips:", 20, top - 110);
        uiManager.getBodyFont().draw(batch, "- Practice combos to increase damage", 20, top - 130);
        uiManager.getBodyFont().draw(batch, "- Use Kamehameha for big hits", 20, top - 150);
        uiManager.getBodyFont().draw(batch, "- Switch weapons to try different attacks", 20, top - 170);
        uiManager.getBodyFont().setColor(1f, 1f, 1f, 1f);
        batch.end();
    }

    private void drawShadows() {
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        if (player1 != null) drawShadowForPlayer(player1);

        if (currentGameMode == GameMode.VERSUS || currentGameMode == GameMode.ONLINE) {
            if (player2 != null) drawShadowForPlayer(player2);
        } else if (currentGameMode == GameMode.ARCADE && arcadeMode != null) {
            EnhancedStickPlayer opponent = arcadeMode.getCurrentOpponent();
            if (opponent != null) {
                drawShadowForPlayer(opponent);
            }
        } else if (currentGameMode == GameMode.SURVIVAL && survivalMode != null) {
            for (EnhancedStickPlayer enemy : survivalMode.getActiveEnemies()) {
                drawShadowForPlayer(enemy);
            }
        } else if (currentGameMode == GameMode.TRAINING && trainingDummy != null) {
            drawShadowForPlayer(trainingDummy);
        }

        shapeRenderer.end();
    }

    private void drawShadowForPlayer(StickPlayer player) {
        shapeRenderer.setColor(0f, 0f, 0f, 0.35f);
        Vector2 pos = player.getPosition();

        float shadowWidth = 28f;
        float shadowHeight = 8f;
        float shadowY = 82f;

        if (player.isAttacking()) {
            shadowWidth = 34f;
            shadowHeight = 6f;
        } else if (player.isJumping()) {
            shadowWidth = 20f;
            shadowHeight = 5f;
        }

        float shadowX = pos.x - shadowWidth / 2f;
        shapeRenderer.ellipse(shadowX, shadowY, shadowWidth, shadowHeight);

        shapeRenderer.setColor(0f, 0f, 0f, 0.2f);
        shapeRenderer.ellipse(shadowX + 2f, shadowY - 1f, shadowWidth - 4f, shadowHeight - 2f);
    }


    private void drawBackground() {
        batch.begin();
        if (showModeSelection) batch.setColor(0.36f, 0.44f, 0.56f, 1f);
        else if (gameOver) batch.setColor(0.42f, 0.48f, 0.58f, 1f);
        Texture arena = arenaBackgrounds.updateAndGet();
        if (arena != null) {
            batch.draw(arena, 0f, 0f, camera.viewportWidth, camera.viewportHeight);
        }
        if (groundTexture != null) {
            for (int i = 0; i < camera.viewportWidth; i += 64) {
                batch.draw(groundTexture, i, 80, 64, 20);
            }
        }
        batch.setColor(1f, 1f, 1f, 1f);
        batch.end();

        if (!showModeSelection) {
            shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
            shapeRenderer.setColor(0.2f, 0.4f, 0.1f, 1f);
            shapeRenderer.rect(0f, 80f, camera.viewportWidth, 5f);
            shapeRenderer.end();
        }
    }

    // Power-up system
    private void spawnPowerUp() {
        float x = 100f + (float)Math.random() * 600f;
        float y = 120f;

        PowerUp.Type[] types = PowerUp.Type.values();
        PowerUp.Type randomType = types[(int)(Math.random() * types.length)];

        powerUps.add(new PowerUp(x, y, randomType));
    }

    // Weapon and Kamehameha methods
    public void switchWeapon() {
        player1.switchWeapon();
        if (onlineMatchActive && onlineClient != null && player1.getCurrentWeapon() != null) {
            pendingOnlineWeapon = player1.getCurrentWeapon().getWeaponName();
        }
        uiManager.notifyWeaponSwitched();
        soundManager.playSpecial();
    }

    public void startKamehamehaCharge() {
        if (player1.isGrounded() && isSpecialReady()) {
            player1.startKamehamehaCharge();
            specialCharge = 0f;
        }
    }

    public void releaseKamehameha() {
        player1.releaseKamehameha();
        if (player1.isThrowingKamehameha()) {
            soundManager.playSpecial();
            specialCharge = 0f;
            specialCooldown = 10f;
        } else {
            inputManager.clearActiveTouches();
        }
    }

    public void cancelKamehamehaCharge() {
        if (player1.isChargingKamehameha()) player1.releaseKamehameha();
    }

    private void fixedUpdate(float dt) {
        if (player1 == null || dt <= 0f) return;
        if (currentGameMode == GameMode.ONLINE) { sendOnlineInput(); return; }
        gameTimer += dt;
        // NEW: Update damage numbers
        StickPlayer.updateDamageNumbers(dt);
        // Emergency state reset
        player1.clearStuckStates();

        player1.update(dt, getCurrentOpponent());

        // Update based on game mode
        switch (currentGameMode) {
            case VERSUS:
                updateVersusMode(dt);
                break;
            case ARCADE:
                updateArcadeMode(dt);
                break;
            case SURVIVAL:
                updateSurvivalMode(dt);
                break;
            case TRAINING:
                updateTrainingMode(dt);
                break;
        }

        updateSpecialMove(dt);
        updatePowerUps(dt);
        handleInput();
        checkGameOver();
    }

    private void updateVersusMode(float dt) {
        if (player2 == null) return;
        player2.clearStuckStates();
        player2.update(dt, player1);
    }

    private void updateArcadeMode(float dt) {
        if (arcadeMode != null) {
            int previousRound = arcadeMode.getRound();
            EnhancedStickPlayer opponent = arcadeMode.getCurrentOpponent();
            if (opponent != null) {
                opponent.clearStuckStates();
                opponent.update(dt, player1);

                // Check if opponent defeated
                if (opponent.getHealth() <= 0) {
                    arcadeMode.advanceToNextOpponent();
                    if (arcadeMode.isArcadeComplete()) {
                        gameOver = true;
                        gameOverMessage = "ARCADE COMPLETE! Score: " + arcadeMode.getScore();
                        soundManager.playGameOver();
                    } else {
                        player1.getPosition().set(200f, 100f);
                        player1.takeDamage(-50);
                        if (arcadeMode.getRound() != previousRound) beginRoundAnnouncement(arcadeMode.getRound());
                    if (arcadeMode.getRound() != previousRound) arenaBackgrounds.selectRandom();
                    }
                }
            }
            if (arcadeMode.isArcadeComplete() && !gameOver) {
                gameOver = true;
                gameOverMessage = "ARCADE COMPLETE! Score: " + arcadeMode.getScore();
                soundManager.playGameOver();
            }
        }
    }

    private void updateTrainingMode(float dt) {
        if (trainingDummy != null) {
            trainingDummy.update(dt, player1);
            // Reset dummy health if it gets too low
            if (trainingDummy.getHealth() <= 0) {
                trainingDummy.resetDummy();
            }
        }
    }

    private void drawSurvivalUI() {
        if (survivalMode == null) return;
        batch.begin();
        float top = camera.viewportHeight;

        SurvivalMode survival = survivalMode;
        if (survival != null) {
            // Wave info with boss indicator
            if (survival.isBossWave()) {
                uiManager.getBodyFont().setColor(1f, 0.5f, 0f, 1f);
                uiManager.getBodyFont().draw(batch, "BOSS WAVE: " + survival.getCurrentWave(), 20, top - 10);
                uiManager.getBodyFont().setColor(1f, 1f, 1f, 1f);
            } else {
                uiManager.getBodyFont().draw(batch, "WAVE: " + survival.getCurrentWave(), 20, top - 10);
            }

            uiManager.getBodyFont().draw(batch, "SCORE: " + survival.getScore(), 20, top - 30);
            uiManager.getBodyFont().draw(batch, "KILLS: " + survival.getEnemiesDefeated(), 20, top - 50);
            uiManager.getBodyFont().draw(batch, "ENEMIES: " + survival.getEnemiesRemaining(), 20, top - 70);

            // Difficulty indicator
            uiManager.getBodyFont().draw(batch,
                "DIFFICULTY: " + String.format("%.1f", survival.getDifficultyMultiplier()) + "x",
                20, top - 90);

            if (survival.isBetweenWaves()) {
                uiManager.getBodyFont().setColor(0f, 1f, 0f, 1f);
                uiManager.getBodyFont().draw(batch,
                    "NEXT WAVE: " + String.format("%.1f", survival.getWaveTimer()),
                    camera.viewportWidth / 2f - 50f, top - 10);
                uiManager.getBodyFont().setColor(1f, 1f, 1f, 1f);
            }
        }

        batch.end();
    }

    private void updateSurvivalMode(float dt) {
        if (survivalMode != null) {
            boolean wasBetweenWaves = survivalMode.isBetweenWaves();
            survivalMode.update(dt, powerUps, player1.getPosition());
            if (wasBetweenWaves && !survivalMode.isBetweenWaves()) {
                beginRoundAnnouncement(survivalMode.getCurrentWave());
                return;
            }

            // Update all active enemies
            for (EnhancedStickPlayer enemy : survivalMode.getActiveEnemies()) {
                enemy.clearStuckStates();
                enemy.update(dt, player1);

                // Check if enemy defeated
                if (enemy.getHealth() <= 0) {
                    survivalMode.registerEnemyDefeat();
                }
            }
            survivalMode.removeDefeatedEnemies();
            survivalMode.onEnemiesUpdated();
        }
    }

    private StickPlayer getCurrentOpponent() {
        switch (currentGameMode) {
            case VERSUS:
                return player2;
            case ARCADE:
                return arcadeMode != null ? arcadeMode.getCurrentOpponent() : player2;
            case SURVIVAL:
                if (survivalMode != null && !survivalMode.getActiveEnemies().isEmpty()) {
                    return survivalMode.getActiveEnemies().get(0);
                }
                return null;
            case TRAINING:
                return trainingDummy;
            default:
                return player2;
        }
    }

    private void updateSpecialMove(float dt) {
        if (specialCooldown > 0f) {
            specialCooldown -= dt;
            if (specialCooldown <= 0f) specialCooldown = 0f;
        }

        // The player can auto-release after a full charge, so consume readiness
        // here as well as in the touch-release handler.
        if (player1.isThrowingKamehameha() && specialCooldown <= 0f) {
            specialCharge = 0f;
            specialCooldown = 10f;
        } else if (player1.isChargingKamehameha()) {
            specialCharge = Math.min(100f, player1.getKamehamehaChargeProgress() * 100f);
        } else if (specialCooldown <= 0f && specialCharge < 100f && !player1.isThrowingKamehameha()) {
            specialCharge += dt * 20f;
            if (specialCharge > 100f) specialCharge = 100f;
        }
    }

    private void updatePowerUps(float dt) {
        // Power-up spawning (only in versus and survival)
        if (currentGameMode != GameMode.ARCADE && currentGameMode != GameMode.TRAINING) {
            powerUpSpawnTimer += dt;
            if (powerUpSpawnTimer >= POWER_UP_SPAWN_TIME && activePowerUpCount() < 3) {
                spawnPowerUp();
                powerUpSpawnTimer = 0f;
            }
        }

        // Update power-ups
        for (PowerUp powerUp : powerUps) {
            powerUp.update(dt);
            if (powerUp.checkCollision(player1)) soundManager.playSpecial();
            if ((currentGameMode == GameMode.VERSUS || currentGameMode == GameMode.ONLINE) && powerUp.checkCollision(player2)) soundManager.playSpecial();
        }

        // Remove inactive power-ups.
        Iterator<PowerUp> powerUpIterator = powerUps.iterator();
        while (powerUpIterator.hasNext()) {
            PowerUp powerUp = powerUpIterator.next();
            if (!powerUp.isActive()) {
                powerUpIterator.remove();
            }
        }
    }

    private int activePowerUpCount() {
        int active = 0;
        for (PowerUp powerUp : powerUps) if (powerUp.isActive()) active++;
        return active;
    }

    private void handleInput() {
        InputManager input = inputManager;

        if (input.isJoystickActive()) {
            tmpVec.set(input.getJoystickPos()).sub(input.getDpadCenter());
            float distance = tmpVec.len();

            if (distance > 15f) {
                tmpVec.nor();

                player1.move(tmpVec.x * 300f, 0f);

                float attackAngle = tmpVec.y * 30f;
                player1.setAttackAngle(attackAngle);

                if (input.isAttackPressed()) {
                    player1.directionalAttack(attackAngle);
                    soundManager.playAttack();
                    registerLegacyWeaponComboHit();

                    input.setAttackPressed(false);
                }

                if (input.isKamehamehaPressed() && specialCooldown <= 0f && specialCharge >= 100f) {
                    input.setKamehamehaPressed(false);
                }

                if (tmpVec.y > 0.7f) player1.highJump();
                else if (tmpVec.y < -0.7f && player1.isGrounded()) player1.crouch();
                else if (tmpVec.x < -0.8f && Math.abs(tmpVec.y) > 0.3f) player1.backFlip();
                else if (tmpVec.x > 0.8f && Math.abs(tmpVec.y) > 0.3f) player1.frontFlip();
            }
        } else {
            player1.move(0f, 0f);
            player1.stopCrouch();
            player1.setAttackAngle(0f);
        }

        if (input.isAttackPressed() && !input.isJoystickActive()) {
            player1.attack();
            soundManager.playAttack();
            registerLegacyWeaponComboHit();

            input.setAttackPressed(false);
        }

        if (input.isKamehamehaPressed() && !input.isJoystickActive() &&
            specialCooldown <= 0f && specialCharge >= 100f) {
            input.setKamehamehaPressed(false);
        }

        // Update AI based on game mode
        switch (currentGameMode) {
            case VERSUS:
                updateVersusAI();
                break;
            case ARCADE:
                if (arcadeMode != null && arcadeMode.getCurrentOpponent() != null) updateArcadeAI();
                break;
            case SURVIVAL:
                if (survivalMode != null && !survivalMode.getActiveEnemies().isEmpty()) updateSurvivalAI();
                break;
            case TRAINING:
                // No AI updates for training dummy - it's passive
                break;
        }
    }

    private void sendOnlineInput() {
        if (onlineClient == null || !onlineMatchActive) return;
        if (latestOnlineState != null && !"RUNNING".equals(latestOnlineState.getString("phase", ""))) {
            inputManager.consumeOnlineAttack();
            return;
        }
        InputManager input = inputManager;
        float moveX = 0f, moveY = 0f;
        if (input.isJoystickActive()) {
            tmpVec.set(input.getJoystickPos()).sub(input.getDpadCenter());
            if (tmpVec.len() > 15f) { tmpVec.nor(); moveX = tmpVec.x; moveY = tmpVec.y; }
        }
        String jumpStyle = "NORMAL";
        boolean jump = moveY > 0.7f;
        if (jump) jumpStyle = "HIGH";
        else if (Math.abs(moveY) > 0.3f && moveX < -0.8f) { jump = true; jumpStyle = "BACK_FLIP"; }
        else if (Math.abs(moveY) > 0.3f && moveX > 0.8f) { jump = true; jumpStyle = "FRONT_FLIP"; }
        boolean attack = input.consumeOnlineAttack();
        onlineClient.sendInput(moveX, jump, jumpStyle, attack,
            input.isSpecialPressed() || moveY < -0.7f, input.isKamehamehaPressed(),
            input.isTankPressed(), moveY * 30f,
            pendingOnlineWeapon != null ? pendingOnlineWeapon : player1.getCurrentWeapon().getWeaponName());
    }

    private void updateOnlineSnapshot(float delta) {
        if (onlineClient == null) return;
        JsonValue state = latestOnlineState = onlineClient.getLatestState();
        if (state == null) return;
        String phase = state.getString("phase", "");
        int serverRound = state.getInt("round", 1);
        int serverArena = state.getInt("arenaId", -1);
        if (serverArena >= 0 && serverArena < ArenaBackgroundManager.ARENA_COUNT) arenaBackgrounds.select(serverArena);
        if ("COUNTDOWN".equals(phase) && serverRound != lastAnnouncedOnlineRound) {
            lastAnnouncedOnlineRound = serverRound;
            roundAnnouncement.start(serverRound);
            soundManager.playRoundAnnouncement(serverRound);
        }
        if ("RUNNING".equals(phase) && "COUNTDOWN".equals(lastOnlinePhase))
            roundAnnouncement.start(serverRound);
        lastOnlinePhase = phase;
        if (("COUNTDOWN".equals(phase) || "RUNNING".equals(phase)) && !onlineMatchActive) {
            currentGameMode = GameMode.ONLINE;
            showModeSelection = false;
            showOnlineLobby = false;
            onlineMatchActive = true;
            pendingOnlineWeapon = null;
            lastAnnouncedOnlineRound = serverRound;
            lastOnlinePhase = phase;
            lastLocalOnlineHealth = lastRemoteOnlineHealth = 200;
            lastLocalOnlineAttack = lastRemoteOnlineAttack = false;
            lastLocalOnlineGrounded = true;
            gameOver = false;
            arcadeMode = null;
            survivalMode = null;
            resetGame();
            latestOnlineState = state;
        }
        if (!onlineMatchActive || player1 == null || player2 == null) return;
        JsonValue players = state.get("players");
        if (players != null && players.isArray() && players.size >= 2) {
            JsonValue local = OnlinePlayerSlots.local(players, localOnlinePlayerId);
            JsonValue remote = OnlinePlayerSlots.opponent(players, localOnlinePlayerId);
            if (local != null && remote != null) {
                // Keep player1 as the local-control avatar; appearance follows stable server slots.
                player1.setOnlineSlotAppearance(local.getInt("slot", -1));
                player2.setOnlineSlotAppearance(remote.getInt("slot", -1));
                float localX = local.getFloat("x", 200f), remoteX = remote.getFloat("x", 600f);
                int localHealth = local.getInt("health", 200), remoteHealth = remote.getInt("health", 200);
                boolean localAttacking = local.getBoolean("attacking", false), remoteAttacking = remote.getBoolean("attacking", false);
                boolean localGrounded = local.getBoolean("grounded", true);
                String authoritativeWeapon = local.getString("weapon", "STICK");
                if (authoritativeWeapon.equals(pendingOnlineWeapon)) pendingOnlineWeapon = null;
                String displayedWeapon = pendingOnlineWeapon == null ? authoritativeWeapon : pendingOnlineWeapon;
                if (localHealth < lastLocalOnlineHealth || remoteHealth < lastRemoteOnlineHealth) soundManager.playHit();
                if ((localAttacking && !lastLocalOnlineAttack) || (remoteAttacking && !lastRemoteOnlineAttack)) soundManager.playAttack();
                if (lastLocalOnlineGrounded && !localGrounded) soundManager.playJump();
                lastLocalOnlineHealth = localHealth;
                lastRemoteOnlineHealth = remoteHealth;
                lastLocalOnlineAttack = localAttacking;
                lastRemoteOnlineAttack = remoteAttacking;
                lastLocalOnlineGrounded = localGrounded;
                player1.applyNetworkState(localX, local.getFloat("y", 0f), local.getInt("health", 200),
                    local.getBoolean("attacking", false), local.getBoolean("grounded", true),
                    local.getBoolean("blocking", false), local.getBoolean("dodging", false),
                    local.getBoolean("flipping", false), local.getInt("flipDirection", 1),
                    displayedWeapon, local.getInt("facing", 1) >= 0,
                    local.getFloat("vx", 0f), local.getFloat("attackAngle", 0f), local.getInt("attackVariant", 0),
                    local.getBoolean("bulletActive", false), local.getFloat("bulletX", 0f), local.getFloat("bulletY", 0f),
                    local.getFloat("bulletVx", 0f), delta);
                player2.applyNetworkState(remoteX, remote.getFloat("y", 0f), remote.getInt("health", 200),
                    remote.getBoolean("attacking", false), remote.getBoolean("grounded", true),
                    remote.getBoolean("blocking", false), remote.getBoolean("dodging", false),
                    remote.getBoolean("flipping", false), remote.getInt("flipDirection", 1),
                    remote.getString("weapon", "STICK"), remote.getInt("facing", -1) >= 0,
                    remote.getFloat("vx", 0f), remote.getFloat("attackAngle", 0f), remote.getInt("attackVariant", 0),
                    remote.getBoolean("bulletActive", false), remote.getFloat("bulletX", 0f), remote.getFloat("bulletY", 0f),
                    remote.getFloat("bulletVx", 0f), delta);
                player1.applyNetworkSpecialState(local.getBoolean("specialCharging", false), local.getFloat("specialCharge", 0f),
                    local.getBoolean("specialActive", false), local.getFloat("specialX", 0f),
                    local.getFloat("specialY", 0f) + 100f, local.getFloat("specialVx", 0f), delta);
                player2.applyNetworkSpecialState(remote.getBoolean("specialCharging", false), remote.getFloat("specialCharge", 0f),
                    remote.getBoolean("specialActive", false), remote.getFloat("specialX", 0f),
                    remote.getFloat("specialY", 0f) + 100f, remote.getFloat("specialVx", 0f), delta);
            }
        }
        if ("FINISHED".equals(phase) && !gameOver) {
            String winner = state.getString("winner", "");
            gameOverMessage = "DRAW".equals(winner) ? "DRAW!" : winner.equals(localOnlinePlayerId) ? "YOU WIN!" : "YOU LOSE!";
            gameOver = true;
            soundManager.playGameOver();
        }
    }

    private void registerLegacyWeaponComboHit() {
        if (player1 == null || player1.currentWeapon == null) return;
        String weapon = player1.currentWeapon.getWeaponName();
        if (!(player1.currentWeapon instanceof KatanaWeapon) && !"SHOTGUN".equals(weapon)) {
            player1.registerHit();
        }
    }

    private void updateVersusAI() {
        Vector2 aiPos = player2.getPosition();
        Vector2 playerPos = player1.getPosition();
        tmpVec.set(playerPos).sub(aiPos);
        float distance = tmpVec.x;
        float heightDiff = playerPos.y - aiPos.y;

        // Simple movement AI
        if (Math.abs(distance) > 80f) {
            if (distance > 0f) {
                player2.move(150f, 0f);
            } else {
                player2.move(-150f, 0f);
            }
        } else {
            player2.move(0f, 0f);
        }

        // Simple attack AI
        if (Math.random() < 0.03 && Math.abs(distance) < 100f) {
            float attackAngle = 0f;
            if (heightDiff > 10f) attackAngle = 20f;
            else if (heightDiff < -10f) attackAngle = -20f;

            player2.directionalAttack(attackAngle);
            soundManager.playAttack();

                    player2.registerHit();
        }

        // Simple jump AI
        if (Math.random() < 0.01 && player2.isGrounded()) {
            player2.jump();
            soundManager.playJump();
        }

        // Simple Kamehameha usage
        if (player2.getHealth() < 50 && Math.abs(distance) > 60f && Math.abs(distance) < 150f &&
            Math.random() < 0.005 && !player2.isChargingKamehameha() && !player2.isThrowingKamehameha()) {
            player2.startKamehamehaCharge();
        }

        // Simple power-up collection
        for (PowerUp powerUp : powerUps) {
            if (powerUp.isActive()) {
                Vector2 powerUpPos = powerUp.getPosition();
                float powerUpDistance = Math.abs(powerUpPos.x - aiPos.x);

                if (powerUpDistance < 200f && powerUpDistance > 30f) {
                    if (powerUpPos.x > aiPos.x) {
                        player2.move(100f, 0f);
                    } else {
                        player2.move(-100f, 0f);
                    }
                    break;
                }
            }
        }
    }

    private void updateArcadeAI() {
        if (arcadeMode != null) {
            EnhancedStickPlayer opponent = arcadeMode.getCurrentOpponent();
            if (opponent != null) {
                Vector2 aiPos = opponent.getPosition();
                Vector2 playerPos = player1.getPosition();
                tmpVec.set(playerPos).sub(aiPos);
                float distance = tmpVec.x;
                float heightDiff = playerPos.y - aiPos.y;

                // Movement AI
                if (Math.abs(distance) > 80f) {
                    if (distance > 0f) {
                        opponent.move(150f, 0f);
                    } else {
                        opponent.move(-150f, 0f);
                    }
                } else {
                    opponent.move(0f, 0f);
                }

                // Attack AI
                if (Math.random() < 0.03 && Math.abs(distance) < 100f) {
                    float attackAngle = 0f;
                    if (heightDiff > 10f) attackAngle = 20f;
                    else if (heightDiff < -10f) attackAngle = -20f;

                    opponent.directionalAttack(attackAngle);
                    soundManager.playAttack();

                    opponent.registerHit();
                }

                // Jump AI
                if (Math.random() < 0.01 && opponent.isGrounded()) {
                    opponent.jump();
                    soundManager.playJump();
                }
            }
        }
    }

    private void updateSurvivalAI() {
        if (survivalMode != null) {
            for (EnhancedStickPlayer enemy : survivalMode.getActiveEnemies()) {
                Vector2 aiPos = enemy.getPosition();
                Vector2 playerPos = player1.getPosition();
                tmpVec.set(playerPos).sub(aiPos);
                float distance = tmpVec.x;
                float heightDiff = playerPos.y - aiPos.y;

                // Movement AI
                if (Math.abs(distance) > 80f) {
                    if (distance > 0f) {
                        enemy.move(150f, 0f);
                    } else {
                        enemy.move(-150f, 0f);
                    }
                } else {
                    enemy.move(0f, 0f);
                }

                // Attack AI
                if (Math.random() < 0.03 && Math.abs(distance) < 100f) {
                    float attackAngle = 0f;
                    if (heightDiff > 10f) attackAngle = 20f;
                    else if (heightDiff < -10f) attackAngle = -20f;

                    enemy.directionalAttack(attackAngle);
                    soundManager.playAttack();

                    enemy.registerHit();
                }
            }
        }
    }

    private void initializePlayers() {
        player1 = new EnhancedStickPlayer(new Vector2(200f, 100f), true, 200);
        player2 = new EnhancedStickPlayer(new Vector2(600f, 100f), false, 200);
        trainingDummy = new TrainingDummy(new Vector2(450f, 100f), false, 500);

        // Player stats
        player1.setBaseHealth(200);
        player1.setDamageMultiplier(1.0f);
        player1.setSpeedMultiplier(1.0f);

        // AI stats
        player2.setBaseHealth(200);
        player2.setDamageMultiplier(1.0f);
        player2.setSpeedMultiplier(0.9f);

        player1.switchWeapon();
    }

    private void checkGameOver() {
        if (player1.getHealth() <= 0) {
            gameOver = true;
            switch (currentGameMode) {
                case VERSUS:
                    gameOverMessage = "ENEMY WINS!";
                    break;
                case ARCADE:
                    gameOverMessage = "ARCADE FAILED! Round: " +
                        (arcadeMode != null ? arcadeMode.getRound() : 1);
                    break;
                case SURVIVAL:
                    gameOverMessage = "SURVIVAL ENDED! Wave: " +
                        (survivalMode != null ? survivalMode.getCurrentWave() : 1) +
                        " Score: " + (survivalMode != null ? survivalMode.getScore() : 0);
                    break;
                case TRAINING:
                    gameOverMessage = "TRAINING FAILED! Keep practicing!";
                    break;
            }
            soundManager.playGameOver();
            return;
        }

        // Mode-specific win conditions
        switch (currentGameMode) {
            case VERSUS:
                if (player2.getHealth() <= 0) {
                    gameOver = true;
                    gameOverMessage = "YOU WIN!";
                    soundManager.playGameOver();
                }
                break;
            case ARCADE:
                if (arcadeMode != null && arcadeMode.isArcadeComplete()) {
                    gameOver = true;
                    gameOverMessage = "ARCADE COMPLETE! Score: " + arcadeMode.getScore();
                    soundManager.playGameOver();
                }
                break;
            case TRAINING:
                // Training mode doesn't end (dummy just resets)
                break;
            // Survival mode is endless, only ends when player dies
        }

        // Time limit for versus mode
        if (currentGameMode == GameMode.VERSUS && gameTimer >= GAME_TIME_LIMIT) {
            gameOver = true;
            if (player1.getHealth() > player2.getHealth()) {
                gameOverMessage = "TIME UP! YOU WIN!";
            } else if (player2.getHealth() > player1.getHealth()) {
                gameOverMessage = "TIME UP! ENEMY WINS!";
            } else {
                gameOverMessage = "TIME UP! DRAW!";
            }
            soundManager.playGameOver();
        }
    }

    // UPDATED: Mode selection menu with TRAINING button
    private void drawModeSelectionMenu() {
        SpriteBatch batch = this.batch;
        ShapeRenderer shapeRenderer = this.shapeRenderer;
        float centerX = camera.viewportWidth / 2f;
        float height = camera.viewportHeight;

        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        shapeRenderer.setColor(0.025f, 0.045f, 0.075f, 0.96f);
        shapeRenderer.rect(0f, height - 96f, camera.viewportWidth, 96f);
        shapeRenderer.setColor(0.08f, 0.62f, 0.92f, 1f);
        shapeRenderer.rect(0f, height - 98f, camera.viewportWidth, 2f);
        shapeRenderer.end();

        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        shapeRenderer.setColor(0.035f, 0.075f, 0.12f, 1f);
        shapeRenderer.rect(versusButton.x, versusButton.y, versusButton.width, versusButton.height);
        shapeRenderer.setColor(0.12f, 0.72f, 1f, 1f);
        shapeRenderer.rect(versusButton.x, versusButton.y, 7f, versusButton.height);
        shapeRenderer.setColor(0.045f, 0.085f, 0.13f, 1f);
        shapeRenderer.rect(arcadeButton.x, arcadeButton.y, arcadeButton.width, arcadeButton.height);
        shapeRenderer.setColor(1f, 0.56f, 0.24f, 1f);
        shapeRenderer.rect(arcadeButton.x, arcadeButton.y, 5f, arcadeButton.height);
        shapeRenderer.setColor(0.045f, 0.085f, 0.13f, 1f);
        shapeRenderer.rect(survivalButton.x, survivalButton.y, survivalButton.width, survivalButton.height);
        shapeRenderer.setColor(0.24f, 0.9f, 0.55f, 1f);
        shapeRenderer.rect(survivalButton.x, survivalButton.y, 5f, survivalButton.height);
        shapeRenderer.setColor(0.045f, 0.085f, 0.13f, 1f);
        shapeRenderer.rect(trainingButton.x, trainingButton.y, trainingButton.width, trainingButton.height);
        shapeRenderer.setColor(0.58f, 0.52f, 1f, 1f);
        shapeRenderer.rect(trainingButton.x, trainingButton.y, 5f, trainingButton.height);
        shapeRenderer.end();

        shapeRenderer.begin(ShapeRenderer.ShapeType.Line);
        shapeRenderer.setColor(0.32f, 0.52f, 0.68f, 1f);
        shapeRenderer.rect(versusButton.x, versusButton.y, versusButton.width, versusButton.height);
        shapeRenderer.rect(arcadeButton.x, arcadeButton.y, arcadeButton.width, arcadeButton.height);
        shapeRenderer.rect(survivalButton.x, survivalButton.y, survivalButton.width, survivalButton.height);
        shapeRenderer.rect(trainingButton.x, trainingButton.y, trainingButton.width, trainingButton.height);
        shapeRenderer.end();

        batch.begin();
        BitmapFont title = uiManager.getTitleFont();
        BitmapFont body = uiManager.getBodyFont();
        title.getData().setScale(2.2f);
        title.setColor(0.94f, 0.97f, 1f, 1f);
        title.draw(batch, "SHADOWSTICK", 36f, height - 34f);
        title.getData().setScale(1.45f);
        body.setColor(0.47f, 0.72f, 0.88f, 1f);
        body.draw(batch, "SHADOW ARENA  /  CHOOSE YOUR FIGHT", 38f, height - 69f);
        body.getData().setScale(1.15f);
        body.setColor(0.55f, 0.83f, 0.97f, 1f);
        body.draw(batch, "OFFLINE VERSUS", versusButton.x + 30f, versusButton.y + 87f);
        body.setColor(0.8f, 0.86f, 0.92f, 1f);
        body.draw(batch, "Fight the local AI", versusButton.x + 30f, versusButton.y + 67f);
        body.setColor(0.12f, 0.62f, 0.82f, 1f);
        body.draw(batch, "ONLINE 1v1", versusButton.x + 30f, versusButton.y + 42f);
        body.setColor(0.8f, 0.86f, 0.92f, 1f);
        body.draw(batch, "Quick Match · Private Rooms", versusButton.x + 30f, versusButton.y + 19f);
        body.setColor(1f, 0.72f, 0.48f, 1f);
        body.draw(batch, "ARCADE", arcadeButton.x + 24f, arcadeButton.y + 47f);
        body.setColor(0.76f, 0.82f, 0.88f, 1f);
        body.draw(batch, "Eight rivals and a final boss", arcadeButton.x + 24f, arcadeButton.y + 19f);
        body.setColor(0.48f, 1f, 0.68f, 1f);
        body.draw(batch, "SURVIVAL", survivalButton.x + 24f, survivalButton.y + 47f);
        body.setColor(0.76f, 0.82f, 0.88f, 1f);
        body.draw(batch, "Endless waves. Keep fighting.", survivalButton.x + 24f, survivalButton.y + 19f);
        body.setColor(0.75f, 0.7f, 1f, 1f);
        body.draw(batch, "TRAINING", trainingButton.x + 24f, trainingButton.y + 47f);
        body.setColor(0.76f, 0.82f, 0.88f, 1f);
        body.draw(batch, "Practice weapons and combos", trainingButton.x + 24f, trainingButton.y + 19f);
        body.getData().setScale(1.05f);
        body.setColor(1f, 1f, 1f, 1f);
        batch.end();
        uiManager.drawSettingsIcon();
    }

    private void drawOnlineLobby() {
        float cx = camera.viewportWidth * 0.5f, cy = camera.viewportHeight * 0.5f;
        float panelW = Math.min(500f, camera.viewportWidth - 48f), panelH = Math.min(370f, camera.viewportHeight - 36f);
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        shapeRenderer.setColor(0f, 0.015f, 0.04f, 0.72f);
        shapeRenderer.rect(0f, 0f, camera.viewportWidth, camera.viewportHeight);
        shapeRenderer.setColor(0.025f, 0.055f, 0.09f, 0.98f);
        shapeRenderer.rect(cx - panelW * 0.5f, cy - panelH * 0.5f, panelW, panelH);
        shapeRenderer.setColor(0.08f, 0.72f, 0.96f, 1f);
        shapeRenderer.rect(cx - panelW * 0.5f, cy + panelH * 0.5f - 4f, panelW, 4f);
        drawLobbyButton(onlineQuickButton, 0.04f, 0.5f, 0.72f);
        drawLobbyButton(onlineCreateButton, 0.04f, 0.56f, 0.9f);
        drawLobbyButton(onlineJoinButton, 0.04f, 0.38f, 0.75f);
        drawLobbyButton(onlineServerButton, 0.3f, 0.34f, 0.48f);
        drawLobbyButton(onlineProfileButton, 0.12f, 0.52f, 0.68f);
        drawLobbyButton(onlineBackButton, 0.26f, 0.29f, 0.36f);
        shapeRenderer.end();

        batch.begin();
        BitmapFont title = uiManager.getTitleFont(), body = uiManager.getBodyFont();
        title.getData().setScale(1.45f);
        title.setColor(0.88f, 0.96f, 1f, 1f);
        title.draw(batch, "ONLINE 1v1", cx - panelW * 0.5f + 28f, cy + panelH * 0.5f - 34f);
        body.setColor(0.7f, 0.82f, 0.91f, 1f);
        body.draw(batch, "Server: " + (onlineServerUrl.isEmpty() ? "not set" : onlineServerUrl), cx - panelW * 0.5f + 28f, cy + panelH * 0.5f - 66f);
        drawLobbyLabel(onlineQuickButton, "QUICK MATCH");
        drawLobbyLabel(onlineCreateButton, "CREATE PRIVATE ROOM");
        drawLobbyLabel(onlineJoinButton, "JOIN WITH INVITE CODE");
        drawLobbyLabel(onlineServerButton, "SET SERVER URL");
        drawLobbyLabel(onlineProfileButton, "CHANGE TAG");
        drawLobbyLabel(onlineBackButton, "BACK");
        body.setColor(0.46f, 0.84f, 1f, 1f);
        String code = "";
        if (latestOnlineState != null) code = latestOnlineState.getString("inviteCode", "");
        body.draw(batch, code.isEmpty() ? onlineStatus : onlineStatus + "  ·  CODE " + code,
            cx - panelW * 0.5f + 28f, cy - panelH * 0.5f + 28f);
        title.getData().setScale(1.45f);
        body.setColor(1f, 1f, 1f, 1f);
        batch.end();
    }

    private void drawArenaPreview() {
        float width = camera.viewportWidth, height = camera.viewportHeight;
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        shapeRenderer.setColor(0.025f, 0.055f, 0.09f, 0.96f);
        shapeRenderer.rect(width * 0.5f - 255f, height * 0.5f - 118f, 510f, 236f);
        shapeRenderer.setColor(0.04f, 0.6f, 0.85f, 1f);
        shapeRenderer.rect(arenaPreviousButton.x, arenaPreviousButton.y, arenaPreviousButton.width, arenaPreviousButton.height);
        shapeRenderer.rect(arenaNextButton.x, arenaNextButton.y, arenaNextButton.width, arenaNextButton.height);
        shapeRenderer.setColor(0.22f, 0.1f, 0.15f, 1f);
        shapeRenderer.rect(arenaPreviewCloseButton.x, arenaPreviewCloseButton.y, arenaPreviewCloseButton.width, arenaPreviewCloseButton.height);
        shapeRenderer.end();
        batch.begin();
        uiManager.getTitleFont().draw(batch, "ARENA PREVIEW", width * 0.5f - 100f, height * 0.5f + 82f);
        uiManager.getBodyFont().draw(batch, (arenaBackgrounds.getCurrentId() + 1) + " / " + ArenaBackgroundManager.ARENA_COUNT +
            "   " + arenaBackgrounds.getCurrentName(), width * 0.5f - 132f, height * 0.5f + 20f);
        uiManager.getBodyFont().setColor(0.72f, 0.8f, 0.87f, 1f);
        uiManager.getBodyFont().draw(batch, arenaBackgrounds.hasAsset(arenaBackgrounds.getCurrentId()) ?
            "ART LOADED" : "MISSING ART · FALLBACK ACTIVE",
            width * 0.5f - 78f, height * 0.5f - 28f);
        uiManager.getBodyFont().setColor(1f, 1f, 1f, 1f);
        uiManager.getBodyFont().draw(batch, "<", arenaPreviousButton.x + 24f, arenaPreviousButton.y + 34f);
        uiManager.getBodyFont().draw(batch, ">", arenaNextButton.x + 24f, arenaNextButton.y + 34f);
        uiManager.getBodyFont().draw(batch, "CLOSE", arenaPreviewCloseButton.x + 38f, arenaPreviewCloseButton.y + 26f);
        batch.end();
    }

    private void drawLobbyButton(com.badlogic.gdx.math.Rectangle r, float red, float green, float blue) {
        shapeRenderer.setColor(0.035f, 0.1f, 0.16f, 1f);
        shapeRenderer.rect(r.x, r.y, r.width, r.height);
        shapeRenderer.setColor(red, green, blue, 1f);
        shapeRenderer.rect(r.x, r.y, 4f, r.height);
    }

    private void drawLobbyLabel(com.badlogic.gdx.math.Rectangle r, String label) {
        BitmapFont body = uiManager.getBodyFont();
        body.setColor(0.91f, 0.95f, 1f, 1f);
        body.draw(batch, label, r.x + 18f, r.y + r.height * 0.5f + 5f);
    }

    private void ensureOnlineClient() {
        if (onlineClient != null) return;
        onlineClient = new OnlineMultiplayerClient(new OnlineMultiplayerClient.Listener() {
            @Override public void onStatus(String status) {
                onlineStatus = status;
                String lower = status.toLowerCase(java.util.Locale.ROOT);
                if (lower.contains("already in use") || lower.contains("reserved")) {
                    gamerTagFeedback = status;
                    if (awaitingFirstGamerTag && Gdx.app != null) Gdx.app.postRunnable(() -> showGamerTagPrompt(true));
                }
            }
            @Override public void onState(JsonValue state) { latestOnlineState = state; }
            @Override public void onIdentity(String playerId, String resumeToken) { localOnlinePlayerId = playerId; }
            @Override public void onGamerTagRegistered(String tag, String message) {
                Gdx.app.postRunnable(() -> {
                    if (tag == null || tag.isEmpty()) { gamerTagFeedback = message; return; }
                    gamerTag = tag;
                    gamerTagFeedback = message;
                    if (awaitingFirstGamerTag) {
                        awaitingFirstGamerTag = false;
                        showOnlineLobby = true;
                    }
                });
            }
        });
    }

    private void connectOnline() {
        if (onlineServerUrl.trim().isEmpty()) {
            onlineStatus = "Set the server URL first";
            showServerUrlPrompt();
            return;
        }
        ensureOnlineClient();
        onlineClient.connect(onlineServerUrl);
    }

    private void showServerUrlPrompt() {
        Gdx.input.getTextInput(new Input.TextInputListener() {
            @Override public void input(String text) {
                onlineServerUrl = text == null ? "" : text.trim();
                if (Gdx.app != null) {
                    Gdx.app.getPreferences("ShadowStickOnline")
                        .putString("serverUrl", onlineServerUrl)
                        .putBoolean("serverUrlInitialized", true)
                        .flush();
                }
                onlineStatus = onlineServerUrl.isEmpty() ? "Server URL is required" : "Server URL saved";
            }
            @Override public void canceled() { onlineStatus = "Enter a server URL to continue"; }
        }, "Multiplayer server URL", onlineServerUrl, OnlineMultiplayerClient.DEFAULT_SERVER_URL);
    }

    private void showInvitePrompt() {
        Gdx.input.getTextInput(new Input.TextInputListener() {
            @Override public void input(String code) {
                if (code == null || code.trim().isEmpty()) return;
                connectOnline();
                onlineClient.joinRoom(code);
            }
            @Override public void canceled() { onlineStatus = "Join cancelled"; }
        }, "Invite code", "", "6-character room code");
    }

    private boolean handleOnlineLobbyTouch(Vector3 p) {
        if (onlineBackButton.contains(p.x, p.y)) { showOnlineLobby = false; return true; }
        if (onlineProfileButton.contains(p.x, p.y)) { showGamerTagPrompt(false); return true; }
        if (onlineServerButton.contains(p.x, p.y)) { showServerUrlPrompt(); return true; }
        if (onlineQuickButton.contains(p.x, p.y)) { connectOnline(); if (onlineClient != null) onlineClient.quickMatch(); return true; }
        if (onlineCreateButton.contains(p.x, p.y)) { connectOnline(); if (onlineClient != null) onlineClient.createRoom(); return true; }
        if (onlineJoinButton.contains(p.x, p.y)) { if (onlineServerUrl.isEmpty()) showServerUrlPrompt(); else showInvitePrompt(); return true; }
        return true;
    }

    // UPDATED: Handle training button touch
    private void startGameMode(GameMode mode) {
        currentGameMode = mode;
        showModeSelection = false;
        if (mode != GameMode.ONLINE) arenaBackgrounds.selectRandom();
        if (mode != GameMode.ARCADE) arcadeMode = null;
        if (mode != GameMode.SURVIVAL) survivalMode = null;

        // Initialize mode-specific systems
        switch (mode) {
            case VERSUS:
                // Already initialized
                break;
            case ARCADE:
                arcadeMode = new ArcadeMode();
                break;
            case SURVIVAL:
                survivalMode = new SurvivalMode();
                break;
            case TRAINING:
                // Reset training dummy if needed
                if (trainingDummy != null) {
                    trainingDummy.resetDummy();
                }
                break;
        }

        resetGame();
        if (mode == GameMode.VERSUS || mode == GameMode.ARCADE) beginRoundAnnouncement(1);
    }

    private void beginRoundAnnouncement(int number) {
        roundAnnouncement.start(number);
        inputManager.clearActiveTouches();
        soundManager.playRoundAnnouncement(number);
    }

    // UPDATED: Handle mode selection touches including training button
    public boolean handleModeSelectionTouch(Vector3 touchPos) {
        if (showOnlineLobby) return handleOnlineLobbyTouch(touchPos);
        if (uiManager.getSettingsButton().contains(touchPos.x, touchPos.y)) {
            openSettings();
            return true;
        }
        if (onlineButton.contains(touchPos.x, touchPos.y)) {
            if (gamerTag.isEmpty()) showGamerTagPrompt(true);
            else {
                showOnlineLobby = true;
                onlineStatus = onlineServerUrl.isEmpty() ? "Set a server URL to play online" : "Ready to connect to " + onlineServerUrl;
            }
            return true;
        }
        if (offlineVersusButton.contains(touchPos.x, touchPos.y)) {
            startGameMode(GameMode.VERSUS);
            return true;
        }
        if (arcadeButton.contains(touchPos.x, touchPos.y)) {
            startGameMode(GameMode.ARCADE);
            return true;
        }
        if (survivalButton.contains(touchPos.x, touchPos.y)) {
            startGameMode(GameMode.SURVIVAL);
            return true;
        }
        if (trainingButton.contains(touchPos.x, touchPos.y)) {
            startGameMode(GameMode.TRAINING);
            return true;
        }
        return false;
    }

    // UPDATED: Handle all touches
    public boolean handleAllTouches(int screenX, int screenY, int pointer) {
        Vector3 touchPos = getCamera().unproject(touchPosition.set(screenX, screenY, 0));

        if (showHomeConfirmation) {
            if (uiManager.getHomeCancelButton().contains(touchPos.x, touchPos.y)) {
                showHomeConfirmation = false;
                showSettings = false;
                return true;
            }
            if (uiManager.getHomeConfirmButton().contains(touchPos.x, touchPos.y)) {
                returnHome();
                return true;
            }
            return true;
        }
        if (showArenaPreview) {
            if (arenaPreviewCloseButton.contains(touchPos.x, touchPos.y)) { showArenaPreview = false; return true; }
            if (arenaPreviousButton.contains(touchPos.x, touchPos.y)) { arenaBackgrounds.select(arenaBackgrounds.nextPreviewId(-1)); return true; }
            if (arenaNextButton.contains(touchPos.x, touchPos.y)) { arenaBackgrounds.select(arenaBackgrounds.nextPreviewId(1)); return true; }
            return true;
        }

        if (showSettings) {
            return handleSettingsTouch(touchPos);
        }
        if (showModeSelection) {
            return handleModeSelectionTouch(touchPos);
        }
        if (gameOver) {
            return handleGameOverTouch(touchPos);
        }
        if (getSettingsButton().contains(touchPos.x, touchPos.y)) {
            openSettings();
            return true;
        }
        return false;
    }

    public void handleMusicVolumeDrag(int screenX, int screenY) {
        if (!showSettings || !adjustingMusic) return;
        Vector3 touchPos = camera.unproject(touchPosition.set(screenX, screenY, 0));
        updateMusicVolume(touchPos.x);
    }

    public void handleSfxVolumeDrag(int screenX, int screenY) {
        if (!showSettings || !adjustingSfx) return;
        Vector3 touchPos = camera.unproject(touchPosition.set(screenX, screenY, 0));
        updateSfxVolume(touchPos.x);
    }

    public void endSettingsDrag() {
        adjustingMusic = false;
        adjustingSfx = false;
    }

    public boolean handleGameOverTouch(Vector3 touchPos) {
        if (uiManager.getRestartButtonGameOver().contains(touchPos.x, touchPos.y)) {
            if (onlineMatchActive && onlineClient != null) {
                onlineClient.leaveRoom();
                onlineMatchActive = false;
                pendingOnlineWeapon = null;
                latestOnlineState = null;
                currentGameMode = GameMode.VERSUS;
                showOnlineLobby = true;
            }
            showModeSelection = true;
            gameOver = false;
            arcadeMode = null;
            survivalMode = null;
            inputManager.clearActiveTouches();
            endSettingsDrag();
            return true;
        }
        return false;
    }

    public boolean handleSettingsTouch(Vector3 touchPos) {
        if (uiManager.getHomeButton().contains(touchPos.x, touchPos.y)) {
            showHomeConfirmation = true;
            return true;
        }
        if (uiManager.getProfileButton().contains(touchPos.x, touchPos.y)) {
            if (onlineMatchActive) gamerTagFeedback = "Leave the online match before changing your gamer tag.";
            else showGamerTagPrompt(false);
            return true;
        }
        if (uiManager.getPreviewArenasButton().contains(touchPos.x, touchPos.y)) {
            showSettings = false;
            showArenaPreview = true;
            return true;
        }
        if (uiManager.getCloseSettingsButton().contains(touchPos.x, touchPos.y)) {
            showSettings = false;
            endSettingsDrag();
            return true;
        }
        if (uiManager.getMusicSlider().contains(touchPos.x, touchPos.y)) {
            adjustingMusic = true;
            adjustingSfx = false;
            updateMusicVolume(touchPos.x);
            return true;
        }
        if (uiManager.getSfxSlider().contains(touchPos.x, touchPos.y)) {
            adjustingSfx = true;
            adjustingMusic = false;
            updateSfxVolume(touchPos.x);
            return true;
        }
        if (uiManager.getRestartButtonSettings().contains(touchPos.x, touchPos.y)) {
            resetGame();
            showSettings = false;
            endSettingsDrag();
            return true;
        }
        if (uiManager.getQuitButton().contains(touchPos.x, touchPos.y)) {
            showSettings = false;
            endSettingsDrag();
            Gdx.app.exit();
            return true;
        }
        return true;
    }

    private void returnHome() {
        if (onlineMatchActive && onlineClient != null) onlineClient.leaveRoom();
        onlineMatchActive = false;
        pendingOnlineWeapon = null;
        latestOnlineState = null;
        lastOnlinePhase = "";
        lastAnnouncedOnlineRound = 0;
        localOnlinePlayerId = "";
        gameOver = false;
        gameOverMessage = "";
        showOnlineLobby = false;
        showSettings = false;
        showHomeConfirmation = false;
        showArenaPreview = false;
        showModeSelection = true;
        currentGameMode = GameMode.VERSUS;
        arcadeMode = null;
        survivalMode = null;
        roundAnnouncement.stop();
        resetGame();
        soundManager.startBackgroundMusic();
    }

    private void showGamerTagPrompt(boolean enterLobbyWhenAccepted) {
        Gdx.input.getTextInput(new Input.TextInputListener() {
            @Override public void input(String entered) {
                String candidate = GamerTag.normalize(entered);
                String error = GamerTag.validationError(candidate);
                if (!error.isEmpty()) {
                    gamerTagFeedback = error;
                    showGamerTagPrompt(enterLobbyWhenAccepted);
                    return;
                }
                awaitingFirstGamerTag = enterLobbyWhenAccepted;
                gamerTagFeedback = "Checking gamer tag availability…";
                ensureOnlineClient();
                onlineClient.connect(onlineServerUrl);
                onlineClient.setGamerTag(candidate);
            }
            @Override public void canceled() {
                awaitingFirstGamerTag = false;
                gamerTagFeedback = "Gamer tag setup cancelled";
            }
        }, "Choose a ShadowStick gamer tag", gamerTag, "3-16 letters, numbers, underscores");
    }

    private void updateMusicVolume(float x) {
        float sliderX = uiManager.getMusicSlider().x;
        float sliderW = uiManager.getMusicSlider().width;
        musicVolume = Math.max(0f, Math.min(1f, (x - sliderX) / sliderW));
        soundManager.setMusicVolume(musicVolume);
    }

    private void updateSfxVolume(float x) {
        float sliderX = uiManager.getSfxSlider().x;
        float sliderW = uiManager.getSfxSlider().width;
        sfxVolume = Math.max(0f, Math.min(1f, (x - sliderX) / sliderW));
        soundManager.setSoundVolume(sfxVolume);
    }

    public void stopCrouch() {
        if (player1 != null) player1.stopCrouch();
    }

    public void openSettings() {
        showSettings = true;
    }

    private void resetGame() {
        inputManager.clearActiveTouches();
        player1 = new EnhancedStickPlayer(new Vector2(200f, 100f), true, 200);

        // Reset player stats
        player1.setBaseHealth(200);
        player1.setDamageMultiplier(1.0f);
        player1.setSpeedMultiplier(1.0f);
        player1.switchWeapon();
        player1.resetEffects();

        // Reset versus opponent
        player2 = new EnhancedStickPlayer(new Vector2(600f, 100f), false, 200);
        player2.setBaseHealth(200);
        player2.setDamageMultiplier(1.0f);
        player2.setSpeedMultiplier(0.9f);
        player2.resetEffects();
        StickPlayer.setScreenShake(screenShake);

        // Reset training dummy
        if (trainingDummy != null) {
            trainingDummy.resetDummy();
        }

        // Reset arcade and survival modes
        if (currentGameMode == GameMode.ARCADE && arcadeMode == null) arcadeMode = new ArcadeMode();
        if (currentGameMode == GameMode.SURVIVAL && survivalMode == null) survivalMode = new SurvivalMode();

        // Clear power-ups
        powerUps.clear();
        powerUpSpawnTimer = 0f;
        // NEW: Clear damage numbers
        StickPlayer.clearDamageNumbers();

        // NEW: Reset screen shake
        screenShake.reset();
        gameOver = false;
        gameOverMessage = "";
        gameTimer = 0f;
        specialCooldown = 0f;
        specialCharge = 0f;
        showSettings = false;
        adjustingMusic = false;
        adjustingSfx = false;
    }

    // Getters
    public ArcadeMode getArcadeMode() {
        return arcadeMode;
    }

    public SurvivalMode getSurvivalMode() {
        return survivalMode;
    }

    public TrainingDummy getTrainingDummy() {
        return trainingDummy;
    }

    public OrthographicCamera getCamera() { return camera; }
    public boolean isDisposed() { return disposed; }
    public ShapeRenderer getShapeRenderer() { return shapeRenderer; }
    public SpriteBatch getBatch() { return batch; }
    public InputManager getInputManager() { return inputManager; }
    public UIManager getUIManager() { return uiManager; }
    public com.badlogic.gdx.math.Rectangle getSettingsButton() { return uiManager.getSettingsButton(); }

    public StickPlayer getPlayer1() { return player1; }
    public StickPlayer getPlayer2() { return player2; }
    public boolean isGameOver() { return gameOver; }
    public boolean isSettingsOpen() { return showSettings; }
    public boolean isRoundIntroActive() { return roundAnnouncement.isActive(); }
    public boolean isOnlineMatchActive() { return onlineMatchActive && currentGameMode == GameMode.ONLINE; }
    public boolean isOnlineLobbyOpen() { return showOnlineLobby; }
    public String getOnlineStatus() { return onlineStatus; }
    public boolean isOnlineConnected() { return onlineClient != null && onlineClient.isConnected(); }
    public long getOnlineLatencyMs() { return onlineClient == null ? -1L : onlineClient.getLatencyMs(); }
    public long getOnlineRemainingMs() { long fallback = (long)(GAME_TIME_LIMIT * 1000f); return latestOnlineState == null ? fallback : latestOnlineState.getLong("remainingMs", fallback); }
    public int getOnlineRoundNumber() { return latestOnlineState == null ? 1 : latestOnlineState.getInt("round", 1); }
    public int getOnlineRoundWins(int slot) {
        if (latestOnlineState == null) return 0;
        return latestOnlineState.getInt(slot == 0 ? "roundWins0" : "roundWins1", 0);
    }
    public int getOnlineLocalRoundWins() {
        if (latestOnlineState == null || latestOnlineState.get("players") == null) return 0;
        JsonValue local = OnlinePlayerSlots.local(latestOnlineState.get("players"), localOnlinePlayerId);
        return local == null ? 0 : local.getInt("roundWins", 0);
    }
    public int getOnlineOpponentRoundWins() {
        if (latestOnlineState == null || latestOnlineState.get("players") == null) return 0;
        JsonValue opponent = OnlinePlayerSlots.opponent(latestOnlineState.get("players"), localOnlinePlayerId);
        return opponent == null ? 0 : opponent.getInt("roundWins", 0);
    }
    public String getOnlineFinalScore() { return getOnlineLocalRoundWins() + " - " + getOnlineOpponentRoundWins(); }
    public String getOnlineGamerTagBySlot(int slot) {
        String fallback = slot == 0 ? "Fighter 1" : "Fighter 2";
        if (latestOnlineState == null) return fallback;
        JsonValue player = OnlinePlayerSlots.at(latestOnlineState.get("players"), slot);
        if (player == null) return fallback;
        String tag = GamerTag.normalize(player.getString("gamerTag", ""));
        return tag.length() >= 3 && tag.length() <= 16 && GamerTag.validationError(tag).isEmpty() ? tag : fallback;
    }
    public int getOnlineHealthBySlot(int slot) {
        if (latestOnlineState == null || latestOnlineState.get("players") == null) return 200;
        JsonValue player = OnlinePlayerSlots.at(latestOnlineState.get("players"), slot);
        return player == null ? 200 : player.getInt("health", 200);
    }
    public String getGamerTag() { return gamerTag; }
    public String getGamerTagFeedback() { return gamerTagFeedback; }
    public float getOnlineSpecialCharge() { return onlinePlayerValue("specialCharge", 0f); }
    public long getOnlineSpecialCooldownMs() { return Math.max(0L, (long)onlinePlayerValue("specialCooldownMs", 0f)); }
    public boolean isOnlineSpecialCharging() { return onlinePlayerBoolean("specialCharging"); }
    private float onlinePlayerValue(String key, float fallback) {
        if (latestOnlineState == null || latestOnlineState.get("players") == null) return fallback;
        for (JsonValue p : latestOnlineState.get("players"))
            if (localOnlinePlayerId.equals(p.getString("playerId", ""))) return p.getFloat(key, fallback);
        return fallback;
    }
    private boolean onlinePlayerBoolean(String key) {
        if (latestOnlineState == null || latestOnlineState.get("players") == null) return false;
        for (JsonValue p : latestOnlineState.get("players"))
            if (localOnlinePlayerId.equals(p.getString("playerId", ""))) return p.getBoolean(key, false);
        return false;
    }
    public boolean isModeSelectionOpen() { return showModeSelection; }
    public String getGameOverMessage() { return gameOverMessage; }
    public float getGameTimer() { return gameTimer; }
    public float getGameTimeLimit() { return GAME_TIME_LIMIT; }
    public float getSpecialCooldown() { return specialCooldown; }
    public float getSpecialCharge() { return specialCharge; }
    public boolean isSpecialReady() { return specialCooldown <= 0f && specialCharge >= 100f; }
    public float getMusicVolume() { return musicVolume; }
    public float getSfxVolume() { return sfxVolume; }
    public List<PowerUp> getPowerUps() { return powerUps; }
    public GameMode getCurrentGameMode() { return currentGameMode; }

    @Override
    public void resize(int width, int height) {
        if (width <= 0 || height <= 0) return;
        width = Math.max(1, width);
        height = Math.max(1, height);
        float viewportWidth = 800f;
        float viewportHeight = 480f;
        float aspect = width / (float) height;
        if (aspect > viewportWidth / viewportHeight) {
            viewportWidth = viewportHeight * aspect;
        } else {
            viewportHeight = viewportWidth / aspect;
        }
        camera.setToOrtho(false, viewportWidth, viewportHeight);
        camera.position.set(viewportWidth / 2f, viewportHeight / 2f, 0f);
        screenShake.setOriginalPosition(camera.position.x, camera.position.y);
        camera.update();
        uiManager.updateLayout();
        inputManager.updateLayout(camera.viewportWidth, camera.viewportHeight);
        float cx = camera.viewportWidth * 0.5f, cy = camera.viewportHeight * 0.5f;
        arenaPreviousButton.set(cx - 210f, cy - 30f, 58f, 58f);
        arenaNextButton.set(cx + 152f, cy - 30f, 58f, 58f);
        arenaPreviewCloseButton.set(cx - 62f, cy - 94f, 124f, 44f);
        float centerX = camera.viewportWidth / 2f;
        versusButton.set(centerX - 330f, camera.viewportHeight / 2f - 78f, 300f, 140f);
        offlineVersusButton.set(versusButton.x, versusButton.y + 64f, versusButton.width, 76f);
        onlineButton.set(versusButton.x, versusButton.y, versusButton.width, 64f);
        arcadeButton.set(centerX + 20f, camera.viewportHeight / 2f + 24f, 280f, 76f);
        survivalButton.set(centerX + 20f, camera.viewportHeight / 2f - 64f, 280f, 76f);
        trainingButton.set(centerX + 20f, camera.viewportHeight / 2f - 152f, 280f, 76f);
        float lobbyX = camera.viewportWidth / 2f, lobbyY = camera.viewportHeight / 2f;
        onlineQuickButton.set(lobbyX - 180f, lobbyY + 32f, 360f, 46f);
        onlineCreateButton.set(lobbyX - 180f, lobbyY - 22f, 360f, 46f);
        onlineJoinButton.set(lobbyX - 180f, lobbyY - 76f, 360f, 46f);
        onlineServerButton.set(lobbyX - 210f, lobbyY - 136f, 130f, 42f);
        onlineProfileButton.set(lobbyX - 65f, lobbyY - 136f, 130f, 42f);
        onlineBackButton.set(lobbyX + 80f, lobbyY - 136f, 130f, 42f);
    }

    @Override
    public void show() { }

    @Override
    public void pause() {
        inputManager.clearActiveTouches();
        soundManager.pauseBackgroundMusic();
    }

    @Override
    public void resume() {
        soundManager.resumeBackgroundMusic();
    }

    @Override
    public void hide() {
        soundManager.stopBackgroundMusic();
    }

    @Override
    public void dispose() {
        if (disposed) return;
        disposed = true;
        ParticleEffect.clear();
        ParticleEffect.init(null);
        Gdx.input.setInputProcessor(null);
        if (onlineClient != null) onlineClient.close();
        try { shapeRenderer.dispose(); } finally {
            try { soundManager.dispose(); } finally {
                try { uiManager.dispose(); } finally {
                    StickPlayer.setScreenShake(null);
                    StickPlayer.clearDamageNumbers();
                    arenaBackgrounds.close();
                    if (groundTexture != null) { groundTexture.dispose(); groundTexture = null; }
                }
            }
        }
    }
}
