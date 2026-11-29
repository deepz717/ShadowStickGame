package com.example.game;

import com.badlogic.gdx.assets.AssetManager;
import com.badlogic.gdx.graphics.Texture;
import java.util.Random;
import java.util.HashSet;
import java.util.Set;

/** Owns and switches cached arena textures. Only the selected arena is kept resident. */
public final class ArenaBackgroundManager implements AutoCloseable {
    public static final int ARENA_COUNT = 10;
    private static final String[] NAMES = {
        "Samurai Dojo", "Cyberpunk City", "Ancient Temple", "Volcanic Battlefield", "Frozen Battlefield",
        "Desert Colosseum", "Haunted Forest", "Sky Fortress", "Industrial Factory", "Mystic Realm"
    };
    private static final String[] FILES = {
        "backgrounds/arenas/samurai_dojo.jpg", "backgrounds/arenas/cyberpunk_neon_city.jpg",
        "backgrounds/arenas/ancient_temple_ruins.jpg", "backgrounds/arenas/volcanic_battlefield.jpg",
        "backgrounds/arenas/snowy_mountain.jpg", "backgrounds/arenas/desert_warrior.jpg",
        "backgrounds/arenas/haunted_forest.jpg", "backgrounds/arenas/sky_fortress.jpg",
        "backgrounds/arenas/industrial_factory.jpg", "backgrounds/arenas/mystic_realm.jpg"
    };
    private final AssetManager assets = new AssetManager();
    private final Random random = new Random();
    private final Set<String> staleLoads = new HashSet<>();
    private final Set<String> missingPathsLogged = new HashSet<>();
    private final String fallbackPath = "backgrounds/arena.png";
    private String currentPath;
    private String activePath;
    private int currentId = -1;
    private int previousRandomId = -1;
    private boolean disposed;

    public ArenaBackgroundManager() {
        loadTexture(fallbackPath);
        assets.finishLoadingAsset(fallbackPath);
        currentPath = fallbackPath;
        activePath = fallbackPath;
    }

    public void selectRandom() {
        int selected = chooseRandomId(previousRandomId, random);
        previousRandomId = selected;
        select(selected);
    }

    public void select(int id) {
        if (disposed) return;
        int safeId = Math.max(0, Math.min(ARENA_COUNT - 1, id));
        String requestedPath = FILES[safeId];
        if (!shouldSelectId(currentId, safeId)) return;
        currentId = safeId;
        previousRandomId = safeId;
        boolean exists = com.badlogic.gdx.Gdx.files.internal(requestedPath).exists();
        String path = resolveAssetPath(safeId, exists);
        if (!exists) {
            if (missingPathsLogged.add(requestedPath) && com.badlogic.gdx.Gdx.app != null) {
                com.badlogic.gdx.Gdx.app.error("ArenaBackgroundManager",
                    "Missing arena asset for ID " + safeId + " (" + requestedPath + "); rendering " + fallbackPath);
            }
            if (!currentPath.equals(activePath) && !currentPath.equals(fallbackPath)) staleLoads.add(currentPath);
            currentPath = fallbackPath;
            return;
        }
        if (!currentPath.equals(activePath) && !currentPath.equals(fallbackPath)) staleLoads.add(currentPath);
        if (!assets.isLoaded(path, Texture.class)) loadTexture(path);
        currentPath = path;
    }

    private void loadTexture(String path) {
        com.badlogic.gdx.assets.loaders.TextureLoader.TextureParameter parameter =
            new com.badlogic.gdx.assets.loaders.TextureLoader.TextureParameter();
        parameter.minFilter = Texture.TextureFilter.Linear;
        parameter.magFilter = Texture.TextureFilter.Linear;
        assets.load(path, Texture.class, parameter);
    }

    public Texture updateAndGet() {
        if (!disposed) assets.update();
        if (disposed) return null;
        staleLoads.removeIf(path -> {
            if (!assets.isLoaded(path, Texture.class)) return false;
            assets.unload(path);
            return true;
        });
        if (assets.isLoaded(currentPath, Texture.class) && !currentPath.equals(activePath)) {
            String old = activePath;
            activePath = currentPath;
            if (!old.equals(fallbackPath) && assets.isLoaded(old, Texture.class)) assets.unload(old);
        }
        return assets.isLoaded(activePath, Texture.class) ? assets.get(activePath, Texture.class) : assets.get(fallbackPath, Texture.class);
    }

    public static int normalizeId(int id) { return Math.max(0, Math.min(ARENA_COUNT - 1, id)); }
    public static String getAssetPath(int id) { return FILES[normalizeId(id)]; }
    public static String getArenaName(int id) { return NAMES[normalizeId(id)]; }
    public static boolean shouldSelectId(int currentId, int requestedId) { return currentId != normalizeId(requestedId); }
    public static String resolveAssetPath(int id, boolean exists) { return exists ? getAssetPath(id) : "backgrounds/arena.png"; }
    static int chooseRandomId(int previousId, Random random) {
        if (previousId < 0 || previousId >= ARENA_COUNT) return random.nextInt(ARENA_COUNT);
        int selected = random.nextInt(ARENA_COUNT - 1);
        return selected >= previousId ? selected + 1 : selected;
    }
    public String getName(int id) { return getArenaName(id); }
    public boolean hasAsset(int id) { return com.badlogic.gdx.Gdx.files.internal(getAssetPath(id)).exists(); }
    public String getCurrentName() { return getName(Math.max(0, currentId)); }
    public int getCurrentId() { return currentId; }
    public int nextPreviewId(int amount) { return (Math.max(0, currentId) + amount + ARENA_COUNT) % ARENA_COUNT; }
    public String getCurrentPath() { return currentPath; }

    @Override public void close() {
        if (disposed) return;
        disposed = true;
        assets.dispose();
    }
}
