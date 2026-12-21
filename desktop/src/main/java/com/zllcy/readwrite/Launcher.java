package com.zllcy.readwrite;

import javafx.application.Application;

/**
 * 非 Application 的启动类，使应用在普通 classpath（非模块路径）下也能正常启动 JavaFX。
 */
public final class Launcher {
    private Launcher() {
    }

    public static void main(String[] args) {
        Application.launch(ReadWriteApp.class, args);
    }
}
