package me.wasteofti.RotateProxy.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.zenith.command.api.Command;
import com.zenith.command.api.CommandCategory;
import com.zenith.command.api.CommandContext;
import com.zenith.command.api.CommandUsage;
import me.wasteofti.RotateProxy.manager.ProxyManager;

public class ProxyCommand extends Command {
    @Override
    public CommandUsage commandUsage() {
        return CommandUsage.builder()
                .name("proxy")
                .category(CommandCategory.MODULE)
                .description("Manage proxy rotation")
                .usageLines("next", "url <url>")
                .build();
    }

    @Override
    public LiteralArgumentBuilder<CommandContext> register() {
        return command("proxy")
                .then(literal("next")
                        .executes(context -> {
                            String nextProxy = ProxyManager.getInstance().rotateProxy();
                            if (nextProxy != null) {
                                context.getSource().getEmbed()
                                        .title("Proxy Rotation")
                                        .description("Rotating to next proxy: `" + nextProxy + "`")
                                        .successColor();
                            } else {
                                context.getSource().getEmbed()
                                        .title("Proxy Rotation Failed")
                                        .description("No proxies available to rotate to.")
                                        .errorColor();
                            }
                            return OK;
                        }))
                .then(literal("url")
                        .then(argument("url", com.mojang.brigadier.arguments.StringArgumentType.greedyString())
                                .executes(context -> {
                                    String url = com.mojang.brigadier.arguments.StringArgumentType.getString(context,
                                            "url");
                                    me.wasteofti.RotateProxy.RotateProxy.PLUGIN_CONFIG.proxyRotation.proxyListUrl = url;
                                    com.zenith.Globals.saveConfigAsync();

                                    context.getSource().getEmbed()
                                            .title("Proxy URL Updated")
                                            .description("Updated proxy URL.\nDownloading proxies...")
                                            .successColor();

                                    java.util.concurrent.CompletableFuture.runAsync(() -> {
                                        ProxyManager.getInstance().loadProxies();
                                    });

                                    return OK;
                                })));
    }
}
