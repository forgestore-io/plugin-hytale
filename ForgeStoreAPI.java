package net.forgestore.hytale.api;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.forgestore.hytale.ForgeStoreConfig;
import net.forgestore.hytale.model.PendingCommand;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * ForgeStore API client — real contract:
 *   GET  /api/plugin/queue            -> {meta:{execute_offline}, players:[...]}
 *   GET  /api/plugin/queue/offline    -> {commands:[{id,command,player:{name,uuid},conditions:{delay}}]}
 *   GET  /api/plugin/queue/online/{p} -> {commands:[...]}
 *   DELETE /api/plugin/queue          -> {"ids":[...]} to acknowledge delivery
 *   GET  /api/plugin/information      -> store info (connectivity test)
 * Auth: X-ForgeStore-Secret header (the store's secret key).
 */
public class ForgeStoreAPI {

    private static final Gson GSON = new Gson();
    private final HttpClient client;
    private final ForgeStoreConfig config;

    public ForgeStoreAPI(ForgeStoreConfig config) {
        this.config = config;
        this.client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    }

    private HttpRequest.Builder base(String url) {
        return HttpRequest.newBuilder()
            .uri(URI.create(url))
            .timeout(Duration.ofSeconds(10))
            .header("X-ForgeStore-Secret", config.getSecretKey())
            .header("User-Agent", "ForgeStore-Hytale/1.1.0")
            .header("Content-Type", "application/json");
    }

    private CompletableFuture<JsonObject> getJson(String url) {
        return client.sendAsync(base(url).GET().build(), HttpResponse.BodyHandlers.ofString())
            .thenApply(resp -> {
                if (resp.statusCode() != 200) return null;
                try { return GSON.fromJson(resp.body(), JsonObject.class); }
                catch (Exception e) { return null; }
            });
    }

    private static String str(JsonObject o, String key) {
        JsonElement e = o == null ? null : o.get(key);
        return (e == null || e.isJsonNull()) ? "" : e.getAsString();
    }

    private static PendingCommand toPending(JsonObject c, String fallbackName) {
        PendingCommand p = new PendingCommand();
        p.id      = c.has("id") ? c.get("id").getAsLong() : 0;
        p.command = str(c, "command");
        JsonObject player = c.has("player") && c.get("player").isJsonObject()
            ? c.getAsJsonObject("player") : null;
        p.player_name = player != null && !str(player, "name").isEmpty() ? str(player, "name") : fallbackName;
        p.player_uuid = player != null ? str(player, "uuid") : "";
        p.order_id    = c.has("payment") && !c.get("payment").isJsonNull() ? c.get("payment").getAsLong() : 0;
        p.package_name = "";
        return p;
    }

    private static void collect(JsonObject data, String fallbackName, List<PendingCommand> out) {
        if (data == null || !data.has("commands") || !data.get("commands").isJsonArray()) return;
        JsonArray arr = data.getAsJsonArray("commands");
        for (JsonElement e : arr) {
            if (!e.isJsonObject()) continue;
            PendingCommand p = toPending(e.getAsJsonObject(), fallbackName);
            if (!p.command.isEmpty()) out.add(p);
        }
    }

    /**
     * Fetch pending commands following the real queue flow:
     * /queue -> offline commands + online commands for each listed player.
     * (Online/offline gating on the game side is handled by DeliveryTask.)
     */
    public CompletableFuture<List<PendingCommand>> fetchPendingCommands() {
        return getJson(config.getApiUrl() + "/queue").thenCompose(q -> {
            List<PendingCommand> out = new ArrayList<>();
            if (q == null) return CompletableFuture.completedFuture(out);

            CompletableFuture<Void> chain = CompletableFuture.completedFuture(null);

            JsonObject meta = q.has("meta") && q.get("meta").isJsonObject() ? q.getAsJsonObject("meta") : null;
            if (meta != null && meta.has("execute_offline") && meta.get("execute_offline").getAsBoolean()) {
                chain = chain.thenCompose(v ->
                    getJson(config.getApiUrl() + "/queue/offline")
                        .thenAccept(data -> collect(data, "", out)));
            }

            if (q.has("players") && q.get("players").isJsonArray()) {
                for (JsonElement pe : q.getAsJsonArray("players")) {
                    if (!pe.isJsonObject()) continue;
                    String name = str(pe.getAsJsonObject(), "name");
                    if (name.isEmpty()) continue;
                    String enc = URLEncoder.encode(name, StandardCharsets.UTF_8);
                    chain = chain.thenCompose(v ->
                        getJson(config.getApiUrl() + "/queue/online/" + enc)
                            .thenAccept(data -> collect(data, name, out)));
                }
            }

            return chain.thenApply(v -> out);
        });
    }

    /** Acknowledge a delivered command (DELETE /queue with {"ids":[id]}). */
    public CompletableFuture<Boolean> acknowledgeCommand(long commandId) {
        String body = "{\"ids\":[" + commandId + "]}";
        HttpRequest req = base(config.getApiUrl() + "/queue")
            .method("DELETE", HttpRequest.BodyPublishers.ofString(body))
            .build();
        return client.sendAsync(req, HttpResponse.BodyHandlers.ofString())
            .thenApply(resp -> resp.statusCode() == 200 || resp.statusCode() == 204)
            .exceptionally(e -> false);
    }

    /** Connectivity test against /information. */
    public CompletableFuture<Boolean> testConnection() {
        return client.sendAsync(base(config.getApiUrl() + "/information").GET().build(),
                HttpResponse.BodyHandlers.ofString())
            .thenApply(resp -> resp.statusCode() == 200)
            .exceptionally(e -> false);
    }
}