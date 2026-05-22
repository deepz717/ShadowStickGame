package com.example.game;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/**
 * Minimal main application class that:
 * - owns a single SpriteBatch shared across screens
 * - creates and sets the primary GameScreen
 * - properly disposes resources on shutdown
 */
public class Main extends Game {
    public SpriteBatch batch;
    public GameScreen gameScreen;

    @Override
    public void create() {
        // Create the shared SpriteBatch. Keep it alive for the app lifetime.
        batch = new SpriteBatch();

        // Create and set the game screen
        gameScreen = new GameScreen(this);
        setScreen(gameScreen);

        // Optionally adjust log level in debug builds:
        Gdx.app.log("Main", "Game created, GameScreen set");
    }

    @Override
    public void render() {
        // Rely on the active screen's render() via super.render()
        super.render();
    }

    @Override
    public void resize(int width, int height) {
        // Forward resize to the active screen (super does this, but explicit can be helpful)
        super.resize(width, height);
        if (gameScreen != null) gameScreen.resize(width, height);
    }

    @Override
    public void pause() {
        super.pause();
        if (gameScreen != null) gameScreen.pause();
    }

    @Override
    public void resume() {
        super.resume();
        if (gameScreen != null) gameScreen.resume();
    }

    @Override
    public void dispose() {
        // Dispose shared resources first then screens to avoid using freed resources.
        try {
            if (batch != null) {
                batch.dispose();
                batch = null;
            }
        } catch (Throwable t) {
            Gdx.app.error("Main", "Error disposing batch: " + t.getMessage());
        }

        try {
            if (gameScreen != null) {
                gameScreen.dispose();
                gameScreen = null;
            }
        } catch (Throwable t) {
            Gdx.app.error("Main", "Error disposing gameScreen: " + t.getMessage());
        }

        Gdx.app.log("Main", "Disposed Main resources");
    }
}
