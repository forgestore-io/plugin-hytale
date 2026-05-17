package net.forgestore.hytale.model;

/**
 * Represents a pending command to execute on the server.
 * Fetched from the ForgeStore API queue.
 */
public class PendingCommand {

    public long   id;
    public String command;       // The command to execute, e.g. "give {player} vip_rank"
    public String player_name;   // Hytale player username
    public String player_uuid;   // Hytale player UUID (if available)
    public String package_name;  // ForgeStore package name
    public long   order_id;      // ForgeStore order ID
    public String created_at;

    /**
     * Get the command with the player name substituted.
     */
    public String getResolvedCommand() {
        if (command == null) return "";
        return command
            .replace("{player}", player_name != null ? player_name : "")
            .replace("{player_name}", player_name != null ? player_name : "")
            .replace("{uuid}", player_uuid != null ? player_uuid : "")
            .replace("{order_id}", String.valueOf(order_id))
            .replace("{package}", package_name != null ? package_name : "");
    }

    @Override
    public String toString() {
        return "PendingCommand{id=" + id + ", player=" + player_name + ", cmd=" + command + "}";
    }
}
