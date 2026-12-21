package com.zllcy.readwrite.io;

/**
 * 设置键值存储抽象，隔离平台差异：
 * 桌面端由 {@link JsonFileConfigStore} 实现，Android 端可由 {@code SharedPreferences} 实现。
 */
public interface ConfigStore {

    /** 读取指定键的字符串值，不存在时返回 defaultValue。 */
    String get(String key, String defaultValue);

    /** 写入字符串值（不允许为 null）。 */
    void put(String key, String value);

    /** 删除指定键。 */
    void remove(String key);

    /** 尽量把改动持久化；失败不应抛出异常影响正常使用。 */
    void flush();
}
