package io.github.nexuskdev.nexuskits.modules.signin;

import io.github.nexuskdev.nexuskits.NexusKit;
import io.github.nexuskdev.nexuskits.modules.NexusModule;

public class SignInModule implements NexusModule {

    private final NexusKit plugin;
    private SignInStorage storage;

    public SignInModule(NexusKit plugin) {
        this.plugin = plugin;
    }

    @Override
    public void onEnable() {
        this.storage = new SignInStorage(plugin);
        plugin.getServer().getCommandManager().register(
                plugin.getServer().getCommandManager().metaBuilder("signin").build(),
                new SignInCommand(plugin, this)
        );
    }

    @Override
    public void onDisable() {
    }

    @Override
    public String getName() {
        return "SignIn";
    }

    public SignInStorage getStorage() {
        return storage;
    }
}