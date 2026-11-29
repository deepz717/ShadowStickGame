package com.shadowstick.server;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.javalin.Javalin;
import io.javalin.websocket.WsContext;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/** Standalone Render-ready HTTP health and WebSocket match server. */
public final class ServerMain {
    private ServerMain() { }

    public static void main(String[] args) {
        int port = integerEnvironment("PORT", 8080);
        ServerRuntime runtime = create(port, new GameHub());
        runtime.start();
        Runtime.getRuntime().addShutdownHook(new Thread(runtime::stop, "shadowstick-shutdown"));
        System.out.println("ShadowStick match server listening on 0.0.0.0:" + port + " (HTTP /health, WS /ws)");
    }

    static ServerRuntime create(int port, GameHub hub) {
        AtomicLong ticks = new AtomicLong();
        ScheduledExecutorService simulation = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread thread = new Thread(r, "shadowstick-simulation"); thread.setDaemon(true); return thread;
        });
        Javalin app = Javalin.create(config -> config.showJavalinBanner = false);
        app.get("/health", ctx -> {
            String health = new com.google.gson.Gson().toJson(java.util.Map.of("status", "ok", "service", "shadowstick-multiplayer",
                "tickRate", 30, "activeRooms", hub.roomCount(), "queuedPlayers", hub.queuedCount()));
            ctx.contentType("application/json").result(health);
        });
        app.ws("/ws", ws -> {
            ws.onConnect(ctx -> {
                ctx.enableAutomaticPings(10, TimeUnit.SECONDS);
                String connectionId = hub.connect(message -> safeSend(ctx, message), System.currentTimeMillis());
                ctx.attribute("shadowstick.connectionId", connectionId);
            });
            ws.onMessage(ctx -> {
                Object connection = ctx.attribute("shadowstick.connectionId");
                if (!(connection instanceof String connectionId)) return;
                try {
                    JsonObject message = JsonParser.parseString(ctx.message()).getAsJsonObject();
                    hub.message(connectionId, message, System.currentTimeMillis());
                } catch (RuntimeException ex) {
                    safeSend(ctx, "{\"type\":\"error\",\"code\":\"INVALID_MESSAGE\",\"message\":\"Malformed JSON message\"}");
                }
            });
            ws.onClose(ctx -> {
                Object connection = ctx.attribute("shadowstick.connectionId");
                if (connection instanceof String connectionId) hub.disconnect(connectionId, System.currentTimeMillis());
            });
            ws.onError(ctx -> System.err.println("WebSocket error: " + ctx.error().getClass().getSimpleName()));
        });
        return new ServerRuntime(app, simulation, hub, ticks, port);
    }

    private static void safeSend(WsContext ctx, String message) {
        try { ctx.send(message); } catch (RuntimeException ignored) { }
    }
    private static void safeSend(WsContext ctx, String type, String code) {
        JsonObject json = new JsonObject(); json.addProperty("type", type); json.addProperty("code", code); safeSend(ctx, json.toString());
    }
    private static int integerEnvironment(String name, int fallback) {
        try { return Integer.parseInt(System.getenv().getOrDefault(name, Integer.toString(fallback))); }
        catch (NumberFormatException ignored) { return fallback; }
    }

    static final class ServerRuntime {
        private final Javalin app;
        private final ScheduledExecutorService simulation;
        private final GameHub hub;
        private final AtomicLong ticks;
        private final int port;
        private volatile long previousTick;
        ServerRuntime(Javalin app, ScheduledExecutorService simulation, GameHub hub, AtomicLong ticks, int port) {
            this.app = app; this.simulation = simulation; this.hub = hub; this.ticks = ticks; this.port = port;
        }
        ServerRuntime start() {
            app.start("0.0.0.0", port);
            previousTick = System.currentTimeMillis();
            simulation.scheduleAtFixedRate(() -> {
                long now = System.currentTimeMillis();
                double dt = Math.min(0.1, Math.max(0.001, (now - previousTick) / 1000d));
                previousTick = now;
                hub.tick(now, dt);
                ticks.incrementAndGet();
            }, 0, 33, TimeUnit.MILLISECONDS);
            return this;
        }
        void stop() { simulation.shutdownNow(); app.stop(); }
        int port() { return port; }
        long ticks() { return ticks.get(); }
    }
}
