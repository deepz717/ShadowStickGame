package com.example.game;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import org.junit.Test;

public class OnlinePlayerSlotsTest {
    private JsonValue players() {
        // Reverse array order: identity must come from the authoritative slot, not array/local order.
        return new JsonReader().parse("[{\"playerId\":\"id-b\",\"slot\":1,\"gamerTag\":\"BladeB\",\"health\":127,\"x\":600,\"roundWins\":1}," +
            "{\"playerId\":\"id-a\",\"slot\":0,\"gamerTag\":\"BladeA\",\"health\":163,\"x\":200,\"roundWins\":2}]");
    }

    @Test public void bothClientPerspectivesResolveTheSameSlotIdentitiesAndHudData() {
        JsonValue snapshot = players();
        JsonValue slot0 = OnlinePlayerSlots.at(snapshot, 0);
        JsonValue slot1 = OnlinePlayerSlots.at(snapshot, 1);

        assertNotNull(slot0);
        assertNotNull(slot1);
        assertEquals("BladeA", slot0.getString("gamerTag"));
        assertEquals(163, slot0.getInt("health"));
        assertEquals(200, slot0.getInt("x"));
        assertEquals("BladeB", slot1.getString("gamerTag"));
        assertEquals(127, slot1.getInt("health"));
        assertEquals(600, slot1.getInt("x"));

        assertEquals(0, OnlinePlayerSlots.slotOf(snapshot, "id-a"));
        assertEquals("BladeA", OnlinePlayerSlots.local(snapshot, "id-a").getString("gamerTag"));
        assertEquals("BladeB", OnlinePlayerSlots.opponent(snapshot, "id-a").getString("gamerTag"));
        assertEquals(200, OnlinePlayerSlots.local(snapshot, "id-a").getInt("x"));
        assertEquals(600, OnlinePlayerSlots.opponent(snapshot, "id-a").getInt("x"));
        assertEquals(163, OnlinePlayerSlots.local(snapshot, "id-a").getInt("health"));
        assertEquals(127, OnlinePlayerSlots.opponent(snapshot, "id-a").getInt("health"));
        assertEquals(1, OnlinePlayerSlots.slotOf(snapshot, "id-b"));
        assertEquals("BladeB", OnlinePlayerSlots.local(snapshot, "id-b").getString("gamerTag"));
        assertEquals("BladeA", OnlinePlayerSlots.opponent(snapshot, "id-b").getString("gamerTag"));
        assertEquals(600, OnlinePlayerSlots.local(snapshot, "id-b").getInt("x"));
        assertEquals(200, OnlinePlayerSlots.opponent(snapshot, "id-b").getInt("x"));
        assertEquals(127, OnlinePlayerSlots.local(snapshot, "id-b").getInt("health"));
        assertEquals(163, OnlinePlayerSlots.opponent(snapshot, "id-b").getInt("health"));
        assertEquals(2, OnlinePlayerSlots.local(snapshot, "id-a").getInt("roundWins"));
        assertEquals(1, OnlinePlayerSlots.opponent(snapshot, "id-a").getInt("roundWins"));
        assertEquals(1, OnlinePlayerSlots.local(snapshot, "id-b").getInt("roundWins"));
        assertEquals(2, OnlinePlayerSlots.opponent(snapshot, "id-b").getInt("roundWins"));
    }

    @Test public void unknownIdentityDoesNotFallBackToTheOtherSlot() {
        JsonValue snapshot = players();
        assertEquals(-1, OnlinePlayerSlots.slotOf(snapshot, "unknown"));
        assertEquals(null, OnlinePlayerSlots.local(snapshot, "unknown"));
        assertEquals(null, OnlinePlayerSlots.opponent(snapshot, "unknown"));
        assertEquals(null, OnlinePlayerSlots.at(snapshot, 2));
    }

    @Test public void fighterAppearanceIsStableWhenLocalPerspectiveChanges() {
        StickPlayer clientALocal = new StickPlayer(new Vector2(200, 100), true, 200);
        StickPlayer clientARemote = new StickPlayer(new Vector2(600, 100), false, 200);
        clientALocal.setOnlineSlotAppearance(0);
        clientARemote.setOnlineSlotAppearance(1);

        StickPlayer clientBLocal = new StickPlayer(new Vector2(600, 100), true, 200);
        StickPlayer clientBRemote = new StickPlayer(new Vector2(200, 100), false, 200);
        clientBLocal.setOnlineSlotAppearance(1);
        clientBRemote.setOnlineSlotAppearance(0);

        assertTrue(clientALocal.isPlayer1);
        assertFalse(clientARemote.isPlayer1);
        assertFalse(clientBLocal.isPlayer1);
        assertTrue(clientBRemote.isPlayer1);
    }
}
