package io.github.nexuskdev.nexuskits.modules;

/**
 * 代表一个可被 NexusKit 加载和卸载的独立功能模块。
 * 所有模块都必须实现这个接口。
 */
public interface NexusModule {

    /**
     * 当模块被启用时调用。
     * 通常在这里注册命令、监听器等。
     */
    void onEnable();

    /**
     * 当模块被禁用时调用。
     * 通常在这里注销命令、监听器，并保存数据。
     */
    void onDisable();

    /**
     * 返回模块的名称，用于日志和管理。
     * @return 模块的唯一名称
     */
    String getName();
}