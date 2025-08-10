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

        plugin.getServer().getScheduler().buildTask(plugin, () -> {
            String sql = "SELECT * FROM nexuskits_signin WHERE uuid = ?";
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

        plugin.getServer().getScheduler().buildTask(plugin, () -> {
            String sql = "INSERT OR REPLACE INTO nexuskits_signin (uuid, username, last_signin_date, total_days, consecutive_days) " +
                    "VALUES (?, ?, ?, ?, ?)";
            // 注意：在 MySQL 中，应该用 REPLACE INTO ...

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
                future.complete(false); // 或者用 completeExceptionally(e)
            }
        }).schedule();

        return future;
    }
}