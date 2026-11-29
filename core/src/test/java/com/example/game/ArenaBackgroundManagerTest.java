package com.example.game;

import org.junit.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import static org.junit.Assert.*;

public class ArenaBackgroundManagerTest {
    @Test public void allTenIdsMapToDistinctExistingLandscapeImages() throws Exception {
        Set<String> paths = new HashSet<>();
        Set<String> names = new HashSet<>();
        Set<String> hashes = new HashSet<>();
        for (int id = 0; id < ArenaBackgroundManager.ARENA_COUNT; id++) {
            String path = ArenaBackgroundManager.getAssetPath(id);
            assertTrue("duplicate path for ID " + id, paths.add(path));
            assertTrue("duplicate name for ID " + id, names.add(ArenaBackgroundManager.getArenaName(id)));
            File file = new File("../assets/" + path.replace('/', File.separatorChar));
            assertTrue("missing arena asset: " + file.getAbsolutePath(), file.isFile());
            BufferedImage image = ImageIO.read(file);
            assertNotNull("unreadable arena image: " + path, image);
            assertEquals(1600, image.getWidth());
            assertEquals(900, image.getHeight());
            assertTrue("arena image is not landscape: " + path, image.getWidth() > image.getHeight());
            assertTrue("duplicate image content for " + path, hashes.add(sha256(file)));
            image.flush();
        }
        assertEquals(ArenaBackgroundManager.ARENA_COUNT, paths.size());
    }

    @Test public void missingImageUsesExplicitFallbackResolution() {
        assertEquals("backgrounds/arenas/sky_fortress.jpg",
            ArenaBackgroundManager.resolveAssetPath(7, true));
        assertEquals("backgrounds/arena.png", ArenaBackgroundManager.resolveAssetPath(7, false));
    }

    @Test public void sameMatchArenaIsStableAndRandomSelectionCanChangeForNextMatch() {
        assertFalse(ArenaBackgroundManager.shouldSelectId(4, 4));
        assertTrue(ArenaBackgroundManager.shouldSelectId(4, 5));
        Random random = new Random(20261110L);
        int previous = -1;
        boolean changed = false;
        for (int match = 0; match < 100; match++) {
            int next = ArenaBackgroundManager.chooseRandomId(previous, random);
            assertTrue(next >= 0 && next < ArenaBackgroundManager.ARENA_COUNT);
            if (previous >= 0) {
                assertNotEquals("new match repeated the previous arena", previous, next);
                changed |= next != previous;
            }
            previous = next;
        }
        assertTrue(changed);
    }

    private static String sha256(File file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (java.io.InputStream in = new java.io.FileInputStream(file)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) >= 0) digest.update(buffer, 0, read);
        }
        StringBuilder out = new StringBuilder();
        for (byte value : digest.digest()) out.append(String.format("%02x", value));
        return out.toString();
    }
}
