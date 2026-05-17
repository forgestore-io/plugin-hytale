package net.forgestore.hytale.tasks;

import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.entity.player.ServerPlayer;
import net.forgestore.hytale.ForgeStorePlugin;
import net.forgestore.hytale.model.PendingCommand;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.*;
import java.util.logging.Level;

/**
 * Polls the ForgeStore API for pending commands and executes them.
 *
 * Flow:
 *  1. Every N seconds, fetch /api/v1/queue
 *  2. For each command: check if player is online
 *  3. If online → execute command → acknowledge
 *  4. If offline → skip (will retry on next poll)
 */
public class DeliveryTask {

    private final ForgeStorePlugin plugin;
    private ScheduledExecutorService scheduler;
    private ScheduledFuture<?>       future;

    public DeliveryTask(ForgeStorePlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        int interval = plugin.getForgeStoreConfig().getPollInterval();
        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "ForgeStore-Delivery");
            t.setDaemon(true);
            return t;
        });
        future = scheduler.scheduleAtFixedRate(this::poll, 5, interval, TimeUnit.SECONDS);
        plugin.getLogger().at(Level.INFO).log(
            "[ForgeStore] Delivery task started — polling every " + interval + "s"
        );
    }

    public void stop() {
        if (future != null) future.cancel(false);
        if (scheduler != null) scheduler.shutdownNow();
    }

    // ── Poll ──────────────────────────────────────────────────

    private void poll() {
        plugin.getAPI().fetchPendingCommands()
            .thenAccept(commands -> {
                if (commands.isEmpty()) return;

                if (plugin.getForgeStoreConfig().isDebugMode()) {
                    plugin.getLogger().at(Level.INFO).log(
                        "[ForgeStore] " + commands.size() + " pending command(s)"
                    );
                }

                for (PendingCommand cmd : commands) {
                    deliverCommand(cmd);
                }
            })
            .exceptionally(e -> {
                plugin.getLogger().at(Level.WARNING).log(
                    "[ForgeStore] Poll error: " + e.getMessage()
                );
                return null;
            });
    }

    private void deliverCommand(PendingCommand pending) {
        String playerName = pending.player_name;
        if (playerName == null || playerName.isBlank()) {
            // No player target — execute as console command
            executeConsoleCommand(pending);
            return;
        }

        // Check if player is online
        Optional<ServerPlayer> player = findPlayer(playerName);

        if (player.isEmpty()) {
            // Player offline — skip, will retry next poll
            if (plugin.getForgeStoreConfig().isDebugMode()) {
                plugin.getLogger().at(Level.INFO).log(
                    "[ForgeStore] Player " + playerName + " is offline — skipping command #" + pending.id
                );
            }
            return;
        }

        // Execute the command
        String resolvedCmd = pending.getResolvedCommand();
        try {
            executeConsoleCommand(pending);
            plugin.getLogger().at(Level.INFO).log(
                "[ForgeStore] ✅ Delivered to " + playerName + ": " + resolvedCmd
            );
        } catch (Exception e) {
            plugin.getLogger().at(Level.WARNING).log(
                "[ForgeStore] Failed to execute command for " + playerName + ": " + e.getMessage()
            );
        }
    }

    private void executeConsoleCommand(PendingCommand pending) {
        String cmd = pending.getResolvedCommand();
        if (cmd.isBlank()) return;

        try {
            // Execute via Universe console dispatcher
            Universe universe = plugin.getServer().getUniverse();
            universe.dispatchConsoleCommand(cmd);

            // Acknowledge to ForgeStore
            plugin.getAPI().acknowledgeCommand(pending.id).thenAccept(ok -> {
                if (!ok) {
                    plugin.getLogger().at(Level.WARNING).log(
                        "[ForgeStore] Failed to acknowledge command #" + pending.id
                    );
                }
            });
        } catch (Exception e) {
            plugin.getLogger().at(Level.WARNING).log(
                "[ForgeStore] Error executing command '" + cmd + "': " + e.getMessage()
            );
        }
    }

    private Optional<ServerPlayer> findPlayer(String playerName) {
        try {
            return plugin.getServer().getUniverse().getPlayers()
                .stream()
                .filter(p -> p.getUsername().equalsIgnoreCase(playerName))
                .findFirst();
        } catch (Exception e) {
            return Optional.empty();
        }
    }
}
