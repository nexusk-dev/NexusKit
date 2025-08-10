package io.github.nexuskdev.nexuskits.modules.signin;

import com.velocitypowered.api.command.CommandSource;
import com.velocitypowered.api.command.SimpleCommand;
import io.github.nexuskdev.nexuskits.NexusKit;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

public class SignInAdminCommand implements SimpleCommand {

    private final NexusKit plugin;
    private final SignInModule module;

    public SignInAdminCommand(NexusKit plugin, SignInModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    @Override
    public void execute(Invocation invocation) {
        CommandSource source = invocation.source();
        String[] args = invocation.arguments();

        if (args.length < 2) {
            sendUsage(source);
            return;
        }

        String targetPlayerName = args[0];
        String action = args[1].toLowerCase();

        // --- 新的、修正后的代码 ---
        module.getStorage().getPlayerDataByUsername(targetPlayerName).thenAccept(playerData -> {
            // 数据库查询完成后，我们把后续的所有处理逻辑也作为一个异步任务提交
            // 这样可以确保即使后续逻辑很复杂，也不会阻塞 Netty 的事件线程
            plugin.getServer().getScheduler().buildTask(plugin, () -> {
                // 如果是 reset 操作
                if (action.equals("reset")) {
                    if (playerData == null) {
                        source.sendMessage(Component.text("Player '" + targetPlayerName + "' has no sign-in data to reset.", NamedTextColor.YELLOW));
                        return;
                    }
                    handleReset(source, targetPlayerName, playerData);
                    return;
                }

                // 对于其他操作，需要更多参数
                if (args.length < 4) {
                    sendUsage(source);
                    return;
                }
                if (playerData == null) {
                    source.sendMessage(Component.text("Player '" + targetPlayerName + "' must sign in at least once before their data can be modified.", NamedTextColor.RED));
                    return;
                }

                String field = args[2].toLowerCase();
                String value = args[3];

                handleModify(source, targetPlayerName, playerData, action, field, value);
            }).schedule();
        });
    }

    private void handleReset(CommandSource source, String playerName, SignInData data) {
        module.getStorage().deletePlayerData(data.getUuid()).thenAccept(success -> {
            if (success) {
                source.sendMessage(Component.text("Successfully reset sign-in data for " + playerName, NamedTextColor.GREEN));
            } else {
                source.sendMessage(Component.text("Failed to reset data for " + playerName, NamedTextColor.RED));
            }
        });
    }

    private void handleModify(CommandSource source, String playerName, SignInData data, String action, String field, String valueStr) {
        try {
            int value;
            switch (field) {
                case "total":
                    value = Integer.parseInt(valueStr);
                    data.setTotalDays(action.equals("set") ? value : data.getTotalDays() + value);
                    break;
                case "consecutive":
                    value = Integer.parseInt(valueStr);
                    data.setConsecutiveDays(action.equals("set") ? value : data.getConsecutiveDays() + value);
                    break;
                case "date":
                    if (!action.equals("set")) {
                        source.sendMessage(Component.text("'date' field can only be 'set'.", NamedTextColor.RED));
                        return;
                    }
                    data.setLastSignInDate(LocalDate.parse(valueStr)); // Format: YYYY-MM-DD
                    break;
                default:
                    source.sendMessage(Component.text("Invalid field. Use 'total', 'consecutive', or 'date'.", NamedTextColor.RED));
                    return;
            }
        } catch (NumberFormatException | DateTimeParseException e) {
            source.sendMessage(Component.text("Invalid value format!", NamedTextColor.RED));
            return;
        }

        module.getStorage().savePlayerData(data).thenAccept(success -> {
            if (success) {
                source.sendMessage(Component.text("Successfully updated '" + field + "' for " + playerName, NamedTextColor.GREEN));
            } else {
                source.sendMessage(Component.text("Failed to update data for " + playerName, NamedTextColor.RED));
            }
        });
    }

    @Override
    public boolean hasPermission(Invocation invocation) {
        return invocation.source().hasPermission("nexuskits.signin.admin");
    }

    private void sendUsage(CommandSource source) {
        source.sendMessage(Component.text("--- NexusKit Sign-In Admin ---", NamedTextColor.GOLD));
        source.sendMessage(Component.text("/signinadmin <player> set <field> <value>", NamedTextColor.YELLOW));
        source.sendMessage(Component.text("/signinadmin <player> add <field> <value>", NamedTextColor.YELLOW));
        source.sendMessage(Component.text("/signinadmin <player> reset", NamedTextColor.YELLOW));
        source.sendMessage(Component.text("Fields: total, consecutive, date (YYYY-MM-DD)", NamedTextColor.GRAY));
    }
}