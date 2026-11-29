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
        if (Gdx.app != null) Gdx.app.log("Main", "Game created, GameScreen set");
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
    }

    @Override
    public void pause() {
        super.pause();
    }

    @Override
    public void resume() {
        super.resume();
    }

    @Override
    public void dispose() {
        // Game.dispose() disposes the active screen; screen resources must be released
        // before the shared SpriteBatch is disposed.
        try {
            super.dispose();
        } finally {
            if (batch != null) {
                batch.dispose();
                batch = null;
            }
            gameScreen = null;
        }

        if (Gdx.app != null) Gdx.app.log("Main", "Disposed Main resources");
    }
}
