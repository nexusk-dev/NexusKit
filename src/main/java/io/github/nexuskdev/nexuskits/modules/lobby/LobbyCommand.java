package io.github.nexuskdev.nexuskits.modules.lobby;

import com.velocitypowered.api.command.SimpleCommand;
import com.velocitypowered.api.proxy.Player;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

public class LobbyCommand implements SimpleCommand {

    @Override
    public void execute(Invocation invocation) {
        if (!(invocation.source() instanceof Player player)) {
            invocation.source().sendMessage(Component.text("This command can only be run by a player.", NamedTextColor.RED));
            return;
        }

        // 目前只发送一条消息，传送逻辑将在连接数据库后实现
        player.sendMessage(Component.text("You would have been sent to the lobby!", NamedTextColor.GREEN));
    }
}