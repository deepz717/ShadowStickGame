
package com.example.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;

/**
 * Robust SoundManager:
 * - Defensive loading (checks files exist)
 * - Lazy-safe play methods (no NPEs)
 * - Centralized volume control and enable/disable flags
 * - Clear dispose semantics
 */
public class SoundManager {
    // Sound effects (may be null if files missing)
    private Sound hitSound;
    private Sound jumpSound;
    private Sound attackSound;
    private Sound specialSound;
    private Sound gameOverSound;

    // Background music (single track)
    private Music backgroundMusic;

    // Volume controls (0..1)
    private float musicVolume = 0.5f;
    private float sfxVolume = 0.7f;

    // Feature flags
    private boolean soundsEnabled = true;
    private boolean musicEnabled = true;

    // Loaded flag for diagnostics
    private boolean loaded = false;

    public SoundManager() {
        loadAll();
    }

    // Load audio assets with file existence checks. Safe to call multiple times.
    private void loadAll() {
        if (loaded) return;

        try {
            hitSound = safeLoadSound("sounds/hit.wav");
            jumpSound = safeLoadSound("sounds/jump.wav");
            attackSound = safeLoadSound("sounds/attack.wav");
            specialSound = safeLoadSound("sounds/special.wav");
            gameOverSound = safeLoadSound("sounds/gameover.wav");

            backgroundMusic = safeLoadMusic("sounds/background.mp3");
            if (backgroundMusic != null) {
                backgroundMusic.setLooping(true);
                backgroundMusic.setVolume(musicVolume);
            }

            loaded = true;
            // Debug print kept minimal
            Gdx.app.log("SoundManager", "Audio load finished (some files may be missing)");
        } catch (Exception e) {
            // Very defensive: don't crash if audio system fails
            Gdx.app.error("SoundManager", "Exception while loading audio: " + e.getMessage());
            // Ensure partial state is ok and dispose later will be safe
        }
    }

    // Helper: tries to load a short Sound; returns null if missing or fails.
    private Sound safeLoadSound(String internalPath) {
        try {
            if (Gdx.files.internal(internalPath).exists()) {
                return Gdx.audio.newSound(Gdx.files.internal(internalPath));
            } else {
                Gdx.app.log("SoundManager", "Sound missing: " + internalPath);
            }
        } catch (Throwable t) {
            Gdx.app.error("SoundManager", "Failed loading sound " + internalPath + " : " + t.getMessage());
        }
        return null;
    }

    // Helper: tries to load Music; returns null if missing or fails.
    private Music safeLoadMusic(String internalPath) {
        try {
            if (Gdx.files.internal(internalPath).exists()) {
                return Gdx.audio.newMusic(Gdx.files.internal(internalPath));
            } else {
                Gdx.app.log("SoundManager", "Music missing: " + internalPath);
            }
        } catch (Throwable t) {
            Gdx.app.error("SoundManager", "Failed loading music " + internalPath + " : " + t.getMessage());
        }
        return null;
    }

    public void playHit() {
        if (!soundsEnabled || hitSound == null) return;
        try {
            long id = hitSound.play(sfxVolume);
            // stop the sound after 1 second if it's longer (3s file)
            com.badlogic.gdx.utils.Timer.schedule(new com.badlogic.gdx.utils.Timer.Task() {
                @Override
                public void run() {
                    hitSound.stop(id);
                }
            }, 1f); // stop after 1 second
        } catch (Exception e) {
            Gdx.app.error("SoundManager", "playHit failed: " + e.getMessage());
        }
    }

    public void playJump() {
        if (!soundsEnabled || jumpSound == null) return;
        try {
            jumpSound.play(sfxVolume * 0.9f);
        } catch (Throwable t) {
            Gdx.app.error("SoundManager", "playJump failed: " + t.getMessage());
        }
    }

    public void playAttack() {
        if (!soundsEnabled || attackSound == null) return;
        try {
            attackSound.play(sfxVolume);
        } catch (Throwable t) {
            Gdx.app.error("SoundManager", "playAttack failed: " + t.getMessage());
        }
    }

    public void playSpecial() {
        if (!soundsEnabled || specialSound == null) return;
        try {
            specialSound.play(sfxVolume);
        } catch (Throwable t) {
            Gdx.app.error("SoundManager", "playSpecial failed: " + t.getMessage());
        }
    }

    public void playGameOver() {
        if (!soundsEnabled || gameOverSound == null) return;
        try {
            gameOverSound.play(sfxVolume);
        } catch (Throwable t) {
            Gdx.app.error("SoundManager", "playGameOver failed: " + t.getMessage());
        }
    }

    // --- Background music controls ---
    public void startBackgroundMusic() {
        if (!musicEnabled) return;
        if (backgroundMusic == null) return;
        try {
            if (!backgroundMusic.isPlaying()) {
                backgroundMusic.setVolume(musicVolume);
                backgroundMusic.play();
            }
        } catch (Throwable t) {
            Gdx.app.error("SoundManager", "startBackgroundMusic failed: " + t.getMessage());
        }
    }

    public void stopBackgroundMusic() {
        if (backgroundMusic == null) return;
        try {
            if (backgroundMusic.isPlaying()) backgroundMusic.stop();
        } catch (Throwable t) {
            Gdx.app.error("SoundManager", "stopBackgroundMusic failed: " + t.getMessage());
        }
    }

    public void pauseBackgroundMusic() {
        if (backgroundMusic == null) return;
        try {
            if (backgroundMusic.isPlaying()) backgroundMusic.pause();
        } catch (Throwable t) {
            Gdx.app.error("SoundManager", "pauseBackgroundMusic failed: " + t.getMessage());
        }
    }

    public void resumeBackgroundMusic() {
        if (!musicEnabled) return;
        if (backgroundMusic == null) return;
        try {
            if (!backgroundMusic.isPlaying()) backgroundMusic.play();
        } catch (Throwable t) {
            Gdx.app.error("SoundManager", "resumeBackgroundMusic failed: " + t.getMessage());
        }
    }

    // --- Volume and toggle APIs ---
    public void setMusicVolume(float volume) {
        musicVolume = clamp01(volume);
        if (backgroundMusic != null) {
            try {
                backgroundMusic.setVolume(musicVolume);
            } catch (Throwable t) {
                Gdx.app.error("SoundManager", "setMusicVolume failed: " + t.getMessage());
            }
        }
    }

    public void setSoundVolume(float volume) {
        sfxVolume = clamp01(volume);
    }

    public float getMusicVolume() {
        return musicVolume;
    }

    public float getSoundVolume() {
        return sfxVolume;
    }

    public void setSoundsEnabled(boolean enabled) {
        this.soundsEnabled = enabled;
        if (!enabled) stopAllSounds();
    }

    public void setMusicEnabled(boolean enabled) {
        this.musicEnabled = enabled;
        if (!enabled) {
            pauseBackgroundMusic();
        } else {
            // resume only when enabled
            resumeBackgroundMusic();
        }
    }

    public boolean isSoundsEnabled() {
        return soundsEnabled;
    }

    public boolean isMusicEnabled() {
        return musicEnabled;
    }

    // Stop all currently playing SFX (best-effort)
    private void stopAllSounds() {
        try {
            if (hitSound != null) hitSound.stop();
            if (jumpSound != null) jumpSound.stop();
            if (attackSound != null) attackSound.stop();
            if (specialSound != null) specialSound.stop();
            if (gameOverSound != null) gameOverSound.stop();
        } catch (Throwable t) {
            Gdx.app.error("SoundManager", "stopAllSounds failed: " + t.getMessage());
        }
    }

    // Convenience debug/status printer (non-allocating)
    public void printStatus() {
        Gdx.app.log("SoundManager",
            "MusicEnabled=" + musicEnabled +
                " MusicVol=" + (int)(musicVolume * 100) +
                "% SoundsEnabled=" + soundsEnabled +
                " SFXVol=" + (int)(sfxVolume * 100));
    }

    // Dispose everything cleanly; safe to call multiple times.
    public void dispose() {
        try {
            if (hitSound != null) { hitSound.dispose(); hitSound = null; }
            if (jumpSound != null) { jumpSound.dispose(); jumpSound = null; }
            if (attackSound != null) { attackSound.dispose(); attackSound = null; }
            if (specialSound != null) { specialSound.dispose(); specialSound = null; }
            if (gameOverSound != null) { gameOverSound.dispose(); gameOverSound = null; }

            if (backgroundMusic != null) {
                try {
                    if (backgroundMusic.isPlaying()) backgroundMusic.stop();
                } catch (Throwable ignored) {}
                backgroundMusic.dispose();
                backgroundMusic = null;
            }
            loaded = false;
            Gdx.app.log("SoundManager", "Disposed audio resources");
        } catch (Throwable t) {
            Gdx.app.error("SoundManager", "dispose failed: " + t.getMessage());
        }
    }

    // Internal utility
    private float clamp01(float v) {
        if (v <= 0f) return 0f;
        if (v >= 1f) return 1f;
        return v;
    }
}
