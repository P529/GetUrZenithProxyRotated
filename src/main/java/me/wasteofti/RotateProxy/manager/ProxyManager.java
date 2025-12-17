package me.wasteofti.RotateProxy.manager;

import com.google.gson.reflect.TypeToken;
import me.wasteofti.RotateProxy.RotateProxy;

import java.io.*;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class ProxyManager {
    private static ProxyManager instance;
    private final List<ProxyData> proxies = new ArrayList<>();
    private String currentProxyAddress = null;

    // Use a robust Gson instance from ZenithProxy if possible, or standard one
    private final com.google.gson.Gson gson = new com.google.gson.GsonBuilder().setPrettyPrinting().create();

    private ProxyManager() {
    }

    public static ProxyManager getInstance() {
        if (instance == null) {
            instance = new ProxyManager();
        }
        return instance;
    }

    public void loadProxies() {
        proxies.clear();

        // Ensure default config dir exists
        new File("plugins/config").mkdirs();

        String url = RotateProxy.PLUGIN_CONFIG.proxyRotation.proxyListUrl;
        RotateProxy.LOG.info("Loading proxies... Configured file path: {}",
                RotateProxy.PLUGIN_CONFIG.proxyRotation.proxyListFile);
        if (url != null && !url.isEmpty()) {
            downloadAndMergeProxies(url);
        } else {
            loadProxiesFromJson();
        }

        // Ping and Sort
        pingAndSortProxies();

        saveProxiesToJson(); // Save states including new pings

        RotateProxy.LOG.info("Loaded {} proxies. Sorted by usage and latency.", proxies.size());
    }

    private void downloadAndMergeProxies(String urlString) {
        RotateProxy.LOG.info("Downloading proxies from URL...");
        List<String> rawLines = new ArrayList<>();
        try {
            java.net.URL url = new java.net.URI(urlString).toURL();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(url.openStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (!line.trim().isEmpty())
                        rawLines.add(line.trim());
                }
            }
        } catch (Exception e) {
            RotateProxy.LOG.error("Failed to download proxies from URL: " + urlString, e);
            loadProxiesFromJson(); // Fallback
            return;
        }

        // Load existing to preserve 'used' status if needed, or we might reset?
        // Strategy: Load existing, merge new ones. If address exists, keep old state
        // (used/latency).
        // For simplicity: We will load existing JSON first.
        loadProxiesFromJson();

        int newCount = 0;
        for (String line : rawLines) {
            boolean exists = proxies.stream().anyMatch(p -> p.address.equals(line));
            if (!exists) {
                proxies.add(new ProxyData(line));
                newCount++;
            }
        }
        RotateProxy.LOG.info("Merged {} new proxies from URL.", newCount);
    }

    private void loadProxiesFromJson() {
        File file = new File(RotateProxy.PLUGIN_CONFIG.proxyRotation.proxyListFile);
        if (!file.exists())
            return;

        try (Reader reader = new FileReader(file)) {
            List<ProxyData> loaded = gson.fromJson(reader, new TypeToken<List<ProxyData>>() {
            }.getType());
            if (loaded != null) {
                proxies.clear(); // Clear memory before replacing, or merge?
                // Since this is "load", we usually replace or initial load.
                // But downloadAndMerge calls this first effectively.
                // Let's safe add.
                proxies.addAll(loaded);
            }
        } catch (IOException e) {
            RotateProxy.LOG.error("Failed to load proxies from JSON: " + file.getAbsolutePath(), e);
        }
    }

    private void saveProxiesToJson() {
        File file = new File(RotateProxy.PLUGIN_CONFIG.proxyRotation.proxyListFile);
        if (file.getParentFile() != null)
            file.getParentFile().mkdirs();

        try (Writer writer = new FileWriter(file)) {
            gson.toJson(proxies, writer);
        } catch (IOException e) {
            RotateProxy.LOG.error("Failed to save proxies to JSON", e);
        }

        // Also update text file for legacy/debugging if needed? No, user requested
        // switch to JSON.
    }

    private void pingAndSortProxies() {
        RotateProxy.LOG.info("Pinging {} proxies in parallel...", proxies.size());

        // Use a custom redundant pool or common pool? Common pull is easier.
        // We only ping unused proxies to save time? Or all?
        // User requested pinging all when downloading.

        long start = System.currentTimeMillis();
        // Parallel stream for speed
        proxies.parallelStream().forEach(this::pingProxy);

        long duration = System.currentTimeMillis() - start;
        RotateProxy.LOG.info("Ping check completed in {}ms.", duration);

        sortProxies();
    }

    private void pingProxy(ProxyData proxy) {
        if (proxy.used) {
            // Optional: Don't ping used ones? Or ping them anyway to see if they are good
            // again?
            // "Used" usually implies "burned" or "banned".
            // For now, let's skip pinging used ones to save resources unless user wants
            // re-check.
            return;
        }

        String host = null;
        int port = -1;

        try {
            // Reuse logic from applyProxyConfig to extract host/port/auth?
            // Or just parsing purely for socket connect.
            // Simplified parsing for ping:
            String core = proxy.address;
            if (core.contains("://"))
                core = core.split("://")[1];
            if (core.contains("@"))
                core = core.split("@")[1]; // remove user:pass@
            String[] hp = core.split(":");
            host = hp[0];
            port = Integer.parseInt(hp[1]);
        } catch (Exception e) {
            proxy.latency = -2; // Malformed
            return;
        }

        try (Socket socket = new Socket()) {
            long pStart = System.currentTimeMillis();
            socket.connect(new InetSocketAddress(host, port), 2000); // 2s timeout
            proxy.latency = System.currentTimeMillis() - pStart;
        } catch (IOException e) {
            proxy.latency = -1; // Unreachable
        }
        proxy.lastChecked = System.currentTimeMillis();
    }

    private void sortProxies() {
        proxies.sort(Comparator.comparing((ProxyData p) -> p.used) // False (unused) first
                .thenComparing(p -> {
                    if (p.latency < 0)
                        return Long.MAX_VALUE; // Unreachable at end
                    return p.latency;
                }));
    }

    public String getNextProxyAddress() {
        // Find first unused, reachable proxy
        for (ProxyData p : proxies) {
            if (!p.used && p.latency >= 0) {
                return p.address;
            }
        }
        return null;
    }

    public String rotateProxy() {
        if (currentProxyAddress != null) {
            markProxyUsed(currentProxyAddress);
        }

        String nextAddr = getNextProxyAddress();
        if (nextAddr != null) {
            RotateProxy.LOG.info("Rotating to proxy: {}", nextAddr);
            applyProxyConfig(nextAddr);
            markProxyUsed(nextAddr); // Temporarily mark used so we don't cycle back immediately?
            // Actually, usually "used" means "we are using it now".
            // BUT in this context, "used" meant "burned/banned".
            // Let's clarify: The user wants "used" to track proxies that have been rotated
            // *away* from?
            // "shift away from 2 files ... to one json ... and used"
            // Usually we mark as used immediately upon selection so subsequent rotations
            // don't pick it.

            // Wait, if we mark it used NOW, then if we crash and reload, it's used?
            // Yes, that's safer.
            setProxyUsed(nextAddr, true);
            currentProxyAddress = nextAddr;
            saveProxiesToJson();
            return nextAddr;
        } else {
            RotateProxy.LOG.warn("No usable proxies available.");
            return null;
        }
    }

    private void setProxyUsed(String address, boolean used) {
        for (ProxyData p : proxies) {
            if (p.address.equals(address)) {
                p.used = used;
                break;
            }
        }
    }

    private void markProxyUsed(String address) {
        setProxyUsed(address, true);
        saveProxiesToJson();
    }

    // Reuse parsing logic from before
    private void applyProxyConfig(String proxyStr) {
        var config = com.zenith.Globals.CONFIG.client.connectionProxy;
        config.enabled = true;

        // Handle host:port:user:pass format from Webshare
        if (proxyStr.contains(":") && !proxyStr.contains("@") && !proxyStr.contains("://")) {
            String[] parts = proxyStr.split(":");
            if (parts.length == 4) {
                config.type = org.geysermc.mcprotocollib.network.ProxyInfo.Type.HTTP;
                config.host = parts[0];
                config.port = Integer.parseInt(parts[1]);
                config.user = parts[2];
                config.password = parts[3];
                return;
            }
        }

        String[] parts = proxyStr.split("://");
        String core = parts[parts.length - 1];

        if (parts.length > 1) {
            String typeStr = parts[0].toUpperCase();
            try {
                config.type = org.geysermc.mcprotocollib.network.ProxyInfo.Type.valueOf(typeStr);
            } catch (IllegalArgumentException e) {
                config.type = org.geysermc.mcprotocollib.network.ProxyInfo.Type.SOCKS5;
            }
        } else {
            config.type = org.geysermc.mcprotocollib.network.ProxyInfo.Type.SOCKS5;
        }

        if (core.contains("@")) {
            String[] authSplit = core.split("@");
            String[] credentials = authSplit[0].split(":");
            config.user = credentials[0];
            config.password = credentials.length > 1 ? credentials[1] : "";
            core = authSplit[1];
        } else {
            config.user = "";
            config.password = "";
        }

        String[] hostPort = core.split(":");
        config.host = hostPort[0];
        config.port = Integer.parseInt(hostPort[1]);
    }

    public void reconnect() {
        java.util.concurrent.CompletableFuture.runAsync(() -> {
            try {
                Thread.sleep(1000);
                com.zenith.Proxy.getInstance().connectAndCatchExceptions();
            } catch (Exception e) {
                RotateProxy.LOG.error("Failed to reconnect", e);
            }
        });
    }
}
