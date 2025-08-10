package io.github.nexuskdev.nexuskits.modules.lobby;

import com.velocitypowered.api.command.SimpleCommand;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.ServerConnection;
import com.velocitypowered.api.proxy.server.RegisteredServer;
import io.github.nexuskdev.nexuskits.NexusKit;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.format.NamedTextColor;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

public class LobbyCommand implements SimpleCommand {

    private final NexusKit plugin;
    private final ProxyServer server;
    private final Map<String, Object> lobbyConfig;

    public LobbyCommand(NexusKit plugin) {
        this.plugin = plugin;
        this.server = plugin.getServer();
        this.lobbyConfig = plugin.getConfigManager().getModuleConfig("lobby");
    }

    @Override
    public void execute(Invocation invocation) {
        // 2c: 服务器限制 (前置检查)
        if (invocation.source() instanceof Player player) {
            List<String> disabledServers = (List<String>) lobbyConfig.getOrDefault("disabled-servers", Collections.emptyList());
            if (!disabledServers.isEmpty()) {
                Optional<ServerConnection> currentServerOpt = player.getCurrentServer();
                if (currentServerOpt.isPresent()) {
                    String currentServerName = currentServerOpt.get().getServerInfo().getName();
                    if (disabledServers.contains(currentServerName)) {
                        player.sendMessage(getMessage("already-in-lobby"));
                        return;
                    }
                }
            }
        } else {
            // 命令发送者不是玩家
            invocation.source().sendMessage(getMessage("no-console"));
            return;
        }

        List<String> targetServers = (List<String>) lobbyConfig.getOrDefault("target-servers", Collections.emptyList());

        if (targetServers.isEmpty()) {
            player.sendMessage(getMessage("server-not-found"));
            plugin.getLogger().error("Lobby module error: 'target-servers' is not configured in lobby.yml!");
            return;
        }

        // 随机选择一个目标服务器
        String targetServerName = targetServers.get(ThreadLocalRandom.current().nextInt(targetServers.size()));
        Optional<RegisteredServer> targetServer = server.getServer(targetServerName);

        if (targetServer.isEmpty()) {
            player.sendMessage(getMessage("server-not-found"));
            plugin.getLogger().error("Lobby module error: Target server '" + targetServerName + "' not found in Velocity configuration!");
            return;
        }

        // 发送传送请求
        player.sendMessage(getMessage("success"));
        player.createConnectionRequest(targetServer.get()).fireAndForget();
    }

    @Override
    public boolean hasPermission(Invocation invocation) {
        // 2b: 权限检查
        String permission = (String) lobbyConfig.getOrDefault("permission", "nexuskits.command.lobby.default");
        return invocation.source().hasPermission(permission);
    }

    /**
     * 从配置中获取并解析 MiniMessage 格式的消息。
     * @param key 消息的键 (例如 "success")
     * @return 解析后的 Component
     */
    private Component getMessage(String key) {
        Map<String, String> messages = (Map<String, String>) lobbyConfig.get("messages");
        if (messages != null && messages.containsKey(key)) {
            return MiniMessage.miniMessage().deserialize(messages.get(key));
        }
        // 提供一个默认的、易于识别的备用消息
        return Component.text("Message '" + key + "' not found in lobby.yml!", NamedTextColor.RED);
    }
}