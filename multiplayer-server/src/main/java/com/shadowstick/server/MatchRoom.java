package com.shadowstick.server;

import com.google.gson.JsonObject;
import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Map;

final class MatchRoom {
    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    final String id;
    final String inviteCode;
    private final Map<String, Long> disconnectedAt = new HashMap<>();
    private boolean forfeitApplied;
    private AuthoritativeMatch match;
    private String waitingPlayer;
    private String waitingTag;

    MatchRoom(String id, String inviteCode, String owner, String ownerTag) {
        this.id = id;
        this.inviteCode = inviteCode;
        this.waitingPlayer = owner;
        this.waitingTag = ownerTag;
    }

    synchronized boolean isWaiting() { return match == null && waitingPlayer != null; }
    synchronized boolean hasPlayer(String playerId) {
        return playerId != null && (playerId.equals(waitingPlayer) || match != null && match.contains(playerId));
    }
    synchronized boolean join(String playerId, String gamerTag, long now) {
        if (match != null || waitingPlayer == null || playerId.equals(waitingPlayer)) return false;
        match = new AuthoritativeMatch(waitingPlayer, waitingTag, playerId, gamerTag, now);
        waitingPlayer = null;
        waitingTag = null;
        return true;
    }
    synchronized boolean input(String playerId, JsonObject message, long now) {
        return match != null && match.acceptInput(playerId, message, now);
    }
    synchronized void tick(long now, double dt) {
        if (match != null) {
            match.tick(now, dt);
            if (!forfeitApplied) {
                for (Map.Entry<String, Long> e : disconnectedAt.entrySet()) {
                    if (now - e.getValue() > GameHub.RECONNECT_GRACE_MS) {
                        match.forfeit(e.getKey());
                        forfeitApplied = true;
                        break;
                    }
                }
            }
        }
    }
    synchronized String phase() { return match == null ? "WAITING" : match.phase(); }
    synchronized String playerAt(int slot) {
        if (match == null) return slot == 0 ? waitingPlayer : null;
        JsonObject snapshot = match.snapshot("", id, inviteCode, 0);
        return snapshot.getAsJsonArray("players").get(slot).getAsJsonObject().get("playerId").getAsString();
    }
    synchronized JsonObject snapshot(String playerId, long now) {
        if (match != null) return match.snapshot(playerId, id, inviteCode, now);
        JsonObject message = new JsonObject();
        message.addProperty("type", "state"); message.addProperty("roomId", id);
        message.addProperty("inviteCode", inviteCode); message.addProperty("phase", "WAITING");
        message.addProperty("viewerPlayerId", playerId);
        return message;
    }
    synchronized void disconnect(String playerId, long now) {
        if (hasPlayer(playerId)) {
            disconnectedAt.put(playerId, now);
            if (match != null) match.setConnected(playerId, false);
        }
    }
    synchronized void leave(String playerId, long now) {
        if (!hasPlayer(playerId)) return;
        if (match == null) { waitingPlayer = null; waitingTag = null; return; }
        disconnectedAt.put(playerId, now);
        match.setConnected(playerId, false);
        match.forfeit(playerId);
    }
    synchronized boolean reconnect(String playerId) {
        boolean reconnected = disconnectedAt.remove(playerId) != null;
        if (reconnected && match != null) match.setConnected(playerId, true);
        return reconnected;
    }
    synchronized boolean disconnectedTooLong(long now, long graceMillis) {
        return disconnectedAt.values().stream().anyMatch(at -> now - at > graceMillis);
    }
    synchronized boolean isEmpty() { return match == null && waitingPlayer == null; }

    static String inviteCode(SecureRandom random) {
        StringBuilder code = new StringBuilder(6);
        for (int i = 0; i < 6; i++) code.append(CODE_CHARS.charAt(random.nextInt(CODE_CHARS.length())));
        return code.toString();
    }
}
