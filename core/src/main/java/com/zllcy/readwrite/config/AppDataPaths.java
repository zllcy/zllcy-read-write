package com.zllcy.readwrite.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/**
 * 应用数据目录布局。核心层不关心数据目录位于哪里：
 * 桌面端注入 {@code ~/.zllcy-read-write}，Android 端注入应用私有文件目录。
 */
public final class AppDataPaths {

    private final Path home;

    public AppDataPaths(Path home) {
        this.home = Objects.requireNonNull(home, "home").toAbsolutePath().normalize();
    }

    public Path home() {
        return home;
    }

    /** 用户配置文件：{@code config.json}。 */
    public Path configFile() {
        return home.resolve("config.json");
    }

    public void ensureDirectories() throws IOException {
        Files.createDirectories(home);
    }
}
