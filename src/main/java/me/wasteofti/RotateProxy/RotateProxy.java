package me.wasteofti.RotateProxy;

import com.zenith.plugin.api.Plugin;
import com.zenith.plugin.api.PluginAPI;
import com.zenith.plugin.api.ZenithProxyPlugin;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import me.wasteofti.RotateProxy.module.ProxyRotationModule;

@Plugin(id = "geturzenithproxyrotated", version = "1.0.0", description = "Get Your Zenith Proxy Rotated", url = "https://github.com/P529/GetUrZenithProxyRotated", authors = {
        "wasteofti" }, mcVersions = { "*" })
public class RotateProxy implements ZenithProxyPlugin {
    // public static for simple access from modules and commands
    // or alternatively, you could pass these around in constructors
    public static RotateProxyConfig PLUGIN_CONFIG;
    public static ComponentLogger LOG;

    @Override
    public void onLoad(PluginAPI pluginAPI) {
        LOG = pluginAPI.getLogger();
        LOG.info("RotateProxy Plugin loading...");
        // initialize any configurations before modules or commands might need to read
        // them
        PLUGIN_CONFIG = pluginAPI.registerConfig("rotateproxy", RotateProxyConfig.class);
        LOG.info("Config loaded. Proxy list file path: {}", PLUGIN_CONFIG.proxyRotation.proxyListFile);
        pluginAPI.registerModule(new me.wasteofti.RotateProxy.module.ProxyRotationModule());
        pluginAPI.registerCommand(new me.wasteofti.RotateProxy.command.ProxyCommand());
        LOG.info("RotateProxy Plugin loaded!");
    }
}
