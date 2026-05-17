package net.forgestore.hytale.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.forgestore.hytale.ForgeStorePlugin;

import java.io.*;
import java.nio.file.*;
import java.util.logging.Level;

/**
 * ForgeStore plugin configuration.
 * Saved as config.json in the plugin's data directory.
 */
public class ForgeStoreConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final ForgeStorePlugin plugin;
    private final Path             configFile;

    // Config values
    private String  apiKey        = "";
    private String  storeId       = "";
    private String  apiUrl        = "https://forgestore.net/api/v1";
    private int     pollInterval  = 30;   // seconds
    private boolean debugMode     = false;

    public ForgeStoreConfig(ForgeStorePlugin plugin) {
        this.plugin     = plugin;
        this.configFile = Path.of("plugins/ForgeStore/config.json");
    }

    public void load() {
        if (!Files.exists(configFile)) {
            saveDefault();
            return;
        }
        try (Reader reader = Files.newBufferedReader(configFile)) {
            ConfigData data = GSON.fromJson(reader, ConfigData.class);
            if (data != null) {
                apiKey       = data.api_key       != null ? data.api_key       : "";
                storeId      = data.store_id      != null ? data.store_id      : "";
                apiUrl       = data.api_url       != null ? data.api_url       : apiUrl;
                pollInterval = data.poll_interval > 0    ? data.poll_interval  : pollInterval;
                debugMode    = data.debug_mode;
            }
        } catch (Exception e) {
            plugin.getLogger().at(Level.WARNING).log("[ForgeStore] Failed to load config: " + e.getMessage());
            saveDefault();
        }
    }

    public void reload() {
        load();
        plugin.getLogger().at(Level.INFO).log("[ForgeStore] Config reloaded.");
    }

    private void saveDefault() {
        try {
            Files.createDirectories(configFile.getParent());
            ConfigData defaults = new ConfigData();
            defaults.api_key       = "";
            defaults.store_id      = "";
            defaults.api_url       = apiUrl;
            defaults.poll_interval = pollInterval;
            defaults.debug_mode    = false;
            try (Writer w = Files.newBufferedWriter(configFile)) {
                GSON.toJson(defaults, w);
            }
            plugin.getLogger().at(Level.INFO).log(
                "[ForgeStore] Default config created at " + configFile.toAbsolutePath()
            );
        } catch (IOException e) {
            plugin.getLogger().at(Level.WARNING).log("[ForgeStore] Could not save default config: " + e.getMessage());
        }
    }

    public boolean isConfigured() {
        return !apiKey.isBlank() && !storeId.isBlank();
    }

    // ── Getters ───────────────────────────────────────────────

    public String  getApiKey()       { return apiKey;       }
    public String  getStoreId()      { return storeId;      }
    public String  getApiUrl()       { return apiUrl;       }
    public int     getPollInterval() { return pollInterval; }
    public boolean isDebugMode()     { return debugMode;    }

    // ── Inner data class ──────────────────────────────────────

    private static class ConfigData {
        String  api_key       = "";
        String  store_id      = "";
        String  api_url       = "https://forgestore.net/api/v1";
        int     poll_interval = 30;
        boolean debug_mode    = false;
    }
}
