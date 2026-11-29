package com.example.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ServerHandshake;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/** Optional WSS client for the authoritative multiplayer service. Offline modes do not use it. */
public final class OnlineMultiplayerClient implements AutoCloseable {
    public static final String DEFAULT_SERVER_URL = "https://shadowstick-multiplayer-server.onrender.com";
    private static final int MAX_RECONNECT_ATTEMPTS = 16;
    private static final long CONNECT_TIMEOUT_SECONDS = 75;

    public interface Listener {
        void onStatus(String status);
        void onState(JsonValue state);
        void onIdentity(String playerId, String resumeToken);
        void onGamerTagRegistered(String gamerTag, String message);
    }

    private final Listener listener;
    private final ScheduledExecutorService network = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "shadowstick-network"); t.setDaemon(true); return t;
    });
    private final AtomicLong sequence = new AtomicLong();
    private volatile WebSocketClient socket;
    private volatile JsonValue latestState;
    private volatile String endpoint;
    private volatile String resumeToken = "";
    private volatile String playerId = "";
    private volatile String gamerTag = "";
    private volatile String pendingGamerTag = "";
    private volatile String status = "Not connected";
    private volatile long latencyMs = -1;
    private volatile long pingSentAt;
    private volatile boolean desired;
    private volatile boolean reconnectScheduled;
    private volatile boolean awaitingServerGreeting;
    private volatile String pendingCommand;
    private int reconnectAttempts;

    public OnlineMultiplayerClient(Listener listener) {
        this.listener = listener;
        if (Gdx.app != null) {
            Preferences preferences = Gdx.app.getPreferences("ShadowStickOnline");
            String configuredUrl = preferences.getString("serverUrl", DEFAULT_SERVER_URL);
            gamerTag = GamerTag.normalize(preferences.getString("gamerTag", ""));
            String normalizedConfiguredUrl;
            try { normalizedConfiguredUrl = normalize(configuredUrl); }
            catch (IllegalArgumentException ex) { normalizedConfiguredUrl = ""; }
            String tokenUrl = preferences.getString("resumeEndpoint", "");
            resumeToken = normalizedConfiguredUrl.equals(tokenUrl) ? preferences.getString("resumeToken", "") : "";
            if (resumeToken.isEmpty()) {
                preferences.remove("resumeToken");
                preferences.remove("resumeEndpoint");
                preferences.flush();
            }
        }
        network.scheduleAtFixedRate(this::heartbeat, 5, 5, TimeUnit.SECONDS);
    }

    public synchronized void connect(String serverUrl) {
        if (serverUrl == null || serverUrl.trim().isEmpty()) { setStatus("Enter the multiplayer server URL"); return; }
        String normalized;
        try { normalized = normalize(serverUrl); }
        catch (IllegalArgumentException ex) { setStatus("Invalid server URL. Use an HTTPS/WSS URL (HTTP/WS for local testing)."); return; }
        if (endpoint != null && !endpoint.equals(normalized)) {
            desired = false;
            reconnectScheduled = false;
            WebSocketClient old = socket;
            socket = null;
            if (old != null) try { old.close(); } catch (RuntimeException ignored) { }
            latestState = null;
            playerId = "";
            clearResumeToken();
            pendingCommand = null;
        }
        endpoint = normalized;
        desired = true;
        reconnectAttempts = 0;
        connectSocket(false);
    }

    private synchronized void connectSocket(boolean reconnect) {
        if (!desired || socket != null) return;
        try {
            String token = resumeToken;
            WebSocketClient next = new WebSocketClient(URI.create(endpoint)) {
                @Override public void onOpen(ServerHandshake handshake) {
                    if (socket != this) { close(); return; }
                    awaitingServerGreeting = true;
                    setStatus("Transport connected; waiting for the server…");
                    if (token != null && !token.isEmpty()) sendRaw("{\"type\":\"resume\",\"resumeToken\":" + quote(token) + "}");
                    network.schedule(() -> {
                        synchronized (OnlineMultiplayerClient.this) {
                            if (desired && socket == this && awaitingServerGreeting && isOpen()) {
                                socket = null;
                                awaitingServerGreeting = false;
                                try { close(); } catch (RuntimeException ignored) { }
                                scheduleReconnect("Server did not respond after connecting.");
                            }
                        }
                    }, 15, TimeUnit.SECONDS);
                }
                @Override public void onMessage(String text) {
                    if (socket == this) { awaitingServerGreeting = false; handleMessage(text, token); }
                }
                @Override public void onClose(int code, String reason, boolean remote) {
                    if (socket != this) return;
                    socket = null;
                    awaitingServerGreeting = false;
                    latestState = null;
                    if (desired) scheduleReconnect(reason == null || reason.isEmpty() ? "Server connection closed." : "Disconnected: " + concise(reason));
                    else setStatus("Disconnected");
                }
                @Override public void onError(Exception error) {
                    if (socket != this) return;
                    String detail = error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
                    if (desired && !isOpen()) scheduleReconnect("Network error: " + concise(detail));
                    else setStatus("Network error: " + concise(detail));
                }
            };
            socket = next;
            if (reconnect) setStatus("Reconnecting to multiplayer server…");
            else setStatus("Connecting to multiplayer server. Render Free may take up to a minute to wake…");
            next.connect();
            network.schedule(() -> {
                synchronized (OnlineMultiplayerClient.this) {
                    if (desired && socket == next && !next.isOpen()) {
                        socket = null;
                        try { next.close(); } catch (RuntimeException ignored) { }
                        scheduleReconnect("Connection timed out. The server may still be waking; retrying.");
                    }
                }
            }, CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (RuntimeException ex) {
            socket = null;
            setStatus("Could not start the server connection: " + ex.getMessage());
            scheduleReconnect("Could not start the server connection.");
        }
    }

    private void handleMessage(String raw, String tokenAtOpen) {
        try {
            JsonValue message = new JsonReader().parse(raw);
            String type = message.getString("type", "");
            switch (type) {
                case "connected":
                    reconnectAttempts = 0;
                    playerId = message.getString("playerId", "");
                    resumeToken = message.getString("resumeToken", "");
                    saveResumeToken();
                    listener.onIdentity(playerId, resumeToken);
                    if ((tokenAtOpen == null || tokenAtOpen.isEmpty()) && (!pendingGamerTag.isEmpty() || !gamerTag.isEmpty()))
                        sendGamerTag(pendingGamerTag.isEmpty() ? gamerTag : pendingGamerTag);
                    else if (tokenAtOpen == null || tokenAtOpen.isEmpty()) setStatus("Choose a gamer tag before matchmaking");
                    setStatus("Connected");
                    break;
                case "resumed":
                    reconnectAttempts = 0;
                    playerId = message.getString("playerId", playerId);
                    resumeToken = message.getString("resumeToken", resumeToken);
                    saveResumeToken();
                    listener.onIdentity(playerId, resumeToken);
                    if (!pendingGamerTag.isEmpty()) sendGamerTag(pendingGamerTag);
                    else gamerTag = message.getString("gamerTag", gamerTag);
                    if (Gdx.app != null && !gamerTag.isEmpty()) Gdx.app.getPreferences("ShadowStickOnline").putString("gamerTag", gamerTag).flush();
                    setStatus("Reconnected to match");
                    dispatchPending();
                    break;
                case "queued":
                    setStatus("Waiting for an opponent...");
                    break;
                case "room_joined":
                    setStatus("Room " + message.getString("inviteCode", "") + " created");
                    break;
                case "state":
                    latestState = message;
                    String phase = message.getString("phase", "");
                    if ("COUNTDOWN".equals(phase)) setStatus("Opponent found — match starting");
                    else if ("RUNNING".equals(phase)) setStatus("Match in progress · " + latencyLabel());
                    else if ("FINISHED".equals(phase)) setStatus("Match finished");
                    else if ("WAITING".equals(phase)) setStatus("Private room " + message.getString("inviteCode", "") + " · waiting for opponent");
                    listener.onState(message);
                    break;
                case "pong":
                    if (pingSentAt != 0) latencyMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - pingSentAt);
                    break;
                case "username_set":
                    gamerTag = message.getString("gamerTag", gamerTag);
                    pendingGamerTag = "";
                    if (Gdx.app != null) Gdx.app.getPreferences("ShadowStickOnline").putString("gamerTag", gamerTag).flush();
                    listener.onGamerTagRegistered(gamerTag, "Gamer tag saved on this server instance");
                    setStatus("Gamer tag saved: " + gamerTag + " (unique while this server instance retains the session)");
                    dispatchPending();
                    break;
                case "left":
                    latestState = null; setStatus("Left room");
                    break;
                case "error":
                    String code = message.getString("code", "");
                    if ("RESUME_EXPIRED".equals(code)) {
                        clearResumeToken();
                        if (!pendingGamerTag.isEmpty() || !gamerTag.isEmpty()) sendGamerTag(pendingGamerTag.isEmpty() ? gamerTag : pendingGamerTag);
                    }
                    setStatus(message.getString("message", code.isEmpty() ? "Server error" : code));
                    break;
                default:
                    break;
            }
        } catch (RuntimeException ignored) { setStatus("Received an invalid server message"); }
    }

    public void quickMatch() { commandWhenConnected("{\"type\":\"quick_match\"}"); }
    public void createRoom() { commandWhenConnected("{\"type\":\"create_room\"}"); }
    public void joinRoom(String inviteCode) {
        String code = inviteCode == null ? "" : inviteCode.trim().toUpperCase();
        commandWhenConnected("{\"type\":\"join_room\",\"inviteCode\":" + quote(code) + "}");
    }
    public void leaveRoom() { latestState = null; commandWhenConnected("{\"type\":\"leave\"}"); }
    public void setGamerTag(String value) {
        String error = GamerTag.validationError(value);
        if (!error.isEmpty()) { listener.onGamerTagRegistered("", error); return; }
        pendingGamerTag = GamerTag.normalize(value);
        if (isOpen()) sendGamerTag(pendingGamerTag);
        else if (desired && endpoint != null) connectSocket(false);
    }
    private void sendGamerTag(String tag) {
        String value = pendingGamerTag.isEmpty() ? tag : pendingGamerTag;
        if (value != null && !value.isEmpty()) sendRaw("{\"type\":\"set_username\",\"gamerTag\":" + quote(value) + "}");
    }

    private synchronized void commandWhenConnected(String command) {
        if (!isOpen()) { pendingCommand = command; if (!desired && endpoint != null) connect(endpoint); return; }
        sendRaw(command);
    }

    private synchronized void dispatchPending() {
        if (pendingCommand == null) return;
        String command = pendingCommand; pendingCommand = null; sendRaw(command);
    }

    public void sendInput(float moveX, boolean jump, String jumpStyle, boolean attack, boolean block, boolean dodge, boolean special,
                          float attackAngle, String weapon) {
        if (!isOpen()) return;
        long seq = sequence.incrementAndGet();
        String safeWeapon = weapon == null ? "STICK" : weapon;
        sendRaw("{\"type\":\"input\",\"sequence\":" + seq + ",\"moveX\":" + Math.max(-1, Math.min(1, moveX)) +
            ",\"jump\":" + jump + ",\"jumpStyle\":" + quote(jumpStyle == null ? "NORMAL" : jumpStyle) +
            ",\"attack\":" + attack + ",\"block\":" + block + ",\"dodge\":" + dodge +
            ",\"special\":" + special + ",\"attackAngle\":" + Math.max(-45f, Math.min(45f, attackAngle)) +
            ",\"weapon\":" + quote(safeWeapon) + "}");
    }

    private void heartbeat() {
        if (!isOpen()) return;
        pingSentAt = System.nanoTime();
        sendRaw("{\"type\":\"ping\",\"sentAt\":" + System.currentTimeMillis() + "}");
    }

    private synchronized void scheduleReconnect(String reason) {
        if (!desired || reconnectScheduled || endpoint == null) return;
        if (reconnectAttempts >= MAX_RECONNECT_ATTEMPTS) {
            setStatus(reason + " Automatic retry limit reached. Tap Quick Match to retry.");
            return;
        }
        reconnectScheduled = true;
        long delay = Math.min(10_000L, 1000L << Math.min(reconnectAttempts, 4));
        reconnectAttempts++;
        setStatus(reason + " Retrying in " + (delay / 1000f) + "s (" + reconnectAttempts + "/" + MAX_RECONNECT_ATTEMPTS + ").");
        network.schedule(() -> {
            synchronized (OnlineMultiplayerClient.this) {
                reconnectScheduled = false;
                if (socket != null && socket.isOpen()) return;
                socket = null;
                connectSocket(true);
            }
        }, delay, TimeUnit.MILLISECONDS);
    }

    private static String concise(String message) {
        if (message == null || message.isEmpty()) return "network unavailable";
        return message.length() <= 48 ? message : message.substring(0, 45) + "…";
    }

    private void sendRaw(String text) {
        WebSocketClient current = socket;
        if (current == null || !current.isOpen()) return;
        try { current.send(text); } catch (RuntimeException ex) { setStatus("Could not send network input"); }
    }
    private boolean isOpen() { WebSocketClient current = socket; return current != null && current.isOpen(); }
    private void setStatus(String next) { status = next; if (listener != null) listener.onStatus(next); }
    private String latencyLabel() { return latencyMs < 0 ? "measuring latency" : latencyMs + " ms"; }
    private void saveResumeToken() {
        if (Gdx.app != null && resumeToken != null && !resumeToken.isEmpty()) {
            Preferences p = Gdx.app.getPreferences("ShadowStickOnline");
            p.putString("resumeToken", resumeToken);
            if (endpoint != null) p.putString("resumeEndpoint", endpoint);
            p.flush();
        }
    }
    private void clearResumeToken() {
        resumeToken = "";
        if (Gdx.app != null) {
            Preferences p = Gdx.app.getPreferences("ShadowStickOnline");
            p.remove("resumeToken"); p.remove("resumeEndpoint"); p.flush();
        }
    }
    private static String normalize(String input) {
        String value = input.trim();
        if (value.isEmpty()) throw new IllegalArgumentException("URL is empty");
        String lower = value.toLowerCase(Locale.ROOT);
        if (!lower.startsWith("https://") && !lower.startsWith("http://") &&
            !lower.startsWith("wss://") && !lower.startsWith("ws://")) value = "wss://" + value;
        URI parsed;
        try { parsed = URI.create(value); }
        catch (IllegalArgumentException ex) { throw new IllegalArgumentException("URL could not be parsed", ex); }
        String scheme = parsed.getScheme() == null ? "" : parsed.getScheme().toLowerCase(Locale.ROOT);
        if ("https".equals(scheme)) scheme = "wss";
        else if ("http".equals(scheme)) scheme = "ws";
        if ((!"wss".equals(scheme) && !"ws".equals(scheme)) || parsed.getHost() == null ||
            parsed.getUserInfo() != null || parsed.getQuery() != null || parsed.getFragment() != null)
            throw new IllegalArgumentException("Use an http(s) or ws(s) host URL without credentials or query parameters");
        String path = parsed.getPath() == null ? "" : parsed.getPath();
        while (path.endsWith("/")) path = path.substring(0, path.length() - 1);
        if (!path.endsWith("/ws")) path += "/ws";
        try { return new URI(scheme, null, parsed.getHost(), parsed.getPort(), path, null, null).toASCIIString(); }
        catch (URISyntaxException ex) { throw new IllegalArgumentException("URL could not be normalized", ex); }
    }
    private static String quote(String value) {
        StringBuilder out = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\\' || c == '"') out.append('\\');
            if (c == '\n') out.append("\\n"); else if (c != '\r') out.append(c);
        }
        return out.append('"').toString();
    }

    public JsonValue getLatestState() { return latestState; }
    public String getStatus() { return status; }
    public String getPlayerId() { return playerId; }
    public String getGamerTag() { return gamerTag; }
    public long getLatencyMs() { return latencyMs; }
    public boolean isConnected() { return isOpen(); }

    @Override public synchronized void close() {
        desired = false;
        reconnectScheduled = false;
        WebSocketClient current = socket; socket = null;
        if (current != null) try { current.close(); } catch (RuntimeException ignored) { }
        network.shutdownNow();
    }
}
