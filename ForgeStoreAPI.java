package net.forgestore.hytale.api;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import net.forgestore.hytale.config.ForgeStoreConfig;
import net.forgestore.hytale.model.PendingCommand;

import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/**
 * HTTP client for the ForgeStore API.
 *
 * Endpoints used:
 *  GET  /api/v1/queue?store_id=X           — fetch pending commands
 *  POST /api/v1/queue/{id}/ack             — acknowledge command executed
 *  GET  /api/v1/stats?store_id=X           — store statistics
 */
public class ForgeStoreAPI {

    private static final Gson   GSON   = new Gson();
    private final HttpClient    client;
    private final ForgeStoreConfig config;

    public ForgeStoreAPI(ForgeStoreConfig config) {
        this.config = config;
        this.client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    }

    /**
     * Fetch pending commands to execute on the server.
     * Returns a list of PendingCommand objects.
     */
    public CompletableFuture<List<PendingCommand>> fetchPendingCommands() {
        String url = config.getApiUrl() + "/queue?store_id=" + config.getStoreId();
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(url))
            .header("Authorization", "Bearer " + config.getApiKey())
            .header("Content-Type", "application/json")
            .header("User-Agent", "ForgeStore-Hytale/1.0.0")
            .GET()
            .timeout(Duration.ofSeconds(10))
            .build();

        return client.sendAsync(request, HttpResponse.BodyHandlers.ofString())
            .thenApply(response -> {
                if (response.statusCode() == 200) {
                    try {
                        ApiResponse<List<PendingCommand>> resp = GSON.fromJson(
                            response.body(),
                            new TypeToken<ApiResponse<List<PendingCommand>>>(){}.getType()
                        );
                        return resp.data != null ? resp.data : List.of();
                    } catch (Exception e) {
                        return List.<PendingCommand>of();
                    }
                }
                return List.<PendingCommand>of();
            })
            .exceptionally(e -> List.of());
    }

    /**
     * Acknowledge that a command has been executed.
     * @param commandId The ID of the executed command
     */
    public CompletableFuture<Boolean> acknowledgeCommand(long commandId) {
        String url  = config.getApiUrl() + "/queue/" + commandId + "/ack";
        String body = GSON.toJson(Map.of("store_id", config.getStoreId()));

        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(url))
            .header("Authorization", "Bearer " + config.getApiKey())
            .header("Content-Type", "application/json")
            .header("User-Agent", "ForgeStore-Hytale/1.0.0")
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .timeout(Duration.ofSeconds(10))
            .build();

        return client.sendAsync(request, HttpResponse.BodyHandlers.ofString())
            .thenApply(response -> response.statusCode() == 200)
            .exceptionally(e -> false);
    }

    /**
     * Test the API connection.
     * @return true if connection is successful
     */
    public CompletableFuture<Boolean> testConnectionAsync() {
        String url = config.getApiUrl() + "/stats?store_id=" + config.getStoreId();
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(url))
            .header("Authorization", "Bearer " + config.getApiKey())
            .header("User-Agent", "ForgeStore-Hytale/1.0.0")
            .GET()
            .timeout(Duration.ofSeconds(8))
            .build();

        return client.sendAsync(request, HttpResponse.BodyHandlers.ofString())
            .thenApply(response -> response.statusCode() == 200)
            .exceptionally(e -> false);
    }

    // ── Inner classes ─────────────────────────────────────────

    private static class ApiResponse<T> {
        T       data;
        boolean success;
        String  message;
    }
}
