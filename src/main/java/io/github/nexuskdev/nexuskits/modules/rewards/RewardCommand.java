package io.github.nexuskdev.nexuskits.modules.rewards;

import com.velocitypowered.api.command.SimpleCommand;
import com.velocitypowered.api.proxy.Player;
import io.github.nexuskdev.nexuskits.NexusKit;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import com.velocitypowered.api.proxy.ServerConnection;
import java.util.Optional;
import java.util.Set;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public class RewardCommand implements SimpleCommand {

    private final NexusKit plugin;
    private final RewardModule module;

    public RewardCommand(NexusKit plugin, RewardModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    @Override
    public void execute(Invocation invocation) {
        if (!(invocation.source() instanceof Player player)) {
            invocation.source().sendMessage(Component.text("This command can only be run by a player.", NamedTextColor.RED));
            return;
        }

        // --- 服务器限制逻辑开始 ---
        // 正确地从 RewardModule 获取启用的服务器列表
        List<String> enabledServers = module.getEnabledServers();

        if (enabledServers != null && !enabledServers.isEmpty()) { // 检查列表是否配置且不为空
            Optional<ServerConnection> currentServerOpt = player.getCurrentServer();
            if (currentServerOpt.isPresent()) {
                String currentServerName = currentServerOpt.get().getServerInfo().getName();
                // 如果当前服务器不在启用的列表中，则禁止执行
                if (!enabledServers.contains(currentServerName)) {
                    player.sendMessage(Component.text("You cannot use this command on this server.", NamedTextColor.RED));
                    return;
                }
            } else {
                // 如果玩家当前服务器信息不明，也禁止执行，或给出警告
                player.sendMessage(Component.text("Your current server could not be determined. Please try again.", NamedTextColor.RED));
                return;
            }
        }

        String[] args = invocation.arguments();
        String subCommand = args.length > 0 ? args[0].toLowerCase() : "info";

        switch (subCommand) {
            case "claim":
                if (!player.hasPermission("nexuskits.command.reward.claim")) {
                    sendNoPermissionMessage(player);
                    return;
                }
                handleClaim(player);
                break;

            case "list":
                if (!player.hasPermission("nexuskits.command.reward.list")) {
                    sendNoPermissionMessage(player);
                    return;
                }
                handleList(player);
                break;

            case "info":
            default:
                if (!player.hasPermission("nexuskits.command.reward.info")) {
                    sendNoPermissionMessage(player);
                    return;
                }
                handleInfo(player);
                break;
        }
    }

    private void handleInfo(Player player) {
        module.getStorage().getPlayerTimers(player.getUniqueId()).thenAccept(timers -> {
            long dailySeconds = timers.getOrDefault("daily_time", new PlayerTimerData("daily_time", 0, null, null)).getSecondsPlayed();
            long totalSeconds = timers.getOrDefault("total_time", new PlayerTimerData("total_time", 0, null, null)).getSecondsPlayed();

            player.sendMessage(Component.text("--- NexusKit Online Rewards ---", NamedTextColor.GOLD));

            player.sendMessage(Component.text("Today's Online Time: ", NamedTextColor.GRAY)
                    .append(Component.text(formatSeconds(dailySeconds), NamedTextColor.AQUA)));
            player.sendMessage(Component.text("Total Online Time: ", NamedTextColor.GRAY)
                    .append(Component.text(formatSeconds(totalSeconds), NamedTextColor.AQUA)));

            player.sendMessage(Component.empty());

            player.sendMessage(Component.text("/reward list", NamedTextColor.YELLOW)
                    .clickEvent(ClickEvent.runCommand("/reward list"))
                    .hoverEvent(HoverEvent.showText(Component.text("Click to view available rewards")))
                    .append(Component.text(" - View all rewards and your progress.", NamedTextColor.GRAY)));

            player.sendMessage(Component.text("/reward claim", NamedTextColor.YELLOW)
                    .clickEvent(ClickEvent.runCommand("/reward claim"))
                    .hoverEvent(HoverEvent.showText(Component.text("Click to claim all available rewards")))
                    .append(Component.text(" - Claim all available rewards.", NamedTextColor.GRAY)));
        });
    }

    // 改为 public static，方便外部类访问
    public static class PlayerRewardState {
        private final Map<String, PlayerTimerData> timers;
        private final Set<String> claimedRewards;

        public PlayerRewardState(Map<String, PlayerTimerData> timers, Set<String> claimedRewards) {
            this.timers = timers;
            this.claimedRewards = claimedRewards;
        }

        public Map<String, PlayerTimerData> timers() {
            return timers;
        }

        public Set<String> claimedRewards() {
            return claimedRewards;
        }
    }

    private void handleClaim(Player player) {
        module.getStorage().getPlayerTimers(player.getUniqueId())
                .thenCombineAsync(
                        module.getStorage().getClaimedRewards(player.getUniqueId()),
                        (timers, claimedRewards) -> new PlayerRewardState(timers, claimedRewards)
                )
                .thenAcceptAsync(state -> {
                    List<RewardItem> availableRewards = module.checkAvailableRewards(player, state.timers(), state.claimedRewards());

                    if (availableRewards.isEmpty()) {
                        player.sendMessage(Component.text("You have no rewards to claim right now.", NamedTextColor.YELLOW));
                        return;
                    }

                    player.sendMessage(Component.text("Claiming " + availableRewards.size() + " reward(s)...", NamedTextColor.GRAY));

                    List<CompletableFuture<Void>> claimFutures = new ArrayList<>();
                    for (RewardItem item : availableRewards) {
                        String poolId = module.getPoolIdForReward(item.id());
                        if (poolId != null) {
                            claimFutures.add(module.getStorage().claimReward(player.getUniqueId(), player.getUsername(), item.id(), poolId));
                            for (String command : item.commands()) {
                                module.dispatchRewardCommand(player, command);
                            }
                        }
                    }

                    CompletableFuture.allOf(claimFutures.toArray(new CompletableFuture[0]))
                            .thenRun(() -> player.sendMessage(Component.text("All available rewards have been claimed!", NamedTextColor.GREEN)));
                });
    }

    private void handleList(Player player) {
        module.getStorage().getPlayerTimers(player.getUniqueId())
                .thenCombineAsync(
                        module.getStorage().getClaimedRewards(player.getUniqueId()),
                        (timers, claimedRewardIds) -> {
                            player.sendMessage(Component.text("--- Online Rewards List ---", NamedTextColor.GOLD));

                            for (RewardPoolConfig pool : module.getRewardPoolConfigs()) {
                                Component poolTitle = Component.text("▶ " + pool.id(), NamedTextColor.YELLOW)
                                        .hoverEvent(HoverEvent.showText(Component.text(
                                                "Timer: " + pool.timerId() + "\nReset: " + pool.resetPeriod().name()
                                        )));
                                player.sendMessage(poolTitle);

                                PlayerTimerData relevantTimer = timers.getOrDefault(pool.timerId(), new PlayerTimerData(pool.timerId(), 0, null, null));
                                long playerTimeSeconds = relevantTimer.getSecondsPlayed();

                                for (RewardItem item : pool.rewards()) {
                                    long requiredSeconds = (long) item.time() * 60;

                                    Component statusComponent;
                                    Component progressComponent;

                                    if (claimedRewardIds.contains(item.id())) {
                                        statusComponent = Component.text("[✔ Claimed]", NamedTextColor.GREEN);
                                        progressComponent = Component.text(" - Already claimed in this period.", NamedTextColor.GRAY);
                                    } else if (playerTimeSeconds >= requiredSeconds) {
                                        statusComponent = Component.text("[✔ Claimable]", NamedTextColor.AQUA)
                                                .clickEvent(ClickEvent.runCommand("/reward claim"))
                                                .hoverEvent(HoverEvent.showText(Component.text("Click to claim!")));
                                        progressComponent = Component.text(" - Time requirement met!", NamedTextColor.GRAY);
                                    } else {
                                        statusComponent = Component.text("[✖ Not Met]", NamedTextColor.RED);
                                        long remainingSeconds = requiredSeconds - playerTimeSeconds;
                                        progressComponent = Component.text(" - Need " + formatSeconds(remainingSeconds) + " more.", NamedTextColor.GRAY);
                                    }

                                    player.sendMessage(Component.text("  - " + item.id() + ": ")
                                            .append(statusComponent)
                                            .append(progressComponent));
                                }
                            }
                            return null;
                        }
                );
    }

    private String formatSeconds(long seconds) {
        if (seconds < 0) seconds = 0;
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        if (hours > 0) {
            return String.format("%d hours, %d minutes", hours, minutes);
        } else {
            return String.format("%d minutes", minutes);
        }
    }

    @Override
    public boolean hasPermission(Invocation invocation) {
        return invocation.source().hasPermission("nexuskits.command.reward.info") ||
                invocation.source().hasPermission("nexuskits.command.reward.claim") ||
                invocation.source().hasPermission("nexuskits.command.reward.list");
    }

    private void sendNoPermissionMessage(Player player) {
        player.sendMessage(Component.text("You do not have permission to use this command.", NamedTextColor.RED));
    }
}
