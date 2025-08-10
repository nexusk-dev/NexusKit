package io.github.nexuskdev.nexuskits.modules.rewards;

import io.github.nexuskdev.nexuskits.NexusKit;
import io.github.nexuskdev.nexuskits.database.DatabaseManager;
import io.github.nexuskdev.nexuskits.database.DatabaseType;

import java.sql.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/**
 * 负责与 rewards 模块相关的数据库表进行所有交互。
 */
public class RewardStorage {

    private final NexusKit plugin;
    private final DatabaseManager dbManager;
    private final String timersTable;
    private final String rewardsTable;

    public RewardStorage(NexusKit plugin) {
        this.plugin = plugin;
        this.dbManager = plugin.getDatabaseManager();
        this.timersTable = dbManager.getTableName("player_timers");
        this.rewardsTable = dbManager.getTableName("player_rewards");
    }

    // ===================================================================
    //  Player Timers Data Access
    // ===================================================================

    /**
     * 异步获取一个玩家的所有计时器数据。
     * @param uuid 玩家 UUID
     * @return A CompletableFuture containing a Map of timerId to PlayerTimerData.
     */
    public CompletableFuture<Map<String, PlayerTimerData>> getPlayerTimers(UUID uuid) {
        CompletableFuture<Map<String, PlayerTimerData>> future = new CompletableFuture<>();
        plugin.getServer().getScheduler().buildTask(plugin, () -> {
            Map<String, PlayerTimerData> timers = new HashMap<>();
            String sql = "SELECT * FROM " + timersTable + " WHERE player_uuid = ?";
            try (Connection conn = dbManager.getConnection();
                 PreparedStatement pstmt = conn.prepareStatement(sql)) {

                pstmt.setString(1, uuid.toString());
                ResultSet rs = pstmt.executeQuery();
                while (rs.next()) {
                    String timerId = rs.getString("timer_id");
                    timers.put(timerId, new PlayerTimerData(
                            timerId,
                            rs.getLong("seconds_played"),
                            rs.getTimestamp("last_update"),
                            rs.getTimestamp("period_start")
                    ));
                }
                future.complete(timers);
            } catch (SQLException e) {
                plugin.getLogger().error("Failed to get player timers for " + uuid, e);
                future.completeExceptionally(e);
            }
        }).schedule();
        return future;
    }

    /**
     * 异步保存（插入或更新）一个玩家的单个计时器数据。
     * @param uuid 玩家 UUID
     * @param username 玩家当前的名字
     * @param timerData 要保存的计时器数据
     */
    public CompletableFuture<Void> savePlayerTimer(UUID uuid, String username, PlayerTimerData timerData) {
        CompletableFuture<Void> future = new CompletableFuture<>();
        plugin.getServer().getScheduler().buildTask(plugin, () -> {
            String sql;
            if (dbManager.getDatabaseType() == DatabaseType.MYSQL) {
                // 在 ON DUPLICATE KEY UPDATE 中也更新 username
                sql = "INSERT INTO " + timersTable + " (player_uuid, timer_id, username, seconds_played, period_start) " +
                        "VALUES (?, ?, ?, ?, ?) ON DUPLICATE KEY UPDATE " +
                        "username = VALUES(username), seconds_played = VALUES(seconds_played), period_start = VALUES(period_start)";
            } else { // SQLite
                sql = "INSERT OR REPLACE INTO " + timersTable + " (player_uuid, timer_id, username, seconds_played, period_start) " +
                        "VALUES (?, ?, ?, ?, ?)";
            }

            try (Connection conn = dbManager.getConnection();
                 PreparedStatement pstmt = conn.prepareStatement(sql)) {

                pstmt.setString(1, uuid.toString());
                pstmt.setString(2, timerData.getTimerId());
                pstmt.setString(3, username); // <--- 保存 username
                pstmt.setLong(4, timerData.getSecondsPlayed());
                pstmt.setTimestamp(5, timerData.getPeriodStart());
                pstmt.executeUpdate();
                future.complete(null);
            } catch (SQLException e) {
                plugin.getLogger().error("Failed to save player timer for " + uuid, e);
                future.completeExceptionally(e);
            }
        }).schedule();
        return future;
    }


    // ===================================================================
    //  Player Rewards Claim Data Access
    // ===================================================================

    /**
     * 异步获取一个玩家所有已领取的奖励ID。
     * @param uuid 玩家 UUID
     * @return A CompletableFuture containing a Set of claimed reward IDs.
     */
    public CompletableFuture<Set<String>> getClaimedRewards(UUID uuid) {
        CompletableFuture<Set<String>> future = new CompletableFuture<>();
        plugin.getServer().getScheduler().buildTask(plugin, () -> {
            Set<String> claimedIds = new HashSet<>();
            String sql = "SELECT reward_id FROM " + rewardsTable + " WHERE player_uuid = ?";
            try (Connection conn = dbManager.getConnection();
                 PreparedStatement pstmt = conn.prepareStatement(sql)) {

                pstmt.setString(1, uuid.toString());
                ResultSet rs = pstmt.executeQuery();
                while (rs.next()) {
                    claimedIds.add(rs.getString("reward_id"));
                }
                future.complete(claimedIds);
            } catch (SQLException e) {
                plugin.getLogger().error("Failed to get claimed rewards for " + uuid, e);
                future.completeExceptionally(e);
            }
        }).schedule();
        return future;
    }

    /**
     * 异步记录一条新的奖励领取信息。
     * @param uuid 玩家 UUID
     * @param username 玩家当前的名字
     * @param rewardId 奖励 ID
     * @param poolId 奖励池 ID
     */
    public CompletableFuture<Void> claimReward(UUID uuid, String username, String rewardId, String poolId) {
        CompletableFuture<Void> future = new CompletableFuture<>();
        plugin.getServer().getScheduler().buildTask(plugin, () -> {
            String sql = "INSERT INTO " + rewardsTable + " (player_uuid, reward_id, pool_id, username) VALUES (?, ?, ?, ?)";
            try (Connection conn = dbManager.getConnection();
                 PreparedStatement pstmt = conn.prepareStatement(sql)) {

                pstmt.setString(1, uuid.toString());
                pstmt.setString(2, rewardId);
                pstmt.setString(3, poolId);
                pstmt.setString(4, username); // <--- 保存 username
                pstmt.executeUpdate();
                future.complete(null);
            } catch (SQLException e) {
                if (!e.getMessage().contains("Duplicate entry") && !e.getMessage().contains("UNIQUE constraint failed")) {
                    plugin.getLogger().error("Failed to claim reward for " + uuid, e);
                }
                future.completeExceptionally(e);
            }
        }).schedule();
        return future;
    }


    /**
     * 异步删除一个玩家在一个奖励池中的所有领取记录（用于重置）。
     * @param uuid 玩家 UUID
     * @param poolId 奖励池 ID
     */
    public CompletableFuture<Void> resetClaimedRewardsForPool(UUID uuid, String poolId) {
        CompletableFuture<Void> future = new CompletableFuture<>();
        plugin.getServer().getScheduler().buildTask(plugin, () -> {
            String sql = "DELETE FROM " + rewardsTable + " WHERE player_uuid = ? AND pool_id = ?";
            try (Connection conn = dbManager.getConnection();
                 PreparedStatement pstmt = conn.prepareStatement(sql)) {

                pstmt.setString(1, uuid.toString());
                pstmt.setString(2, poolId);
                pstmt.executeUpdate();
                future.complete(null);
            } catch (SQLException e) {
                plugin.getLogger().error("Failed to reset claimed rewards for " + uuid + " in pool " + poolId, e);
                future.completeExceptionally(e);
            }
        }).schedule();
        return future;
    }
}