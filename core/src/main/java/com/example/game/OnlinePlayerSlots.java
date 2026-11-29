package com.example.game;

import com.badlogic.gdx.utils.JsonValue;

/** Resolves online player identity exclusively from server-assigned slots and IDs. */
public final class OnlinePlayerSlots {
    private OnlinePlayerSlots() { }

    public static JsonValue at(JsonValue players, int slot) {
        if (players == null || !players.isArray() || slot < 0 || slot > 1) return null;
        for (JsonValue player : players) if (player.getInt("slot", -1) == slot) return player;
        return null;
    }

    public static int slotOf(JsonValue players, String playerId) {
        if (players == null || !players.isArray() || playerId == null || playerId.isEmpty()) return -1;
        for (JsonValue player : players) {
            if (playerId.equals(player.getString("playerId", ""))) {
                int slot = player.getInt("slot", -1);
                return slot == 0 || slot == 1 ? slot : -1;
            }
        }
        return -1;
    }

    public static JsonValue local(JsonValue players, String localPlayerId) {
        int slot = slotOf(players, localPlayerId);
        return slot < 0 ? null : at(players, slot);
    }

    public static JsonValue opponent(JsonValue players, String localPlayerId) {
        int localSlot = slotOf(players, localPlayerId);
        return localSlot < 0 ? null : at(players, 1 - localSlot);
    }
}
