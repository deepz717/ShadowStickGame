package com.example.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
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

    // Game objects
    private EnhancedStickPlayer player1;
    private EnhancedStickPlayer player2;
    private TrainingDummy trainingDummy;
    private Texture backgroundTexture;
    private Texture groundTexture;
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
    private final float GAME_TIME_LIMIT = 180f;

    // Settings state
    private boolean showSettings = false;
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
    private final Vector3 tmpVec3 = new Vector3();

    // Mode selection buttons - TRAINING BUTTON instead of ONLINE
    private final com.badlogic.gdx.math.Rectangle versusButton = new com.badlogic.gdx.math.Rectangle(250, 300, 300, 60);
    private final com.badlogic.gdx.math.Rectangle arcadeButton = new com.badlogic.gdx.math.Rectangle(250, 220, 300, 60);
    private final com.badlogic.gdx.math.Rectangle survivalButton = new com.badlogic.gdx.math.Rectangle(250, 140, 300, 60);
    private final com.badlogic.gdx.math.Rectangle trainingButton = new com.badlogic.gdx.math.Rectangle(250, 60, 300, 60); // TRAINING BUTTON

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
        soundManager = new SoundManager();
        inputManager = new InputManager(this);
        uiManager = new UIManager(this);

        soundManager.setMusicVolume(musicVolume);
        soundManager.setSoundVolume(sfxVolume);
        loadTextures();
        initializePlayers();
        setupInput();

        soundManager.startBackgroundMusic();
    }

    private void loadTextures() {
        try {
            if (Gdx.files.internal("backgrounds/arena.png").exists()) {
                backgroundTexture = new Texture(Gdx.files.internal("backgrounds/arena.png"));
            } else {
                backgroundTexture = createColorTexture(0.2f, 0.3f, 0.4f);
                Gdx.app.log("GameScreen", "arena.png not found, using colored fallback");
            }

            if (Gdx.files.internal("backgrounds/ground.png").exists()) {
                groundTexture = new Texture(Gdx.files.internal("backgrounds/ground.png"));
            } else {
                groundTexture = createColorTexture(0.3f, 0.6f, 0.2f);
                Gdx.app.log("GameScreen", "ground.png not found, using colored fallback");
            }
        } catch (Exception e) {
            Gdx.app.error("GameScreen", "Error loading textures: " + e.getMessage());
            backgroundTexture = createColorTexture(0.2f, 0.3f, 0.4f);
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

        accumulator += delta;
        while (accumulator >= TIME_STEP) {
            if (!gameOver && !showSettings && !showModeSelection) {
                fixedUpdate(TIME_STEP);
            }
            accumulator -= TIME_STEP;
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

        if (!showModeSelection) {
            drawShadows();

            // Draw power-ups first (in background)
            shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
            for (PowerUp powerUp : powerUps) {
                powerUp.render(shapeRenderer);
            }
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
            } else {
                // Versus mode
                player2.render(shapeRenderer);
            }

            player1.render(shapeRenderer);
            shapeRenderer.end();
        }

        if (!gameOver && !showSettings && !showModeSelection) {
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

        if (showModeSelection) {
            drawModeSelectionMenu(); // UPDATED TO INCLUDE TRAINING BUTTON
        }
    }

    private void drawUI() {
        if (gameOver) {
            uiManager.drawGameOverUI();
        } else if (!showSettings && !showModeSelection) {
            // Draw mode-specific UI
            switch (currentGameMode) {
                case ARCADE:
                    if (arcadeMode != null) {
                        drawArcadeUI();
                    }
                    break;
                case SURVIVAL:
                    if (survivalMode != null) {
                        drawSurvivalUI();
                    }
                    break;
                case TRAINING:
                    if (trainingDummy != null) {
                        drawTrainingUI();
                    }
                    break;
            }
            uiManager.drawInGameUI();
        }
    }

    private void drawArcadeUI() {
        batch.begin();
        uiManager.getBodyFont().draw(batch, "ARCADE: " + arcadeMode.getCurrentOpponentNumber() + "/" + arcadeMode.getTotalOpponents(), 20, 470);
        uiManager.getBodyFont().draw(batch, "SCORE: " + arcadeMode.getScore(), 20, 450);
        if (arcadeMode.isBossRound()) {
            uiManager.getBodyFont().setColor(1f, 0.5f, 0f, 1f);
            uiManager.getBodyFont().draw(batch, "BOSS FIGHT!", 350, 470);
            uiManager.getBodyFont().setColor(1f, 1f, 1f, 1f);
        }
        batch.end();
    }

    private void drawTrainingUI() {
        batch.begin();
        uiManager.getBodyFont().draw(batch, "TRAINING MODE", 20, 470);
        uiManager.getBodyFont().draw(batch, "HITS: " + trainingDummy.getHitCounter(), 20, 450);
        uiManager.getBodyFont().draw(batch, "TOTAL DMG: " + (int)trainingDummy.getTotalDamageTaken(), 20, 430);
        uiManager.getBodyFont().draw(batch, "DPS: " + String.format("%.1f", trainingDummy.getDPS()), 20, 410);

        // Tips for training mode
        uiManager.getBodyFont().setColor(0.8f, 0.8f, 0.8f, 1f);
        uiManager.getBodyFont().draw(batch, "Tips:", 20, 370);
        uiManager.getBodyFont().draw(batch, "- Practice combos to increase damage", 20, 350);
        uiManager.getBodyFont().draw(batch, "- Use Kamehameha for big hits", 20, 330);
        uiManager.getBodyFont().draw(batch, "- Switch weapons to try different attacks", 20, 310);
        uiManager.getBodyFont().setColor(1f, 1f, 1f, 1f);
        batch.end();
    }

    private void drawShadows() {
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        drawShadowForPlayer(player1);

        if (currentGameMode == GameMode.VERSUS) {
            drawShadowForPlayer(player2);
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
        if (backgroundTexture != null) {
            float bgAspectRatio = (float) backgroundTexture.getWidth() / backgroundTexture.getHeight();
            float bgHeight = 800f / bgAspectRatio;
            float bgY = (480f - bgHeight) / 2f;
            batch.draw(backgroundTexture, 0f, bgY, 800f, bgHeight);
        }
        if (groundTexture != null && !showModeSelection) {
            for (int i = 0; i < 800; i += 64) {
                batch.draw(groundTexture, i, 80, 64, 20);
            }
        }
        batch.end();

        if (!showModeSelection) {
            shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
            shapeRenderer.setColor(0.2f, 0.4f, 0.1f, 1f);
            shapeRenderer.rect(0f, 80f, 800f, 5f);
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
        soundManager.playSpecial();
    }

    public void startKamehamehaCharge() {
        if (player1.isGrounded()) {
            player1.startKamehamehaCharge();
        }
    }

    public void releaseKamehameha() {
        player1.releaseKamehameha();
        if (player1.isThrowingKamehameha()) {
            soundManager.playSpecial();
            specialCharge = 0f;
            specialCooldown = 10f;
        }
    }

    private void fixedUpdate(float dt) {
        gameTimer += dt;
        // NEW: Update damage numbers
        StickPlayer.updateDamageNumbers(dt);
        // Emergency state reset
        if (player1 instanceof EnhancedStickPlayer) {
            ((EnhancedStickPlayer)player1).clearStuckStates();
        }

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
        if (player2 instanceof EnhancedStickPlayer) {
            ((EnhancedStickPlayer)player2).clearStuckStates();
        }
        player2.update(dt, player1);
    }

    private void updateArcadeMode(float dt) {
        if (arcadeMode != null) {
            EnhancedStickPlayer opponent = arcadeMode.getCurrentOpponent();
            if (opponent != null) {
                if (opponent instanceof EnhancedStickPlayer) {
                    ((EnhancedStickPlayer)opponent).clearStuckStates();
                }
                opponent.update(dt, player1);

                // Check if opponent defeated
                if (opponent.getHealth() <= 0) {
                    if (arcadeMode.isArcadeComplete()) {
                        gameOver = true;
                        gameOverMessage = "ARCADE COMPLETE! Score: " + arcadeMode.getScore();
                        soundManager.playGameOver();
                    } else {
                        arcadeMode.advanceToNextOpponent();
                        // Reset player position and heal slightly
                        player1.getPosition().set(200f, 100f);
                        player1.takeDamage(-50); // Heal 50
                    }
                }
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
        batch.begin();

        SurvivalMode survival = survivalMode;
        if (survival != null) {
            // Wave info with boss indicator
            if (survival.isBossWave()) {
                uiManager.getBodyFont().setColor(1f, 0.5f, 0f, 1f);
                uiManager.getBodyFont().draw(batch, "BOSS WAVE: " + survival.getCurrentWave(), 20, 470);
                uiManager.getBodyFont().setColor(1f, 1f, 1f, 1f);
            } else {
                uiManager.getBodyFont().draw(batch, "WAVE: " + survival.getCurrentWave(), 20, 470);
            }

            uiManager.getBodyFont().draw(batch, "SCORE: " + survival.getScore(), 20, 450);
            uiManager.getBodyFont().draw(batch, "KILLS: " + survival.getEnemiesDefeated(), 20, 430);
            uiManager.getBodyFont().draw(batch, "ENEMIES: " + survival.getEnemiesRemaining(), 20, 410);

            // Difficulty indicator
            uiManager.getBodyFont().draw(batch,
                "DIFFICULTY: " + String.format("%.1f", survival.getDifficultyMultiplier()) + "x",
                20, 390);

            if (survival.isBetweenWaves()) {
                uiManager.getBodyFont().setColor(0f, 1f, 0f, 1f);
                uiManager.getBodyFont().draw(batch,
                    "NEXT WAVE: " + String.format("%.1f", survival.getWaveTimer()),
                    350, 470);
                uiManager.getBodyFont().setColor(1f, 1f, 1f, 1f);
            }
        }

        batch.end();
    }

    private void updateSurvivalMode(float dt) {
        if (survivalMode != null) {
            survivalMode.update(dt, powerUps, player1.getPosition());

            // Update all active enemies
            for (EnhancedStickPlayer enemy : survivalMode.getActiveEnemies()) {
                if (enemy instanceof EnhancedStickPlayer) {
                    ((EnhancedStickPlayer)enemy).clearStuckStates();
                }
                enemy.update(dt, player1);

                // Check if enemy defeated
                if (enemy.getHealth() <= 0) {
                    survivalMode.registerEnemyDefeat();
                }
            }
        }
    }

    private StickPlayer getCurrentOpponent() {
        switch (currentGameMode) {
            case VERSUS:
                return player2;
            case ARCADE:
                return arcadeMode != null ? arcadeMode.getCurrentOpponent() : player2;
            case SURVIVAL:
                // For survival, return first active enemy or player2 as fallback
                if (survivalMode != null && !survivalMode.getActiveEnemies().isEmpty()) {
                    return survivalMode.getActiveEnemies().get(0);
                }
                return player2;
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

        if (specialCooldown <= 0f && specialCharge < 100f) {
            specialCharge += dt * 20f;
            if (specialCharge > 100f) specialCharge = 100f;
        }
    }

    private void updatePowerUps(float dt) {
        // Power-up spawning (only in versus and survival)
        if (currentGameMode != GameMode.ARCADE && currentGameMode != GameMode.TRAINING) {
            powerUpSpawnTimer += dt;
            if (powerUpSpawnTimer >= POWER_UP_SPAWN_TIME && powerUps.size() < 3) {
                spawnPowerUp();
                powerUpSpawnTimer = 0f;
            }
        }

        // Update power-ups
        for (PowerUp powerUp : powerUps) {
            powerUp.update(dt);
            if (powerUp.checkCollision(player1)) {
                soundManager.playSpecial();
                applyPowerUpEffect(player1, powerUp.getType());
            }
            if (currentGameMode == GameMode.VERSUS) {
                if (powerUp.checkCollision(player2)) {
                    applyPowerUpEffect(player2, powerUp.getType());
                }
            }
        }

        // Remove inactive power-ups - FIXED for API 23
        Iterator<PowerUp> powerUpIterator = powerUps.iterator();
        while (powerUpIterator.hasNext()) {
            PowerUp powerUp = powerUpIterator.next();
            if (!powerUp.isActive()) {
                powerUpIterator.remove();
            }
        }
    }

    private void applyPowerUpEffect(StickPlayer player, PowerUp.Type type) {
        if (player instanceof EnhancedStickPlayer) {
            EnhancedStickPlayer enhancedPlayer = (EnhancedStickPlayer) player;

            switch (type) {
                case HEALTH:
                    enhancedPlayer.takeDamage(-50);
                    break;
                case DAMAGE:
                    enhancedPlayer.setDamageMultiplier(1.5f);
                    break;
                case SPEED:
                    enhancedPlayer.setSpeedMultiplier(1.5f);
                    break;
                case WEAPON:
                    enhancedPlayer.switchWeapon();
                    break;
            }
        }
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

                    if (player1 instanceof EnhancedStickPlayer) {
                        ((EnhancedStickPlayer)player1).registerHit();
                    }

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

            if (player1 instanceof EnhancedStickPlayer) {
                ((EnhancedStickPlayer)player1).registerHit();
            }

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
                updateArcadeAI();
                break;
            case SURVIVAL:
                updateSurvivalAI();
                break;
            case TRAINING:
                // No AI updates for training dummy - it's passive
                break;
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

            if (player2 instanceof EnhancedStickPlayer) {
                ((EnhancedStickPlayer)player2).registerHit();
            }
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

                    if (opponent instanceof EnhancedStickPlayer) {
                        ((EnhancedStickPlayer)opponent).registerHit();
                    }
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

                    if (enemy instanceof EnhancedStickPlayer) {
                        ((EnhancedStickPlayer)enemy).registerHit();
                    }
                }
            }
        }
    }

    private void initializePlayers() {
        player1 = new EnhancedStickPlayer(new Vector2(200f, 100f), true, 200);
        player2 = new EnhancedStickPlayer(new Vector2(600f, 100f), false, 200);
        trainingDummy = new TrainingDummy(new Vector2(600f, 100f), false, 500);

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

        // Dark overlay
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        shapeRenderer.setColor(0f, 0f, 0f, 0.8f);
        shapeRenderer.rect(0f, 0f, 800f, 480f);
        shapeRenderer.end();

        // Draw mode selection buttons
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);

        // Versus button
        shapeRenderer.setColor(0.2f, 0.4f, 0.8f, 1f);
        shapeRenderer.rect(versusButton.x, versusButton.y, versusButton.width, versusButton.height);

        // Arcade button
        shapeRenderer.setColor(0.8f, 0.4f, 0.2f, 1f);
        shapeRenderer.rect(arcadeButton.x, arcadeButton.y, arcadeButton.width, arcadeButton.height);

        // Survival button
        shapeRenderer.setColor(0.2f, 0.8f, 0.4f, 1f);
        shapeRenderer.rect(survivalButton.x, survivalButton.y, survivalButton.width, survivalButton.height);

        // TRAINING button
        shapeRenderer.setColor(0.5f, 0.5f, 1f, 1f);
        shapeRenderer.rect(trainingButton.x, trainingButton.y, trainingButton.width, trainingButton.height);

        shapeRenderer.end();

        // Draw borders
        shapeRenderer.begin(ShapeRenderer.ShapeType.Line);
        shapeRenderer.setColor(1f, 1f, 1f, 1f);
        shapeRenderer.rect(versusButton.x, versusButton.y, versusButton.width, versusButton.height);
        shapeRenderer.rect(arcadeButton.x, arcadeButton.y, arcadeButton.width, arcadeButton.height);
        shapeRenderer.rect(survivalButton.x, survivalButton.y, survivalButton.width, survivalButton.height);
        shapeRenderer.rect(trainingButton.x, trainingButton.y, trainingButton.width, trainingButton.height);
        shapeRenderer.end();

        // Draw text
        batch.begin();

        // Title
        uiManager.getTitleFont().draw(batch, "SELECT GAME MODE", 250f, 420f);

        // Button labels
        uiManager.getBodyFont().draw(batch, "1v1 VERSUS", versusButton.x + 100f, versusButton.y + 35f);
        uiManager.getBodyFont().draw(batch, "ARCADE MODE", arcadeButton.x + 100f, arcadeButton.y + 35f);
        uiManager.getBodyFont().draw(batch, "SURVIVAL MODE", survivalButton.x + 90f, survivalButton.y + 35f);
        uiManager.getBodyFont().draw(batch, "TRAINING MODE", trainingButton.x + 90f, trainingButton.y + 35f);

        // Descriptions
        uiManager.getBodyFont().setColor(0.8f, 0.8f, 0.8f, 1f);
        uiManager.getBodyFont().draw(batch, "Classic 1v1 combat", versusButton.x + 80f, versusButton.y + 15f);
        uiManager.getBodyFont().draw(batch, "8 AI opponents + boss fights", arcadeButton.x + 50f, arcadeButton.y + 15f);
        uiManager.getBodyFont().draw(batch, "Endless waves with power-ups", survivalButton.x + 50f, survivalButton.y + 15f);
        uiManager.getBodyFont().draw(batch, "Practice combos on training dummy", trainingButton.x + 50f, trainingButton.y + 15f);
        uiManager.getBodyFont().setColor(1f, 1f, 1f, 1f);

        batch.end();
    }

    // UPDATED: Handle training button touch
    private void startGameMode(GameMode mode) {
        currentGameMode = mode;
        showModeSelection = false;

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
    }

    // UPDATED: Handle mode selection touches including training button
    public boolean handleModeSelectionTouch(Vector3 touchPos) {
        if (versusButton.contains(touchPos.x, touchPos.y)) {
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
        Vector3 touchPos = getCamera().unproject(new Vector3(screenX, screenY, 0));

        if (showModeSelection) {
            return handleModeSelectionTouch(touchPos);
        }
        if (gameOver) {
            return handleGameOverTouch(touchPos);
        }
        if (showSettings) {
            return handleSettingsTouch(touchPos);
        }
        if (getSettingsButton().contains(touchPos.x, touchPos.y)) {
            openSettings();
            return true;
        }
        return false;
    }

    public boolean handleGameOverTouch(Vector3 touchPos) {
        if (uiManager.getRestartButtonGameOver().contains(touchPos.x, touchPos.y)) {
            showModeSelection = true;
            gameOver = false;
            return true;
        }
        return false;
    }

    public boolean handleSettingsTouch(Vector3 touchPos) {
        if (uiManager.getCloseSettingsButton().contains(touchPos.x, touchPos.y)) {
            showSettings = false;
            adjustingMusic = false;
            adjustingSfx = false;
            return true;
        }
        if (uiManager.getMusicSlider().contains(touchPos.x, touchPos.y)) {
            adjustingMusic = true;
            updateMusicVolume(touchPos.x);
            return true;
        }
        if (uiManager.getSfxSlider().contains(touchPos.x, touchPos.y)) {
            adjustingSfx = true;
            updateSfxVolume(touchPos.x);
            return true;
        }
        if (uiManager.getRestartButtonSettings().contains(touchPos.x, touchPos.y)) {
            resetGame();
            showSettings = false;
            return true;
        }
        if (uiManager.getQuitButton().contains(touchPos.x, touchPos.y)) {
            showModeSelection = true;
            showSettings = false;
            return true;
        }
        return true;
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
        player1.stopCrouch();
    }

    public void openSettings() {
        showSettings = true;
    }

    private void resetGame() {
        player1 = new EnhancedStickPlayer(new Vector2(200f, 100f), true, 200);

        // Reset player stats
        player1.setBaseHealth(200);
        player1.setDamageMultiplier(1.0f);
        player1.setSpeedMultiplier(1.0f);
        player1.switchWeapon();

        // Reset versus opponent
        player2 = new EnhancedStickPlayer(new Vector2(600f, 100f), false, 200);
        player2.setBaseHealth(200);
        player2.setDamageMultiplier(1.0f);
        player2.setSpeedMultiplier(0.9f);

        // Reset training dummy
        if (trainingDummy != null) {
            trainingDummy.resetDummy();
        }

        // Reset arcade and survival modes
        if (arcadeMode != null) {
            arcadeMode = new ArcadeMode();
        }
        if (survivalMode != null) {
            survivalMode = new SurvivalMode();
        }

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
    public ShapeRenderer getShapeRenderer() { return shapeRenderer; }
    public SpriteBatch getBatch() { return batch; }
    public InputManager getInputManager() { return inputManager; }
    public UIManager getUIManager() { return uiManager; }
    public com.badlogic.gdx.math.Rectangle getSettingsButton() { return uiManager.getSettingsButton(); }

    public StickPlayer getPlayer1() { return player1; }
    public StickPlayer getPlayer2() { return player2; }
    public boolean isGameOver() { return gameOver; }
    public boolean isSettingsOpen() { return showSettings; }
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
        camera.setToOrtho(false, 800, 480);
    }

    @Override
    public void show() { }

    @Override
    public void pause() {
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
        try { shapeRenderer.dispose(); } catch (Throwable t) { Gdx.app.error("GameScreen", "shapeRenderer dispose: " + t.getMessage()); }
        try { soundManager.dispose(); } catch (Throwable t) { Gdx.app.error("GameScreen", "soundManager dispose: " + t.getMessage()); }
        try { uiManager.dispose(); } catch (Throwable t) { Gdx.app.error("GameScreen", "uiManager dispose: " + t.getMessage()); }
        try {
            if (backgroundTexture != null) { backgroundTexture.dispose(); backgroundTexture = null; }
            if (groundTexture != null) { groundTexture.dispose(); groundTexture = null; }
        } catch (Throwable t) { Gdx.app.error("GameScreen", "textures dispose: " + t.getMessage()); }
    }
}
