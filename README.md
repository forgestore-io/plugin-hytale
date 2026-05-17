# ForgeStore — Hytale Plugin

Integrates your Hytale server with [ForgeStore](https://forgestore.net) for automatic purchase delivery.

## Requirements

- Hytale Server (Early Access)
- Java 25+
- ForgeStore account — [forgestore.net](https://forgestore.net)

## Installation

1. Download `ForgeStore.jar` from your ForgeStore dashboard → Plugins
2. Drop it in your server's `mods/` directory
3. Start the server once — it will generate `plugins/ForgeStore/config.json`
4. Stop the server and edit `config.json`:

```json
{
  "api_key": "YOUR_API_KEY_FROM_FORGESTORE",
  "store_id": "YOUR_STORE_ID",
  "api_url": "https://forgestore.net/api/v1",
  "poll_interval": 30,
  "debug_mode": false
}
```

5. Restart — you should see `[ForgeStore] ✅ Connected to ForgeStore API`

## How it works

Every `poll_interval` seconds (default 30s), the plugin fetches pending purchase commands from the ForgeStore API and executes them on your server.

When a player buys a package on your store, ForgeStore queues the delivery commands. Your plugin fetches and executes them automatically — even if the player was offline at the time of purchase (commands are delivered on next login).

## Commands

| Command | Description |
|---------|-------------|
| `/fs status` | Check API connection |
| `/fs reload` | Reload config.json |
| `/fs test` | Test API connection |
| `/fs version` | Plugin version |

## Package setup on ForgeStore

In your ForgeStore dashboard, set up delivery commands for each package. Use these variables:

| Variable | Description |
|----------|-------------|
| `{player}` | Player username |
| `{player_name}` | Player username (alias) |
| `{uuid}` | Player UUID |
| `{order_id}` | ForgeStore order ID |
| `{package}` | Package name |

**Example commands:**
```
give {player} hytale:cosmetic_wings 1
rank add {player} vip
title give {player} supporter
```

## Building from source

```bash
git clone https://github.com/forgestore/hytale-plugin
cd hytale-plugin
./gradlew jar
# Output: build/libs/ForgeStore-1.0.0.jar
```

## Support

- Discord: [discord.gg/km6buD6DeK](https://discord.gg/km6buD6DeK)
- Docs: [forgestore.net/docs/plugin-api](https://forgestore.net/docs/plugin-api)
- Email: support@forgestore.net
