package io.github.nexuskdev.nexuskits.database;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import io.github.nexuskdev.nexuskits.NexusKit;
import io.github.nexuskdev.nexuskits.config.ConfigManager;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;

/**
 * 负责管理数据库连接和初始化。
 * 使用 HikariCP 连接池以获得高性能。
 */
public class DatabaseManager {

    private final NexusKit plugin;

    private final ConfigManager configManager;
    private HikariDataSource dataSource;

    private DatabaseType databaseType;
    private String tablePrefix;

    public DatabaseManager(NexusKit plugin) {
        this.plugin = plugin;
        this.configManager = plugin.getConfigManager();
    }

    /**
     * 初始化数据库连接。
     */
    public void connect() {
        plugin.getLogger().info("Initializing database connection...");
        Map<String, Object> dbConfig = (Map<String, Object>) configManager.getMainConfig().get("database");
        String dbType = (String) dbConfig.getOrDefault("type", "SQLITE");
        this.tablePrefix = (String) dbConfig.getOrDefault("table-prefix", "");
        plugin.getLogger().info("Database table prefix set to: '" + this.tablePrefix + "'"); // <--- 添加这行日志

        HikariConfig config = new HikariConfig();

        if ("MYSQL".equalsIgnoreCase(dbType)) {
            this.databaseType = DatabaseType.MYSQL; // <--- 修正问题的关键！
            plugin.getLogger().info("Using MySQL database.");
            Map<String, Object> mysqlConfig = (Map<String, Object>) dbConfig.get("mysql");
            config.setDriverClassName("com.mysql.cj.jdbc.Driver");
            config.setJdbcUrl(String.format("jdbc:mysql://%s:%d/%s%s",
                    mysqlConfig.get("host"),
                    mysqlConfig.get("port"),
                    mysqlConfig.get("database"),
                    mysqlConfig.getOrDefault("properties", "")
            ));
            config.setUsername((String) mysqlConfig.get("username"));
            config.setPassword((String) mysqlConfig.get("password"));

        } else { // 默认使用 SQLite
            plugin.getLogger().info("Using SQLite database.");
            config.setDriverClassName("org.sqlite.JDBC");
            Path dbPath = plugin.getDataDirectory().resolve("nexuskits.db");
            // 确保数据库文件所在的目录存在
            try {
                if (!Files.exists(dbPath.getParent())) {
                    Files.createDirectories(dbPath.getParent());
                }
            } catch (IOException e) {
                plugin.getLogger().error("Could not create directory for SQLite database!", e);
                return;
            }
            config.setJdbcUrl("jdbc:sqlite:" + dbPath);
        }

        // HikariCP 推荐设置
        config.setMaximumPoolSize(10);
        config.setMinimumIdle(5);
        config.setConnectionTimeout(30000); // 30秒

        this.dataSource = new HikariDataSource(config);
        plugin.getLogger().info("Database connection pool initialized.");
    }

    /**
     * 关闭所有数据库连接。
     */
    public void disconnect() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
            plugin.getLogger().info("Database connection pool closed.");
        }
    }

    /**
     * 从连接池获取一个数据库连接。
     * @return 一个有效的数据库连接。
     * @throws SQLException 如果获取连接失败。
     */
    public Connection getConnection() throws SQLException {
        return dataSource.getConnection();
    }

    /**
     * 初始化插件所需的所有数据表。
     */
    public void createTables() {
        // 这是我们将用来创建数据表的 SQL 语句。
        // 我们为每个模块的数据表使用前缀，以保持整洁。
        String signInTable = getTableName("signin");

        String playerTimersTable = getTableName("player_timers"); // 新表1
        String playerRewardsTable = getTableName("player_rewards"); // 新表2

        String createSignInTableSQL = "CREATE TABLE IF NOT EXISTS " + signInTable + " (" +
                "uuid VARCHAR(36) PRIMARY KEY NOT NULL," +
                "username VARCHAR(16) NOT NULL," +
                "last_signin_date DATE NOT NULL," +
                "total_days INT NOT NULL DEFAULT 0," +
                "consecutive_days INT NOT NULL DEFAULT 0" +
                ");";

        String createPlayerTimersTableSQL = "CREATE TABLE IF NOT EXISTS " + playerTimersTable + " ("
                + "player_uuid CHAR(36) NOT NULL,"
                + "timer_id VARCHAR(64) NOT NULL,"
                + "username VARCHAR(16) NOT NULL," // <--- 新增 username
                + "seconds_played BIGINT NOT NULL DEFAULT 0,"
                + "last_update TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,"
                + "period_start TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                + "PRIMARY KEY (player_uuid, timer_id)"
                + ");";

// 玩家奖励领取表
        String createPlayerRewardsTableSQL = "CREATE TABLE IF NOT EXISTS " + playerRewardsTable + " ("
                + "player_uuid CHAR(36) NOT NULL,"
                + "reward_id VARCHAR(64) NOT NULL,"
                + "pool_id VARCHAR(64) NOT NULL,"
                + "username VARCHAR(16) NOT NULL," // <--- 新增 username
                + "last_claim_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                + "PRIMARY KEY (player_uuid, reward_id, pool_id)"
                + ");";

        // 异步执行，防止阻塞主线程
        plugin.getServer().getScheduler().buildTask(plugin, () -> {
            try (Connection conn = getConnection(); Statement stmt = conn.createStatement()) {
                plugin.getLogger().info("Creating database tables if they don't exist...");
                stmt.execute(createSignInTableSQL);
                plugin.getLogger().info("  -> Table '" + signInTable + "' checked/created.");
                // 未来可以在这里添加更多建表语句

                stmt.execute(createPlayerTimersTableSQL);
                plugin.getLogger().info("  -> Table '" + playerTimersTable + "' checked/created.");

                stmt.execute(createPlayerRewardsTableSQL);
                plugin.getLogger().info("  -> Table '" + playerRewardsTable + "' checked/created.");
            } catch (SQLException e) {
                plugin.getLogger().error("Could not create database tables!", e);
            }
        }).schedule();
    }

    public DatabaseType getDatabaseType() {
        return this.databaseType;
    }

    public String getTableName(String baseTableName) { // <--- 新增的工具方法
        return this.tablePrefix + baseTableName;
    }
}