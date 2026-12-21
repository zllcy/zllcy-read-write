package com.zllcy.readwrite.config;

import com.zllcy.readwrite.util.TextUtils;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 桌面端数据目录：默认位于用户目录下（{@code ~/.zllcy-read-write}），
 * 开发或测试时可通过系统属性 {@code zllcy.home} 覆盖。
 */
public final class AppPaths {

    private static final String HOME_PROPERTY = "zllcy.home";

    private AppPaths() {
    }

    public static Path home() {
        String override = System.getProperty(HOME_PROPERTY);
        if (!TextUtils.isBlank(override)) {
            return Paths.get(override).toAbsolutePath().normalize();
        }
        return new AppDataPaths(Paths.get(System.getProperty("user.home"), ".zllcy-read-write")).home();
    }

    public static AppDataPaths data() {
        return new AppDataPaths(home());
    }

    public static Path configFile() {
        return data().configFile();
    }
}
