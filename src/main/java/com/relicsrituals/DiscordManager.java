package com.relicsrituals.discord;

import com.google.gson.Gson;
import com.relicsrituals.RelicsMod;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Sends public announcements to a Discord webhook. Never throws, never blocks the server thread. */
public final class DiscordManager {
    private static final Gson GSON = new Gson();
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public void send(String content) {
        try {
            var cfg = RelicsMod.CONFIG.discord;
            if (cfg == null || !cfg.enabled || cfg.webhookUrl == null || cfg.webhookUrl.isBlank()) return;

            Map<String, Object> body = new HashMap<>();
            body.put("username", cfg.username);
            body.put("content", content);
            body.put("allowed_mentions", Map.of("parse", List.of()));

            HttpRequest req = HttpRequest.newBuilder(URI.create(cfg.webhookUrl))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(body)))
                    .build();
            client.sendAsync(req, HttpResponse.BodyHandlers.discarding()).whenComplete((resp, err) -> {
                if (err != null) {
                    RelicsMod.LOGGER.warn("Discord webhook failed: {}", err.toString());
                } else if (resp.statusCode() >= 300) {
                    RelicsMod.LOGGER.warn("Discord webhook returned HTTP {}", resp.statusCode());
                }
            });
        } catch (Exception e) {
            RelicsMod.LOGGER.warn("Discord webhook error: {}", e.toString());
        }
    }
}
