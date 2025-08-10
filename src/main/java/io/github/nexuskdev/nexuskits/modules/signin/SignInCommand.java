package io.github.nexuskdev.nexuskits.modules.signin;

import com.velocitypowered.api.command.SimpleCommand;
import com.velocitypowered.api.proxy.Player;
import io.github.nexuskdev.nexuskits.NexusKit;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import com.google.common.io.ByteArrayDataOutput; // 新增 import
import com.google.common.io.ByteStreams; // 新增 import
import com.velocitypowered.api.proxy.ServerConnection; // 新增 import
import java.util.Optional; // 新增 import
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Collections; // <--- 确保有这个 import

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

        Map<String, Object> signInConfig = plugin.getConfigManager().getModuleConfig("signin");
        // 安全地获取列表，防止配置缺失导致错误
        List<String> disabledServers = (List<String>) signInConfig.getOrDefault("disabled-servers", Collections.emptyList());

        // 如果列表不为空，才进行检查
        if (!disabledServers.isEmpty()) {
            Optional<ServerConnection> serverConnectionOpt = player.getCurrentServer();
            if (serverConnectionOpt.isPresent()) {
                String currentServerName = serverConnectionOpt.get().getServerInfo().getName();
                // 检查当前服务器是否在禁用列表中
                if (disabledServers.contains(currentServerName)) {
                    // 你可以在这里添加一个可配置的提示消息
                    player.sendMessage(Component.text("You cannot use this command on this server.", NamedTextColor.RED));
                    return; // 发现处于禁用服务器，立即停止执行
                }
            }
        }

        module.getStorage().getPlayerData(player.getUniqueId()).thenAccept(playerData -> {
            LocalDate today = LocalDate.now();

            // 情况A: 新玩家
            if (playerData == null) {
                SignInData newPlayerData = new SignInData(player.getUniqueId(), player.getUsername(), today, 1, 1);
                player.sendMessage(Component.text("Welcome! This is your first sign-in. Total: 1, Consecutive: 1.", NamedTextColor.GREEN));

                // 保存并触发奖励
                saveAndReward(player, newPlayerData);
                return;
            }

            // 情况B: 老玩家
            // 子情况B1: 今天已签到
            if (playerData.getLastSignInDate().isEqual(today)) {
                player.sendMessage(Component.text("You have already signed in today!", NamedTextColor.YELLOW));
                return; // 直接结束，不做任何事
            }

            // 子情况B2: 今天未签到，更新数据
            LocalDate yesterday = today.minusDays(1);
            if (playerData.getLastSignInDate().isEqual(yesterday)) {
                playerData.setConsecutiveDays(playerData.getConsecutiveDays() + 1); // 连续签到
            } else {
                playerData.setConsecutiveDays(1); // 连续中断
            }
            playerData.setTotalDays(playerData.getTotalDays() + 1);
            playerData.setLastSignInDate(today);
            playerData.setUsername(player.getUsername()); // 顺便更新名字

            String message = String.format("Sign-in successful! Total: %d, Consecutive: %d.",
                    playerData.getTotalDays(), playerData.getConsecutiveDays());
            player.sendMessage(Component.text(message, NamedTextColor.GREEN));

            // 保存并触发奖励
            saveAndReward(player, playerData);
        });
    }

    /**
     * 辅助方法，用于统一处理保存数据和发放奖励的逻辑。
     * @param player 玩家
     * @param data 要保存和检查的玩家数据
     */
    private void saveAndReward(Player player, SignInData data) {
        module.getStorage().savePlayerData(data).thenAccept(success -> {
            if (success) {
                plugin.getLogger().info("Successfully saved sign-in data for " + player.getUsername());
                // 只有在数据成功保存后才发放奖励
                checkAndDispatchRewards(player, data.getTotalDays());
            } else {
                plugin.getLogger().warn("Failed to save sign-in data for " + player.getUsername());
            }
        });
    }

    /**
     * 检查并执行签到奖励（包括每日奖励和里程碑奖励）。
     * @param player 玩家对象
     * @param totalDays 玩家的总签到天数
     */
    private void checkAndDispatchRewards(Player player, int totalDays) {
        Map<String, Object> signInConfig = plugin.getConfigManager().getModuleConfig("signin");
        Map<String, Object> rewardsConfig = (Map<String, Object>) signInConfig.get("rewards");

        if (rewardsConfig == null || rewardsConfig.isEmpty()) {
            return; // 没有配置任何奖励
        }

        // --- 1. 执行每日奖励 ---
        Object dailyRewardsObj = rewardsConfig.get("daily");
        if (dailyRewardsObj instanceof List) {
            List<String> dailyCommands = (List<String>) dailyRewardsObj;
            plugin.getLogger().info("Dispatching daily sign-in rewards for " + player.getUsername());
            for (String command : dailyCommands) {
                executeRewardCommand(player, command);
            }
        }

        // --- 2. 检查并执行里程碑奖励 ---
        Object milestonesObj = rewardsConfig.get("milestones");
        if (milestonesObj instanceof Map) {
            Map<Object, Object> milestones = (Map<Object, Object>) milestonesObj;

            for (Map.Entry<Object, Object> entry : milestones.entrySet()) {
                int requiredDays;
                try {
                    requiredDays = Integer.parseInt(entry.getKey().toString());
                } catch (NumberFormatException e) {
                    plugin.getLogger().warn("Invalid day number in signin.yml milestones: " + entry.getKey());
                    continue;
                }

                if (totalDays == requiredDays) {
                    plugin.getLogger().info("Dispatching milestone reward for " + player.getUsername() + " (Day " + totalDays + ")");
                    Object milestoneCommandsObj = entry.getValue();
                    if (milestoneCommandsObj instanceof List) {
                        List<String> milestoneCommands = (List<String>) milestoneCommandsObj;
                        for (String command : milestoneCommands) {
                            executeRewardCommand(player, command);
                        }
                    }
                    break;
                }
            }
        }
    }

    /**
     * 辅助方法，用于执行单条奖励命令。
     * @param player 玩家
     * @param commandTemplate 带占位符的命令模板
     */
    private void executeRewardCommand(Player player, String commandTemplate) {
        if (commandTemplate == null || commandTemplate.isEmpty()) {
            return;
        }
        String commandToRun = commandTemplate.replace("{player}", player.getUsername());

        // 获取玩家当前所在的服务器连接
        Optional<ServerConnection> serverConnection = player.getCurrentServer();
        if (serverConnection.isEmpty()) {
            plugin.getLogger().warn("Could not find server for player " + player.getUsername() + " to dispatch reward command.");
            return;
        }

        // 构建插件消息
        ByteArrayDataOutput out = ByteStreams.newDataOutput();
        out.writeUTF("DispatchCommand"); // 写入子通道
        out.writeUTF(commandToRun);      // 写入命令

        // 发送消息到玩家所在的服务器
        serverConnection.get().sendPluginMessage(NexusKit.NEXUS_CHANNEL, out.toByteArray());

        plugin.getLogger().info("Dispatched command '" + commandToRun + "' to server " + serverConnection.get().getServerInfo().getName() + " for player " + player.getUsername());
    }
}