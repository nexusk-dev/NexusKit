package io.github.nexuskdev.nexuskits.config;

import io.github.nexuskdev.nexuskits.NexusKit;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;

/**
 * 负责加载和管理所有配置文件，包括主 config.yml 和所有模块的配置。
 */
public class ConfigManager {

    private final NexusKit plugin;
    private final Path dataDirectory;

    private Map<String, Object> mainConfig;
    private final Map<String, Map<String, Object>> moduleConfigs = new HashMap<>();

    public ConfigManager(NexusKit plugin) {
        this.plugin = plugin;
        this.dataDirectory = plugin.getDataDirectory();
    }

    /**
     * 加载所有配置文件的核心方法。
     * @return 如果所有配置都成功加载，则返回 true。
     */
    public boolean load() {
        // 1. 加载主配置文件
        if (!loadMainConfig()) {
            return false;
        }

        // 2. 加载所有模块的配置文件
        return loadModuleConfigs();
    }

    private boolean loadMainConfig() {
        try {
            // 确保插件数据文件夹存在
            if (Files.notExists(dataDirectory)) {
                Files.createDirectories(dataDirectory);
            }

            Path configFile = dataDirectory.resolve("config.yml");

            // 如果主配置文件不存在，从 Jar 包中复制一份
            if (Files.notExists(configFile)) {
                plugin.getLogger().info("主配置文件 config.yml 不存在，正在创建...");
                try (InputStream stream = getClass().getClassLoader().getResourceAsStream("config.yml")) {
                    if (stream == null) {
                        plugin.getLogger().error("在 Jar 包中找不到默认的 config.yml！");
                        return false;
                    }
                    Files.copy(stream, configFile);
                }
            }

            // 读取主配置文件内容
            plugin.getLogger().info("正在加载主配置文件 config.yml...");
            try (InputStream stream = Files.newInputStream(configFile)) {
                this.mainConfig = new Yaml().load(stream);
            }
            return true;

        } catch (IOException e) {
            plugin.getLogger().error("加载主配置文件时发生严重错误！", e);
            return false;
        }
    }

    private boolean loadModuleConfigs() {
        try {
            Path modulesDir = dataDirectory.resolve("modules");

            // 确保模块配置文件夹存在
            if (Files.notExists(modulesDir)) {
                Files.createDirectories(modulesDir);
            }

            // 扫描 modules 文件夹下的所有 .yml 文件
            plugin.getLogger().info("正在扫描并加载模块配置...");
            try (Stream<Path> paths = Files.walk(modulesDir)) {
                paths.filter(Files::isRegularFile)
                        .filter(path -> path.toString().endsWith(".yml"))
                        .forEach(this::loadSingleModuleConfig);
            }
            plugin.getLogger().info("成功加载了 " + moduleConfigs.size() + " 个模块配置。");
            return true;

        } catch (IOException e) {
            plugin.getLogger().error("扫描模块配置文件夹时发生严重错误！", e);
            return false;
        }
    }

    private void loadSingleModuleConfig(Path path) {
        // 从文件名中提取模块名（例如：lobby.yml -> lobby）
        String moduleName = path.getFileName().toString().replace(".yml", "");
        try (InputStream stream = Files.newInputStream(path)) {
            Map<String, Object> config = new Yaml().load(stream);
            if (config != null) {
                moduleConfigs.put(moduleName, config);
                plugin.getLogger().info("  -> 已加载模块配置: " + moduleName);
            }
        } catch (IOException e) {
            plugin.getLogger().error("加载模块配置文件 " + path.getFileName() + " 时出错！", e);
        }
    }

    // --- 公开的 Getter 方法 ---

    /**
     * 获取指定模块的配置。
     * @param moduleName 模块名 (例如 "signin")
     * @return 模块配置的 Map，如果不存在则返回一个空的 Map。
     */
    public Map<String, Object> getModuleConfig(String moduleName) { // <--- 新增方法
        return moduleConfigs.getOrDefault(moduleName, Collections.emptyMap());
    }

    /**
     * 获取主配置。
     * @return 主配置的 Map 视图。
     */
    public Map<String, Object> getMainConfig() {
        return mainConfig;
    }

    /**
     * 获取所有已加载的模块配置。
     * @return 一个 Map，键是模块名，值是该模块的配置 Map。
     */
    public Map<String, Map<String, Object>> getModuleConfigs() {
        return Collections.unmodifiableMap(moduleConfigs);
    }
}