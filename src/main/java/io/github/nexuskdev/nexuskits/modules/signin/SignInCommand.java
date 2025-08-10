package io.github.nexuskdev.nexuskits.modules.signin;

import com.velocitypowered.api.command.SimpleCommand;
import com.velocitypowered.api.proxy.Player;
import io.github.nexuskdev.nexuskits.NexusKit;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public class SignInCommand implements SimpleCommand {

    private final NexusKit plugin;
    private final SignInModule module;

    public SignInCommand(NexusKit plugin, SignInModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    @Override
    public void execute(Invocation invocation) {
        if (!(invocation.source() instanceof Player player)) {
            invocation.source().sendMessage(Component.text("This command can only be run by a player.", NamedTextColor.RED));
            return;
        }

        // 所有数据库操作都是异步的，所以我们使用 .thenAccept() 来处理结果
        module.getStorage().getPlayerData(player.getUniqueId()).thenAccept(playerData -> {
            LocalDate today = LocalDate.now();

            // 玩家第一次签到
            if (playerData == null) {
                playerData = new SignInData(player.getUniqueId(), player.getUsername(), today, 1, 1);
                player.sendMessage(Component.text("Welcome! This is your first sign-in. Total: 1, Consecutive: 1.", NamedTextColor.GREEN));
            } else {
                // 检查今天是否已经签到
                if (playerData.getLastSignInDate().isEqual(today)) {
                    player.sendMessage(Component.text("You have already signed in today!", NamedTextColor.YELLOW));
                    return; // 结束执行
                }

                LocalDate yesterday = today.minusDays(1);
                // 检查是否是连续签到
                if (playerData.getLastSignInDate().isEqual(yesterday)) {
                    playerData.setConsecutiveDays(playerData.getConsecutiveDays() + 1);
                } else {
                    // 连续签到中断
                    playerData.setConsecutiveDays(1);
                }

                playerData.setTotalDays(playerData.getTotalDays() + 1);
                playerData.setLastSignInDate(today);
                playerData.setUsername(player.getUsername()); // 更新玩家名

                String message = String.format("Sign-in successful! Total: %d, Consecutive: %d.",
                        playerData.getTotalDays(), playerData.getConsecutiveDays());
                player.sendMessage(Component.text(message, NamedTextColor.GREEN));
            }

            // 将更新后的数据保存回数据库
            module.getStorage().savePlayerData(playerData);
        });
    }
}