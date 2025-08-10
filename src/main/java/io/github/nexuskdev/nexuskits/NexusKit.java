package io.github.nexuskdev.nexuskits;

import com.google.inject.Inject;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import com.velocitypowered.api.proxy.ProxyServer;
import org.slf4j.Logger;
import java.nio.file.Path;
import com.velocitypowered.api.proxy.messages.MinecraftChannelIdentifier;
import io.github.nexuskdev.nexuskits.config.ConfigManager;
import io.github.nexuskdev.nexuskits.modules.NexusModule;
import com.velocitypowered.api.event.proxy.ProxyShutdownEvent; // <--- 新增 import
import java.lang.reflect.Constructor; // <--- 新增 import
import java.util.ArrayList; // <--- 新增 import
import java.util.Collections; // <--- 新增 import
import java.util.List; // <--- 新增 import
import java.util.Map; // <--- 新增 import
import io.github.nexuskdev.nexuskits.database.DatabaseManager;
// 这是插件的“身份证”，Velocity 通过它来识别插件
@Plugin(
        id = "nexuskits",
        name = "NexusKit",
        version = "1.0.0-SNAPSHOT", // 这个版本应该和 pom.xml 一致
        authors = {"Tsingloong611"}
)
public class NexusKit {

    private final ProxyServer server;
    private final Logger logger;
    private final Path dataDirectory;
    private DatabaseManager databaseManager;

    private ConfigManager configManager;

    private final List<NexusModule> loadedModules = new ArrayList<>();

    public static final MinecraftChannelIdentifier NEXUS_CHANNEL = MinecraftChannelIdentifier.create("nexuskits", "main");
    // @Inject 是 Velocity 的依赖注入特性
    // 它会自动为我们提供 ProxyServer, Logger 等核心对象的实例
    @Inject
    public NexusKit(ProxyServer server, Logger logger, @DataDirectory Path dataDirectory) {
        this.server = server;
        this.logger = logger;
        this.dataDirectory = dataDirectory;

        logger.info("NexusKit is being constructed!");
    }

    // @Subscribe 注解告诉 Velocity，当 ProxyInitializeEvent 事件发生时（也就是代理启动时），
    // 调用这个方法
    @Subscribe
    public void onProxyInitialization(ProxyInitializeEvent event) {
        // 这是我们所有逻辑开始的地方
        logger.info("========================================");
        logger.info("  NexusKit v1.0.0 - Enabling...");
        logger.info("========================================");

        // 1. 初始化并加载配置
        this.configManager = new ConfigManager(this);
        if (!configManager.load()) {
            logger.error("配置文件加载失败！插件将不会启用。");
            return; // 加载失败则中止插件启动
        }

        // 注册插件消息通道
        server.getChannelRegistrar().register(NEXUS_CHANNEL);
        logger.info("Registered plugin message channel: " + NEXUS_CHANNEL.getId());

        // 2. 初始化数据库连接
        this.databaseManager = new DatabaseManager(this);
        this.databaseManager.connect();
        this.databaseManager.createTables();

        // 3. 动态加载所有模块
        loadModules();
        logger.info("========================================");
        logger.info("  NexusKit has been enabled successfully!");
        logger.info("  Loaded modules: " + loadedModules.stream().map(NexusModule::getName).toList());
        logger.info("========================================");

        // 2. 初始化数据库连接 (DatabaseManager)

        // 3. 动态加载所有模块 (ModuleLoader)
        // ----------------------

        logger.info("NexusKit has been enabled successfully!");
    }

    @Subscribe
    public void onProxyShutdown(ProxyShutdownEvent event) {
        logger.info("Disabling NexusKit modules...");
        // 逆序禁用模块，这是一个好习惯
        List<NexusModule> reversedModules = new ArrayList<>(loadedModules);
        Collections.reverse(reversedModules);
        for (NexusModule module : reversedModules) {
            try {
                logger.info("  -> Disabling module: " + module.getName());
                module.onDisable();
            } catch (Exception e) {
                logger.error("Error while disabling module: " + module.getName(), e);
            }
        }
        logger.info("All modules have been disabled.");
    }

    private void loadModules() {
        logger.info("Starting module loading process...");
        Map<String, Map<String, Object>> moduleConfigs = configManager.getModuleConfigs();

        for (Map.Entry<String, Map<String, Object>> entry : moduleConfigs.entrySet()) {
            String moduleName = entry.getKey();
            Map<String, Object> config = entry.getValue();

            // 检查模块是否被启用
            boolean enabled = (boolean) config.getOrDefault("enabled", false);
            if (!enabled) {
                logger.info("Module '" + moduleName + "' is disabled in config, skipping.");
                continue;
            }

            // 获取模块的入口类路径
            String moduleClassName = (String) config.get("module-class");
            if (moduleClassName == null || moduleClassName.isEmpty()) {
                logger.error("Module '" + moduleName + "' is enabled but 'module-class' is not defined! Skipping.");
                continue;
            }
            Class<?> clazz = null;
            // 使用反射动态加载模块
            try {
                logger.info("Attempting to load module: " + moduleName + " (" + moduleClassName + ")");

                clazz = Class.forName(moduleClassName);
                // 确保它实现了我们的接口
                if (!NexusModule.class.isAssignableFrom(clazz)) {
                    logger.error("Class " + moduleClassName + " does not implement NexusModule! Skipping.");
                    continue;
                }

                // 寻找一个接收 NexusKit 主类实例的构造函数
                Constructor<?> constructor = clazz.getConstructor(NexusKit.class);
                NexusModule moduleInstance = (NexusModule) constructor.newInstance(this);

                // 启用模块
                moduleInstance.onEnable();
                loadedModules.add(moduleInstance);

                logger.info("Successfully enabled module: " + moduleInstance.getName());

            } catch (ClassNotFoundException e) {
                logger.error("Module class not found: " + moduleClassName, e);
            } catch (NoSuchMethodException e) {
                logger.error("Module " + moduleClassName + " is missing a required constructor: public " + clazz.getSimpleName() + "(NexusKit plugin)", e);
            } catch (Exception e) {
                logger.error("Failed to instantiate or enable module: " + moduleClassName, e);
            }
        }
    }

    public ProxyServer getServer() {
        return server;
    }

    public Logger getLogger() {
        return logger;
    }

    public Path getDataDirectory() {
        return dataDirectory;
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public DatabaseManager getDatabaseManager() {
        return databaseManager;
    }
}