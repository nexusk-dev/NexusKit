package io.github.nexuskdev.nexuskits.modules.rewards;

import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.scheduler.ScheduledTask;
import io.github.nexuskdev.nexuskits.NexusKit;
import io.github.nexuskdev.nexuskits.modules.NexusModule;
import com.google.common.io.ByteArrayDataOutput;
import com.google.common.io.ByteStreams;
import java.util.Set;
import java.util.stream.Collectors;
import java.sql.Timestamp;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.UUID;
import com.google.common.io.ByteArrayDataOutput; // (可能需要)
import com.google.common.io.ByteStreams; // (可能需要)
import java.util.concurrent.CompletableFuture;
import com.velocitypowered.api.command.CommandMeta;

import com.velocitypowered.api.event.Subscribe;

public class RewardModule implements NexusModule {

    private final NexusKit plugin;
    private RewardStorage storage;
    private ScheduledTask rewardTask;
    private RewardListener listener;

    // 从配置加载的设置
    private int timerIntervalMinutes;
    private List<String> enabledServers;
    private List<TimerConfig> timerConfigs;
    private List<RewardPoolConfig> rewardPoolConfigs;


    public RewardModule(NexusKit plugin) {
        this.plugin = plugin;
    }

    @Override
    public void onEnable() {
        this.storage = new RewardStorage(plugin);
        if (!loadConfig()) {
            plugin.getLogger().error("Failed to load RewardModule configuration. The module will not be enabled.");
            return;
        }
        startRewardTimer();
        // 注册事件监听器
        this.listener = new RewardListener(plugin, this);
        plugin.getServer().getEventManager().register(plugin, listener);

        // 使用和 SignInModule 完全相同的 .metaBuilder() 方式来注册命令
        plugin.getServer().getCommandManager().register(
                plugin.getServer().getCommandManager().metaBuilder("reward").build(),
                new RewardCommand(plugin, this)
        );

        plugin.getLogger().info("Successfully registered /reward commands.");
        plugin.getLogger().info("RewardModule enabled and timer started.");
    }


    @Override
    public void onDisable() {
        if (rewardTask != null) {
            rewardTask.cancel();
            plugin.getLogger().info("Reward timer task cancelled.");
        }
        plugin.getLogger().info("RewardModule disabled.");
    }

    @Override
    public String getName() {
        return "Reward";
    }

    public RewardStorage getStorage() {
        return storage;
    }

    private boolean loadConfig() {
        Map<String, Object> config = plugin.getConfigManager().getModuleConfig("rewards");
        if (config.isEmpty()) return false;

        this.timerIntervalMinutes = (int) config.getOrDefault("timer-interval-minutes", 5);
        this.enabledServers = (List<String>) config.getOrDefault("enabled-servers", Collections.emptyList());

        // 解析 Timers
        this.timerConfigs = new ArrayList<>();
        Map<String, Map<String, String>> timersMap = (Map<String, Map<String, String>>) config.get("timers");
        if (timersMap != null) {
            timersMap.forEach((id, timerData) -> {
                timerConfigs.add(new TimerConfig(id, ResetPeriod.fromString(timerData.get("reset-period"))));
            });
        }

        // 解析 Reward Pools
        this.rewardPoolConfigs = new ArrayList<>();
        Map<String, Map<String, Object>> poolsMap = (Map<String, Map<String, Object>>) config.get("reward-pools");
        if (poolsMap != null) {
            poolsMap.forEach((id, poolData) -> {
                List<RewardItem> rewardItems = new ArrayList<>();
                List<Map<String, Object>> rewardsList = (List<Map<String, Object>>) poolData.get("rewards");
                if (rewardsList != null) {
                    rewardsList.forEach(rewardMap -> {
                        rewardItems.add(new RewardItem(
                                (String) rewardMap.get("id"),
                                (int) rewardMap.get("time"),
                                (List<String>) rewardMap.get("commands")
                        ));
                    });
                }
                rewardPoolConfigs.add(new RewardPoolConfig(
                        id,
                        (String) poolData.get("timer-id"),
                        ResetPeriod.fromString((String) poolData.get("reset-period")),
                        rewardItems
                ));
            });
        }

        plugin.getLogger().info("Loaded " + timerConfigs.size() + " timers and " + rewardPoolConfigs.size() + " reward pools.");
        return true;
    }

    private void startRewardTimer() {
        long intervalSeconds = TimeUnit.MINUTES.toSeconds(this.timerIntervalMinutes);

        this.rewardTask = plugin.getServer().getScheduler().buildTask(plugin, this::runTimerTask)
                .delay(intervalSeconds, TimeUnit.SECONDS)
                .repeat(intervalSeconds, TimeUnit.SECONDS)
                .schedule();
    }

    private void runTimerTask() {
        // 如果没有配置计时器，则不执行任何操作
        if (timerConfigs.isEmpty()) {
            return;
        }

        for (Player player : plugin.getServer().getAllPlayers()) {
            // 服务器检查
            boolean isServerEnabled = enabledServers.isEmpty() ||
                    player.getCurrentServer()
                            .map(s -> enabledServers.contains(s.getServerInfo().getName()))
                            .orElse(false);

            if (!isServerEnabled) {
                continue; // 玩家不在有效服务器，跳过
            }

            // 异步处理每个玩家
            processPlayer(player);
        }
    }

    private void processPlayer(Player player) {
        // 异步获取数据
        storage.getPlayerTimers(player.getUniqueId()).thenAccept(playerTimers -> {
            // 获取数据后，将后续的所有处理逻辑也作为一个异步任务提交
            plugin.getServer().getScheduler().buildTask(plugin, () -> {
                long secondsToAdd = TimeUnit.MINUTES.toSeconds(this.timerIntervalMinutes);
                Timestamp now = new Timestamp(System.currentTimeMillis());

                for (TimerConfig timerConfig : timerConfigs) {
                    PlayerTimerData timerData = playerTimers.get(timerConfig.id());

                    // 如果玩家没有这个计时器的数据，则创建新的
                    if (timerData == null) {
                        timerData = new PlayerTimerData(timerConfig.id(), 0, now, now);
                        playerTimers.put(timerConfig.id(), timerData);
                    }

                    // 检查是否需要重置
                    if (shouldReset(timerData.getPeriodStart(), timerConfig.resetPeriod())) {
                        timerData.setSecondsPlayed(0);
                        timerData.setPeriodStart(now);
                    }

                    // 增加时间
                    timerData.setSecondsPlayed(timerData.getSecondsPlayed() + secondsToAdd);
                    // 异步保存更新后的单个计时器数据
                    storage.savePlayerTimer(player.getUniqueId(), player.getUsername(), timerData);
                }

                // 更新完数据后，调用监听器的检查和提醒方法
                if (listener != null) {
                    listener.checkAndNotify(player);
                }
            }).schedule();
        });
    }

    private boolean shouldReset(Timestamp periodStart, ResetPeriod period) {
        LocalDate startDate = periodStart.toLocalDateTime().toLocalDate();
        LocalDate today = LocalDate.now();

        switch (period) {
            case NEVER:
                return false;
            case DAILY:
                return !startDate.isEqual(today);
            case WEEKLY:
                // 周一作为一周的开始
                LocalDate startOfWeekForStartDate = startDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                LocalDate startOfWeekForToday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                return !startOfWeekForStartDate.isEqual(startOfWeekForToday);
            case MONTHLY:
                return startDate.getMonth() != today.getMonth() || startDate.getYear() != today.getYear();
            default:
                return false;
        }
    }

    /**
     * 检查一个玩家当前有哪些可领取的奖励。
     * @param player 玩家
     * @param playerTimers 玩家的所有计时器数据
     * @param claimedRewardIds 玩家所有已领取的奖励ID
     * @return 一个包含所有可领取奖励的 RewardItem 列表。
     */
    public List<RewardItem> checkAvailableRewards(Player player, Map<String, PlayerTimerData> playerTimers, Set<String> claimedRewardIds) {
        List<RewardItem> availableRewards = new ArrayList<>();

        // 我们不再需要下面这行了，因为它已经作为参数传进来了
        // Set<String> claimedRewardIds = storage.getClaimedRewards(player.getUniqueId()).join();

        // 遍历所有奖励池
        for (RewardPoolConfig pool : this.rewardPoolConfigs) {
            // 检查并处理这个池子里的领取记录是否需要重置
            boolean claimsWereReset = resetClaimsIfNeeded(player.getUniqueId(), pool, playerTimers, claimedRewardIds);
            if (claimsWereReset) {
                // 如果发生了重置，我们需要从内存中的 claimedRewardIds 集合里也移除这些ID
                pool.rewards().forEach(item -> claimedRewardIds.remove(item.id()));
            }

            PlayerTimerData relevantTimer = playerTimers.get(pool.timerId());
            if (relevantTimer == null) continue;

            long playerTimeSeconds = relevantTimer.getSecondsPlayed();

            for (RewardItem item : pool.rewards()) {
                // 如果时间足够，并且奖励ID不在已领取列表中
                if (playerTimeSeconds >= (long) item.time() * 60 && !claimedRewardIds.contains(item.id())) {
                    availableRewards.add(item);
                }
            }
        }
        return availableRewards;
    }

    /**
     * 检查特定奖励池的领取记录是否需要重置，如果需要则执行重置。
     * @param uuid 玩家UUID
     * @param pool 奖励池配置
     * @param playerTimers 玩家的计时器数据，用于获取周期开始时间
     * @param claimedIds 玩家已领取的奖励ID集合（用于检查是否需要重置）
     * @return 如果执行了重置操作，则返回 true
     */
    private boolean resetClaimsIfNeeded(UUID uuid, RewardPoolConfig pool, Map<String, PlayerTimerData> playerTimers, Set<String> claimedIds) {
        // 永不重置的池子，直接跳过
        if (pool.resetPeriod() == ResetPeriod.NEVER) {
            return false;
        }

        // 找到这个池子关联的计时器，以获取其周期开始时间
        PlayerTimerData relevantTimer = playerTimers.get(pool.timerId());
        if (relevantTimer == null) {
            // 如果没有计时器数据，也无法判断是否需要重置
            return false;
        }

        // 检查这个池子里的奖励是否至少有一个被领取过
        // 如果一个都没领过，就没必要执行数据库删除操作
        boolean hasClaimedRewardsInPool = pool.rewards().stream().anyMatch(item -> claimedIds.contains(item.id()));
        if (!hasClaimedRewardsInPool) {
            return false;
        }

        // 使用 shouldReset 方法判断周期是否已过期
        if (shouldReset(relevantTimer.getPeriodStart(), pool.resetPeriod())) {
            plugin.getLogger().info("Resetting claims for pool '" + pool.id() + "' for player " + uuid);
            // 异步从数据库删除这个池子的所有领取记录
            storage.resetClaimedRewardsForPool(uuid, pool.id());
            return true;
        }

        return false;
    }

    /**
     * 通过插件消息通道，将奖励命令发送到子服务器执行。
     * @param player 玩家
     * @param commandTemplate 命令模板
     */
    public void dispatchRewardCommand(Player player, String commandTemplate) {
        if (commandTemplate == null || commandTemplate.isEmpty()) return;

        String commandToRun = commandTemplate.replace("{player}", player.getUsername());

        player.getCurrentServer().ifPresent(serverConnection -> {
            ByteArrayDataOutput out = ByteStreams.newDataOutput();
            out.writeUTF("DispatchCommand");

            out.writeUTF(commandToRun);
            serverConnection.sendPluginMessage(NexusKit.NEXUS_CHANNEL, out.toByteArray());

            plugin.getLogger().info("Dispatched command '" + commandToRun + "' to server " + serverConnection.getServerInfo().getName());
        });
    }

    /**
     * 根据奖励ID查找它所属的奖励池ID。
     * @param rewardId 奖励ID
     * @return 奖励池ID，如果找不到则返回 null
     */
    public String getPoolIdForReward(String rewardId) {
        for (RewardPoolConfig pool : this.rewardPoolConfigs) {
            for (RewardItem item : pool.rewards()) {
                if (item.id().equals(rewardId)) {
                    return pool.id();
                }
            }
        }
        return null;
    }

    public List<RewardPoolConfig> getRewardPoolConfigs() {
        return rewardPoolConfigs;
    }

    /**
     * 返回在配置文件中定义的、启用了在线奖励的服务器列表。
     * @return 服务器名称列表
     */
    public List<String> getEnabledServers() {
        return this.enabledServers;
    }
}