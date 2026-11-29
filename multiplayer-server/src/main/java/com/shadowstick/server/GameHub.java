package com.shadowstick.server;

import com.google.gson.JsonObject;
import java.security.SecureRandom;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.Locale;
import java.util.function.Consumer;

/** Thread-safe matchmaking, rooms, reconnection reservations, and snapshot broadcasting. */
final class GameHub {
    static final long RECONNECT_GRACE_MS = 20_000;
    private final SecureRandom random = new SecureRandom();
    private final Map<String, Peer> peers = new HashMap<>();
    private final Map<String, MatchRoom> rooms = new HashMap<>();
    private final Map<String, String> codeToRoom = new HashMap<>();
    private final Map<String, String> tagOwners = new HashMap<>();
    private final Queue<String> matchmaking = new ArrayDeque<>();

    synchronized String connect(Consumer<String> sender, long now) {
        String playerId = UUID.randomUUID().toString();
        Peer peer = new Peer(playerId, UUID.randomUUID().toString(), sender, now);
        peers.put(peer.connectionId, peer);
        send(peer, "connected", "playerId", playerId, "resumeToken", peer.resumeToken);
        return peer.connectionId;
    }

    synchronized void message(String playerId, JsonObject message, long now) {
        Peer peer = peers.get(playerId);
        if (peer == null) return;
        peer.lastSeen = now;
        String type = string(message, "type");
        switch (type) {
            case "quick_match" -> quickMatch(peer, now);
            case "create_room" -> createRoom(peer);
            case "join_room" -> joinRoom(peer, string(message, "inviteCode"), now);
            case "set_username" -> setUsername(peer, string(message, "gamerTag"));
            case "resume" -> resume(peer, string(message, "resumeToken"), now);
            case "input" -> handleInput(peer, message, now);
            case "ping" -> send(peer, "pong", "serverTime", now, "echo", number(message, "sentAt", now));
            case "leave" -> leave(peer, now);
            default -> send(peer, "error", "code", "UNKNOWN_MESSAGE", "message", "Unsupported message type");
        }
    }

    private void quickMatch(Peer peer, long now) {
        if (peer.gamerTag == null) { send(peer, "error", "code", "USERNAME_REQUIRED", "message", "Choose a gamer tag before matchmaking"); return; }
        if (peer.roomId != null) { send(peer, "error", "code", "ALREADY_IN_ROOM", "message", "Leave the current room first"); return; }
        if (peer.queued) { send(peer, "queued", "message", "Waiting for another player"); return; }
        while (!matchmaking.isEmpty()) {
            String waitingId = matchmaking.remove();
            Peer waiting = peers.get(waitingId);
            if (waiting == null || waiting.sender == null || waiting.roomId != null || waiting == peer) continue;
            MatchRoom room = newRoom(waiting.playerId, waiting.gamerTag);
            room.join(peer.playerId, peer.gamerTag, now);
            peer.roomId = waiting.roomId = room.id;
            broadcastRoom(room, now);
            return;
        }
        matchmaking.add(peer.connectionId);
        peer.queued = true;
        send(peer, "queued", "message", "Waiting for another player");
    }

    private void createRoom(Peer peer) {
        if (peer.gamerTag == null) { send(peer, "error", "code", "USERNAME_REQUIRED", "message", "Choose a gamer tag before creating a room"); return; }
        if (peer.roomId != null) { send(peer, "error", "code", "ALREADY_IN_ROOM", "message", "Leave the current room first"); return; }
        MatchRoom room = newRoom(peer.playerId, peer.gamerTag);
        peer.roomId = room.id;
        send(peer, "room_joined", "roomId", room.id, "inviteCode", room.inviteCode,
            "playerId", peer.playerId, "slot", 0, "phase", "WAITING");
    }

    private void joinRoom(Peer peer, String inviteCode, long now) {
        if (peer.gamerTag == null) { send(peer, "error", "code", "USERNAME_REQUIRED", "message", "Choose a gamer tag before joining a room"); return; }
        String roomId = codeToRoom.get(inviteCode.toUpperCase());
        MatchRoom room = roomId == null ? null : rooms.get(roomId);
        if (room == null || !room.isWaiting() || !room.join(peer.playerId, peer.gamerTag, now)) {
            send(peer, "error", "code", "ROOM_UNAVAILABLE", "message", "Invite code is invalid or the room is full"); return;
        }
        if (peer.roomId != null) leave(peer, now);
        peer.roomId = room.id;
        broadcastRoom(room, now);
    }

    private void setUsername(Peer peer, String supplied) {
        if (peer.roomId != null || peer.queued) {
            send(peer, "error", "code", "USERNAME_LOCKED", "message", "Leave matchmaking before changing your gamer tag");
            return;
        }
        String tag = supplied == null ? "" : supplied.trim();
        if (!tag.matches("[A-Za-z0-9_]{3,16}") || tag.matches("(?i)(player|opponent|admin|moderator|shadowstick|system|server)")) {
            send(peer, "error", "code", "INVALID_GAMER_TAG", "message", "Use 3–16 letters, numbers, or underscores; that name may be reserved");
            return;
        }
        String key = tag.toLowerCase(Locale.ROOT);
        String owner = tagOwners.get(key);
        if (owner != null && !owner.equals(peer.playerId)) {
            send(peer, "error", "code", "USERNAME_TAKEN", "message", "That gamer tag is already in use on this server instance");
            return;
        }
        if (peer.gamerTag != null) tagOwners.remove(peer.gamerTag.toLowerCase(Locale.ROOT), peer.playerId);
        peer.gamerTag = tag;
        tagOwners.put(key, peer.playerId);
        send(peer, "username_set", "gamerTag", tag, "scope", "active-server-instance");
    }

    private void resume(Peer peer, String token, long now) {
        Peer original = peers.values().stream().filter(p -> token.equals(p.resumeToken) && p != peer && p.sender == null &&
            now - p.disconnectedAt <= RECONNECT_GRACE_MS).findFirst().orElse(null);
        if (original == null) { send(peer, "error", "code", "RESUME_EXPIRED", "message", "Reconnect reservation not found"); return; }
        if (peer.gamerTag != null) tagOwners.remove(peer.gamerTag.toLowerCase(Locale.ROOT), peer.playerId);
        peer.playerId = original.playerId;
        peer.resumeToken = original.resumeToken;
        peer.gamerTag = original.gamerTag;
        peer.roomId = original.roomId;
        peer.queued = original.queued;
        peer.resumeToken = original.resumeToken;
        peers.remove(original.connectionId);
        peers.put(peer.connectionId, peer);
        if (peer.roomId != null) {
            MatchRoom room = rooms.get(peer.roomId);
            if (room != null) room.reconnect(peer.playerId);
        }
        send(peer, "resumed", "playerId", peer.playerId, "resumeToken", peer.resumeToken,
            "roomId", peer.roomId, "gamerTag", peer.gamerTag);
        if (peer.roomId != null) broadcastRoom(rooms.get(peer.roomId), now);
    }

    private void handleInput(Peer peer, JsonObject message, long now) {
        MatchRoom room = peer.roomId == null ? null : rooms.get(peer.roomId);
        if (room == null || !room.input(peer.playerId, message, now)) {
            if (room == null) send(peer, "error", "code", "NOT_IN_MATCH", "message", "Join a room before sending inputs");
        }
    }

    synchronized void disconnect(String connectionId, long now) {
        Peer peer = peers.get(connectionId);
        if (peer == null) return;
        peer.sender = null;
        peer.disconnectedAt = now;
        if (peer.queued) matchmaking.remove(peer.connectionId);
        peer.queued = false;
        MatchRoom room = peer.roomId == null ? null : rooms.get(peer.roomId);
        if (room != null) room.disconnect(peer.playerId, now);
    }

    private void leave(Peer peer, long now) {
        if (peer.queued) { matchmaking.remove(peer.connectionId); peer.queued = false; }
        MatchRoom room = peer.roomId == null ? null : rooms.get(peer.roomId);
        if (room != null) {
            room.leave(peer.playerId, now);
            if (room.isEmpty()) {
                rooms.remove(room.id);
                codeToRoom.remove(room.inviteCode);
            } else broadcastRoom(room, now);
        }
        peer.roomId = null;
        send(peer, "left", "message", "Left current room");
    }

    synchronized void tick(long now, double dt) {
        for (MatchRoom room : new ArrayList<>(rooms.values())) {
            room.tick(now, dt);
            broadcastRoom(room, now);
        }
        for (Peer peer : peers.values()) {
            if (peer.sender != null && now - peer.lastSeen > 15_000) {
                send(peer, "error", "code", "HEARTBEAT_TIMEOUT", "message", "Send ping at least every 10 seconds");
            }
        }
        Set<String> expiredRooms = new HashSet<>();
        for (MatchRoom room : rooms.values()) if (room.disconnectedTooLong(now, RECONNECT_GRACE_MS)) expiredRooms.add(room.id);
        rooms.values().removeIf(room -> expiredRooms.contains(room.id));
        codeToRoom.entrySet().removeIf(e -> !rooms.containsKey(e.getValue()));
        peers.entrySet().removeIf(e -> {
            Peer peer = e.getValue();
            if (peer.sender != null || now - peer.disconnectedAt <= RECONNECT_GRACE_MS) return false;
            if (peer.gamerTag != null) tagOwners.remove(peer.gamerTag.toLowerCase(Locale.ROOT), peer.playerId);
            return true;
        });
    }

    synchronized int roomCount() { return rooms.size(); }
    synchronized int queuedCount() { return matchmaking.size(); }
    synchronized Collection<String> roomIds() { return Set.copyOf(rooms.keySet()); }
    synchronized MatchRoom roomByCode(String code) { String id = codeToRoom.get(code); return id == null ? null : rooms.get(id); }

    private MatchRoom newRoom(String owner, String ownerTag) {
        String id = UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        String code;
        do { code = MatchRoom.inviteCode(random); } while (codeToRoom.containsKey(code));
        MatchRoom room = new MatchRoom(id, code, owner, ownerTag);
        rooms.put(id, room); codeToRoom.put(code, id);
        return room;
    }

    private void broadcastRoom(MatchRoom room, long now) {
        if (room == null) return;
        for (Peer peer : peers.values()) if (room.id.equals(peer.roomId)) {
            try { peer.sender.accept(room.snapshot(peer.playerId, now).toString()); } catch (RuntimeException ignored) { }
        }
    }

    private static void send(Peer peer, String type, Object... pairs) {
        if (peer.sender == null) return;
        JsonObject obj = new JsonObject(); obj.addProperty("type", type);
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            Object value = pairs[i + 1];
            if (value == null) obj.add(pairs[i].toString(), com.google.gson.JsonNull.INSTANCE);
            else obj.addProperty(pairs[i].toString(), value.toString());
        }
        peer.sender.accept(obj.toString());
    }
    private static String string(JsonObject o, String key) { try { return o.has(key) ? o.get(key).getAsString() : ""; } catch (RuntimeException ex) { return ""; } }
    private static long number(JsonObject o, String key, long fallback) { try { return o.has(key) ? o.get(key).getAsLong() : fallback; } catch (RuntimeException ex) { return fallback; } }

    private static final class Peer {
        final String connectionId;
        Consumer<String> sender;
        String playerId;
        String resumeToken;
        String roomId;
        String gamerTag;
        long lastSeen;
        long disconnectedAt;
        boolean queued;
        Peer(String id, String token, Consumer<String> sender, long now) {
            connectionId = UUID.randomUUID().toString(); playerId = id; resumeToken = token; this.sender = sender; lastSeen = now;
        }
    }
}
