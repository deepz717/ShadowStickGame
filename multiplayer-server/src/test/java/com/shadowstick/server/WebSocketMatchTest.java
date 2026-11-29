package com.shadowstick.server;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class WebSocketMatchTest {
    @Test void twoIndependentWebSocketClientsCreateAndJoinPrivateMatch() throws Exception {
        int port;
        try (ServerSocket socket = new ServerSocket(0)) { port = socket.getLocalPort(); }
        ServerMain.ServerRuntime server = ServerMain.create(port, new GameHub()).start();
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
        try {
            Client first = new Client();
            first.socket = http.newWebSocketBuilder().buildAsync(URI.create("ws://127.0.0.1:" + port + "/ws"), first).get(5, TimeUnit.SECONDS);
            assertThat(first.find("connected", 5)).isNotNull();
            first.register("NightSlayer");
            assertThat(first.find("username_set", 5)).isNotNull();
            first.send("{\"type\":\"create_room\"}");
            JsonObject created = first.find("room_joined", 5);
            assertThat(created).isNotNull();

            Client second = new Client();
            second.socket = http.newWebSocketBuilder().buildAsync(URI.create("ws://127.0.0.1:" + port + "/ws"), second).get(5, TimeUnit.SECONDS);
            JsonObject secondConnection = second.find("connected", 5);
            assertThat(secondConnection).isNotNull();
            second.register("BladeMaster");
            assertThat(second.find("username_set", 5)).isNotNull();
            second.send("{\"type\":\"join_room\",\"inviteCode\":\"" + created.get("inviteCode").getAsString() + "\"}");
            JsonObject firstState = first.findPhase("COUNTDOWN", 5), secondState = second.findPhase("COUNTDOWN", 5);
            assertThat(firstState).isNotNull();
            assertThat(secondState).isNotNull();
            assertThat(firstState.get("viewerPlayerId").getAsString()).isEqualTo(created.get("playerId").getAsString());
            assertThat(secondState.get("viewerPlayerId").getAsString()).isEqualTo(
                secondConnection.get("playerId").getAsString());
            assertThat(firstState.get("arenaId").getAsInt()).isEqualTo(secondState.get("arenaId").getAsInt());
            for (JsonObject perspective : new JsonObject[] { firstState, secondState }) {
                assertThat(perspective.getAsJsonArray("players").get(0).getAsJsonObject().get("slot").getAsInt()).isEqualTo(0);
                assertThat(perspective.getAsJsonArray("players").get(0).getAsJsonObject().get("gamerTag").getAsString()).isEqualTo("NightSlayer");
                assertThat(perspective.getAsJsonArray("players").get(1).getAsJsonObject().get("slot").getAsInt()).isEqualTo(1);
                assertThat(perspective.getAsJsonArray("players").get(1).getAsJsonObject().get("gamerTag").getAsString()).isEqualTo("BladeMaster");
            }
            first.socket.sendClose(WebSocket.NORMAL_CLOSURE, "test done").get(2, TimeUnit.SECONDS);
            second.socket.sendClose(WebSocket.NORMAL_CLOSURE, "test done").get(2, TimeUnit.SECONDS);
        } finally { server.stop(); }
    }

    private static final class Client implements WebSocket.Listener {
        final LinkedBlockingQueue<String> messages = new LinkedBlockingQueue<>();
        volatile WebSocket socket;
        @Override public void onOpen(WebSocket webSocket) { socket = webSocket; webSocket.request(1); }
        @Override public java.util.concurrent.CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            messages.offer(data.toString()); webSocket.request(1); return null;
        }
        void send(String message) { socket.sendText(message, true).join(); }
        void register(String tag) { send("{\"type\":\"set_username\",\"gamerTag\":\"" + tag + "\"}"); }
        JsonObject find(String type, int seconds) throws InterruptedException {
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
            while (System.nanoTime() < deadline) {
                String raw = messages.poll(100, TimeUnit.MILLISECONDS);
                if (raw == null) continue;
                JsonObject obj = JsonParser.parseString(raw).getAsJsonObject();
                if (type.equals(obj.get("type").getAsString())) return obj;
            }
            return null;
        }
        JsonObject findPhase(String phase, int seconds) throws InterruptedException {
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
            while (System.nanoTime() < deadline) {
                String raw = messages.poll(100, TimeUnit.MILLISECONDS);
                if (raw == null) continue;
                JsonObject obj = JsonParser.parseString(raw).getAsJsonObject();
                if ("state".equals(obj.get("type").getAsString()) && phase.equals(obj.get("phase").getAsString())) return obj;
            }
            return null;
        }
    }
}
