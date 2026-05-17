package net.forgestore.hytale.listener;

import com.hypixel.hytale.server.core.event.events.player.PlayerConnectEvent;
import net.forgestore.hytale.ForgeStorePlugin;
import net.forgestore.hytale.model.PendingCommand;

import java.util.logging.Level;

/**
 * Listens for player connections to deliver pending purchases
 * that accumulated while the player was offline.
 */
public class PlayerListener {

    private final ForgeStorePlugin plugin;

    public PlayerListener(ForgeStorePlugin plugin) {
        this.plugin = plugin;
    }

    public void onPlayerConnect(PlayerConnectEvent event) {
        String playerName = event.getPlayer().getUsername();

        if (plugin.getForgeStoreConfig().isDebugMode()) {
            plugin.getLogger().at(Level.INFO).log(
                "[ForgeStore] Player connected: " + playerName + " — checking pending commands"
            );
        }

        // Fetch and execute any pending commands for this player
        plugin.getAPI().fetchPendingCommands().thenAccept(commands -> {
            long count = commands.stream()
                .filter(c -> playerName.equalsIgnoreCase(c.player_name))
                .count();

            if (count == 0) return;

            plugin.getLogger().at(Level.INFO).log(
                "[ForgeStore] Delivering " + count + " pending purchase(s) to " + playerName
            );

            for (PendingCommand cmd : commands) {
                if (!playerName.equalsIgnoreCase(cmd.player_name)) continue;

                String resolvedCmd = cmd.getResolvedCommand();
                if (resolvedCmd.isBlank()) continue;

                try {
                    plugin.getServer().getUniverse().dispatchConsoleCommand(resolvedCmd);
                    plugin.getAPI().acknowledgeCommand(cmd.id);
                    plugin.getLogger().at(Level.INFO).log(
                        "[ForgeStore] ✅ Delivered on login to " + playerName + ": " + resolvedCmd
                    );
                } catch (Exception e) {
                    plugin.getLogger().at(Level.WARNING).log(
                        "[ForgeStore] Failed to deliver command to " + playerName + ": " + e.getMessage()
                    );
                }
            }
        });
    }
}
