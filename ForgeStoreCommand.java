package net.forgestore.hytale.commands;

import com.hypixel.hytale.server.core.command.Command;
import com.hypixel.hytale.server.core.command.CommandContext;
import net.forgestore.hytale.ForgeStorePlugin;

import java.util.logging.Level;

/**
 * /fs command — ForgeStore administration command.
 *
 * Usage:
 *  /fs status          — Check API connection status
 *  /fs reload          — Reload config
 *  /fs test            — Test API connection
 *  /fs deliver <player> <packageId>  — Force deliver a package
 */
public class ForgeStoreCommand extends Command {

    private final ForgeStorePlugin plugin;

    public ForgeStoreCommand(ForgeStorePlugin plugin) {
        super("fs");
        this.plugin = plugin;
    }

    @Override
    public void execute(CommandContext ctx) {
        String[] args = ctx.getArgs();

        if (args.length == 0) {
            sendHelp(ctx);
            return;
        }

        switch (args[0].toLowerCase()) {

            case "status" -> {
                if (!plugin.getForgeStoreConfig().isConfigured()) {
                    ctx.sendMessage("§c[ForgeStore] Not configured. Edit plugins/ForgeStore/config.json");
                    return;
                }
                ctx.sendMessage("§a[ForgeStore] Checking connection...");
                plugin.getAPI().testConnectionAsync().thenAccept(ok -> {
                    if (ok) {
                        ctx.sendMessage("§a[ForgeStore] ✅ Connected! Store ID: " + plugin.getForgeStoreConfig().getStoreId());
                    } else {
                        ctx.sendMessage("§c[ForgeStore] ❌ Connection failed. Check your API key.");
                    }
                });
            }

            case "reload" -> {
                plugin.getForgeStoreConfig().reload();
                ctx.sendMessage("§a[ForgeStore] Config reloaded.");
            }

            case "test" -> {
                ctx.sendMessage("§a[ForgeStore] Testing API connection...");
                plugin.getAPI().testConnectionAsync().thenAccept(ok -> {
                    ctx.sendMessage(ok
                        ? "§a[ForgeStore] ✅ API connection successful!"
                        : "§c[ForgeStore] ❌ API connection failed. Check api_key in config.json"
                    );
                });
            }

            case "version" -> {
                ctx.sendMessage("§a[ForgeStore] Version 1.0.0 | forgestore.net");
            }

            default -> sendHelp(ctx);
        }
    }

    private void sendHelp(CommandContext ctx) {
        ctx.sendMessage("§6=== ForgeStore Commands ===");
        ctx.sendMessage("§e/fs status §7— Check API connection");
        ctx.sendMessage("§e/fs reload §7— Reload config.json");
        ctx.sendMessage("§e/fs test §7— Test API connection");
        ctx.sendMessage("§e/fs version §7— Plugin version");
        ctx.sendMessage("§7Docs: forgestore.net/docs/plugin-api");
    }
}
