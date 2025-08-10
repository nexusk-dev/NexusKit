package io.github.nexuskdev.nexuskits.modules.rewards;

import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.DisconnectEvent;
import com.velocitypowered.api.event.player.ServerConnectedEvent;
import com.velocitypowered.api.proxy.Player;
import io.github.nexuskdev.nexuskits.NexusKit;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import com.velocitypowered.api.proxy.ServerConnection;
import java.util.Collections;
import java.util.Optional;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class RewardListener {

    private final NexusKit plugin;
    private final RewardModule module;
    private final Set<UUID> notifiedPlayers = ConcurrentHashMap.newKeySet();

    public RewardListener(NexusKit plugin, RewardModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    @Subscribe
    public void onServerConnected(ServerConnectedEvent event) {
        Player player = event.getPlayer();
        plugin.getServer().getScheduler().buildTask(plugin, () -> {
            checkAndNotify(player);
        }).delay(3, java.util.concurrent.TimeUnit.SECONDS).schedule();
    }

    public void checkAndNotify(Player player) {
        if (notifiedPlayers.contains(player.getUniqueId()) || !player.isActive()) {
            return;
        }

        List<String> enabledServers = module.getEnabledServers();
        if (enabledServers != null && !enabledServers.isEmpty()) {
            Optional<ServerConnection> serverOpt = player.getCurrentServer();
            // 如果玩家当前服务器不在 enabledServers 列表中
            if (serverOpt.isEmpty() || !enabledServers.contains(serverOpt.get().getServerInfo().getName())) {
                return; // <--- 关键在这里！直接返回，不执行后续操作
            }
        }
        // --- 服务器限制逻辑结束 ---

        // 使用 thenCombineAsync 来并行获取数据并合并结果
        module.getStorage().getPlayerTimers(player.getUniqueId())
                .thenCombineAsync(
                        module.getStorage().getClaimedRewards(player.getUniqueId()),
                        // 使用正确的引用方式：RewardCommand.PlayerRewardState::new
                        RewardCommand.PlayerRewardState::new
                )
                .thenAcceptAsync(state -> {
                    List<RewardItem> availableRewards =
                            module.checkAvailableRewards(player, state.timers(), state.claimedRewards());

                    if (!availableRewards.isEmpty()) {
                        player.sendMessage(Component.text("You have ", NamedTextColor.GRAY)
                                .append(Component.text(availableRewards.size(), NamedTextColor.AQUA))
                                .append(Component.text(" rewards available to claim!", NamedTextColor.GRAY)));

                        player.sendMessage(Component.text("Click here", NamedTextColor.GREEN)
                                .clickEvent(ClickEvent.runCommand("/reward claim"))
                                .hoverEvent(HoverEvent.showText(Component.text("Click to claim your rewards!")))
                                .append(Component.text(" or type ", NamedTextColor.GRAY))
                                .append(Component.text("/reward claim", NamedTextColor.YELLOW))
                                .append(Component.text(" to claim them.", NamedTextColor.GRAY)));

                        notifiedPlayers.add(player.getUniqueId());
                    }
                });
    }

    // 将 onPlayerDisconnect 移动到这里，职责更清晰
    @Subscribe
    public void onPlayerDisconnect(DisconnectEvent event) {
        notifiedPlayers.remove(event.getPlayer().getUniqueId());
    }
}