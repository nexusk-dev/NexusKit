package io.github.nexuskdev.nexuskits.modules.lobby;

import io.github.nexuskdev.nexuskits.NexusKit;
import io.github.nexuskdev.nexuskits.modules.NexusModule;

public class LobbyModule implements NexusModule {

    private final NexusKit plugin;

    public LobbyModule(NexusKit plugin) {
        this.plugin = plugin;
    }

    @Override
    public void onEnable() {
        // 使用和 SignInModule 完全相同的 .metaBuilder() 方式来注册命令
        plugin.getServer().getCommandManager().register(
                plugin.getServer().getCommandManager().metaBuilder("lobby").build(),
                new LobbyCommand(plugin)
        );

        plugin.getLogger().info("Successfully registered /lobby commands.");
    }

    @Override
    public void onDisable() {
        // Velocity 目前没有一个简单的方法来注销命令，所以我们留空或只打印日志
        plugin.getLogger().info("LobbyModule disabled. Commands will remain registered until restart.");
    }

    @Override
    public String getName() {
        return "Lobby";
    }
}