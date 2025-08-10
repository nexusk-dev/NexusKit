package io.github.nexuskdev.nexuskits.modules.signin;

import io.github.nexuskdev.nexuskits.NexusKit;
import io.github.nexuskdev.nexuskits.database.DatabaseManager;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import io.github.nexuskdev.nexuskits.database.DatabaseType;
public class SignInStorage {

    private final NexusKit plugin;
    private final DatabaseManager dbManager;

    public SignInStorage(NexusKit plugin) {
        this.plugin = plugin;
        this.dbManager = plugin.getDatabaseManager();
    }

    /**
     * 异步地从数据库获取玩家的签到数据。
     * @param uuid 玩家的 UUID
     * @return 一个 CompletableFuture，在完成后会返回 SignInData 对象，如果玩家不存在则返回 null。
     */
    public CompletableFuture<SignInData> getPlayerData(UUID uuid) {
        CompletableFuture<SignInData> future = new CompletableFuture<>();

        String signInTable = dbManager.getTableName("signin");

        plugin.getServer().getScheduler().buildTask(plugin, () -> {
            String sql = "SELECT * FROM " + signInTable + " WHERE uuid = ?";
            try (Connection conn = dbManager.getConnection();
                 PreparedStatement pstmt = conn.prepareStatement(sql)) {

                pstmt.setString(1, uuid.toString());
                ResultSet rs = pstmt.executeQuery();

                if (rs.next()) {
                    future.complete(new SignInData(
                            uuid,
                            rs.getString("username"),
                            rs.getDate("last_signin_date").toLocalDate(),
                            rs.getInt("total_days"),
                            rs.getInt("consecutive_days")
                    ));
                } else {
                    future.complete(null); // 玩家数据不存在
                }
            } catch (SQLException e) {
                plugin.getLogger().error("Failed to get sign-in data for " + uuid, e);
                future.completeExceptionally(e); // 告知 Future 任务失败
            }
        }).schedule();

        return future;
    }

    /**
     * 异步地保存（插入或更新）玩家的签到数据。
     * @param data 要保存的 SignInData 对象
     * @return 一个 CompletableFuture，在完成后会返回是否保存成功。
     */
    public CompletableFuture<Boolean> savePlayerData(SignInData data) {
        CompletableFuture<Boolean> future = new CompletableFuture<>();

        String signInTable = dbManager.getTableName("signin");

        plugin.getServer().getScheduler().buildTask(plugin, () -> {
            String sql;
            // 根据数据库类型选择不同的 "UPSERT" 语句
            if (dbManager.getDatabaseType() == DatabaseType.MYSQL) {
                // MySQL 使用 INSERT ... ON DUPLICATE KEY UPDATE 语法，这比 REPLACE INTO 更好
                sql = "INSERT INTO " + signInTable + " (uuid, username, last_signin_date, total_days, consecutive_days) " + // <--- 使用变量
                        "VALUES (?, ?, ?, ?, ?) " +
                        "ON DUPLICATE KEY UPDATE " +
                        "username = VALUES(username), " +
                        "last_signin_date = VALUES(last_signin_date), " +
                        "total_days = VALUES(total_days), " +
                        "consecutive_days = VALUES(consecutive_days)";
            } else { // 默认为 SQLite
                sql = "INSERT OR REPLACE INTO " + signInTable + " (uuid, username, last_signin_date, total_days, consecutive_days) " + // <--- 使用变量
                        "VALUES (?, ?, ?, ?, ?)";
            }

            plugin.getLogger().info("Executing SQL: " + sql); // <--- 添加这行日志

            try (Connection conn = dbManager.getConnection();
                 PreparedStatement pstmt = conn.prepareStatement(sql)) {

                pstmt.setString(1, data.getUuid().toString());
                pstmt.setString(2, data.getUsername());
                pstmt.setDate(3, Date.valueOf(data.getLastSignInDate()));
                pstmt.setInt(4, data.getTotalDays());
                pstmt.setInt(5, data.getConsecutiveDays());

                pstmt.executeUpdate();
                future.complete(true);
            } catch (SQLException e) {
                plugin.getLogger().error("Failed to save sign-in data for " + data.getUuid(), e);
                future.complete(false);
            }
        }).schedule();

        return future;
    }

    /**
     * 异步地从数据库删除玩家的签到数据。
     * @param uuid 玩家的 UUID
     * @return 一个 CompletableFuture，在完成后会返回是否删除成功。
     */
    public CompletableFuture<Boolean> deletePlayerData(UUID uuid) {
        CompletableFuture<Boolean> future = new CompletableFuture<>();
        String signInTable = dbManager.getTableName("signin");

        plugin.getServer().getScheduler().buildTask(plugin, () -> {
            String sql = "DELETE FROM " + signInTable + " WHERE uuid = ?";
            try (Connection conn = dbManager.getConnection();
                 PreparedStatement pstmt = conn.prepareStatement(sql)) {

                pstmt.setString(1, uuid.toString());
                int rowsAffected = pstmt.executeUpdate();
                future.complete(rowsAffected > 0); // 如果有行被影响，则删除成功
            } catch (SQLException e) {
                plugin.getLogger().error("Failed to delete sign-in data for " + uuid, e);
                future.complete(false);
            }
        }).schedule();

        return future;
    }

    /**
     * 异步地从数据库通过用户名获取玩家的签到数据。
     * @param username 玩家的用户名 (不区分大小写)
     * @return 一个 CompletableFuture，在完成后会返回 SignInData 对象，如果玩家不存在则返回 null。
     */
    public CompletableFuture<SignInData> getPlayerDataByUsername(String username) {
        CompletableFuture<SignInData> future = new CompletableFuture<>();
        String signInTable = dbManager.getTableName("signin");

        plugin.getServer().getScheduler().buildTask(plugin, () -> {
            // 使用 LOWER() 来进行不区分大小写的比较，更健愈
            String sql = "SELECT * FROM " + signInTable + " WHERE LOWER(username) = LOWER(?)";
            try (Connection conn = dbManager.getConnection();
                 PreparedStatement pstmt = conn.prepareStatement(sql)) {

                pstmt.setString(1, username);
                ResultSet rs = pstmt.executeQuery();

                if (rs.next()) {
                    future.complete(new SignInData(
                            UUID.fromString(rs.getString("uuid")), // 从数据库中恢复 UUID
                            rs.getString("username"),
                            rs.getDate("last_signin_date").toLocalDate(),
                            rs.getInt("total_days"),
                            rs.getInt("consecutive_days")
                    ));
                } else {
                    future.complete(null); // 玩家数据不存在
                }
            } catch (SQLException e) {
                plugin.getLogger().error("Failed to get sign-in data for username " + username, e);
                future.completeExceptionally(e);
            }
        }).schedule();

        return future;
    }
}