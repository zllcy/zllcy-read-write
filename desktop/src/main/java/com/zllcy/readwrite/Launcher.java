package com.zllcy.readwrite;

import javafx.application.Application;
import com.zllcy.readwrite.config.AppPaths;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * 非 Application 的启动类，使应用在普通 classpath（非模块路径）下也能正常启动 JavaFX。
 */
public final class Launcher {
    private Launcher() {
    }

    public static void main(String[] args) throws IOException {
        Path home = Files.createDirectories(AppPaths.home());
        try (var channel = FileChannel.open(home.resolve("instance.lock"),
                StandardOpenOption.CREATE, StandardOpenOption.WRITE);
             var lock = channel.tryLock()) {
            if (lock == null) {
                OpenRequests.send(home, args);
                return;
            }
            Application.launch(ReadWriteApp.class, args);
        }
    }
}
