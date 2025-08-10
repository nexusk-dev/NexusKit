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
        // 在这里注册 /lobby 命令
        plugin.getServer().getCommandManager().register(
                plugin.getServer().getCommandManager().metaBuilder("lobby").build(),
                new LobbyCommand()
        );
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