package me.wasteofti.RotateProxy.module;

import com.github.rfresh2.EventConsumer;
import com.zenith.event.client.ClientDisconnectEvent;
import com.zenith.module.api.Module;
import me.wasteofti.RotateProxy.RotateProxy;
import me.wasteofti.RotateProxy.manager.ProxyManager;

import java.util.List;

import static com.github.rfresh2.EventConsumer.of;

public class ProxyRotationModule extends Module {

    @Override
    public boolean enabledSetting() {
        return RotateProxy.PLUGIN_CONFIG.proxyRotation.enabled;
    }

    @Override
    public List<EventConsumer<?>> registerEvents() {
        return List.of(
                of(ClientDisconnectEvent.class, this::handleDisconnect));
    }

    private void handleDisconnect(ClientDisconnectEvent event) {
        String reason = event.reason();

        // Heuristic check for 2b2t IP limit kick:
        // - Immediate disconnect (online <= 3s)
        // - Generic "Lost connection" or "Disconnected" message
        long onlineSeconds = event.onlineDuration().toSeconds();
        if (onlineSeconds <= 3
                && (reason.contains("You have lost connection to the server") || reason.contains("Disconnected"))) {
            info("Detected heuristic IP limit kick (Duration: {}s, Reason: {}). Rotating...", onlineSeconds, reason);
            if (ProxyManager.getInstance().rotateProxy() != null) {
                ProxyManager.getInstance().reconnect();
            }
        }
    }

    @Override
    public void onEnable() {
        ProxyManager.getInstance().loadProxies();
    }
}
