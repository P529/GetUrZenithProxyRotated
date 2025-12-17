# GetUrZenithProxyRotated

A ZenithProxy plugin to automatically rotate proxies when you get kicked (IP limited) or manually via command.

## Features
- **Auto Rotation**: Automatically detects "IP limit" or "Rate Limit" kicks and switches proxies to reconnect instantly.
- **Manual Rotation**: Use `#proxy next` to switch manually.
- **Proxy Management**: 
  - Load proxies from a URL: `#proxy url <url>`
  - Automatic download and parallel pinging/sorting.
  - JSON storage (`proxies.json`) tracks latency and usage.
  - Prioritizes unused and low-latency proxies.

## Supported Kicks
- Generic "Lost connection" / "Disconnected" within 5s of joining (Heuristic for IP limit).
- "Authentication service unavailable" (Mojang Rate Limit).
- "RateLimiter disallowed request".

## Commands
- `#proxy next`: Rotate to the next best proxy.
- `#proxy url <url>`: Download proxies from the given URL, ping/sort them, and reload.

## Installation
1. Drop the jar into your ZenithProxy `plugins` folder.
2. Run the proxy once to generate config.
3. Configure your proxy list URL using `#proxy url ...` or manually edit `plugins/config/proxies.json`.
