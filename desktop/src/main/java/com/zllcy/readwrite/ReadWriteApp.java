package com.zllcy.readwrite;

import com.zllcy.readwrite.config.AppPaths;
import com.zllcy.readwrite.io.AppConfig;
import com.zllcy.readwrite.io.JsonFileConfigStore;
import com.zllcy.readwrite.ui.AppIcon;
import com.zllcy.readwrite.ui.MainWindow;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.stage.Screen;
import javafx.stage.Stage;

/**
 * JavaFX 应用入口。负责创建主窗口、恢复窗口状态并处理退出确认。
 */
public final class ReadWriteApp extends Application {
    private AppConfig config;
    private MainWindow mainWindow;
    private Thread openRequests;

    @Override
    public void start(Stage stage) {
        config = new AppConfig(new JsonFileConfigStore(AppPaths.data()));
        AppIcon.apply(stage);
        mainWindow = new MainWindow(stage, config);

        Scene scene = new Scene(mainWindow.rootNode());
        mainWindow.initializeScene(scene);
        stage.setScene(scene);
        stage.setTitle(MainWindow.APP_NAME);
        stage.setMinWidth(960);
        stage.setMinHeight(600);
        // 窗口尺寸设置保存的是包含标题栏与边框的外框尺寸；scene 构造参数是内容区尺寸，
        // 直接用它初始化会导致每次启动都比上次大一圈边框，因此这里显式设置 Stage 外框尺寸。
        Rectangle2D visual = Screen.getPrimary().getVisualBounds();
        double windowWidth = Math.min(config.getWindowWidth(), visual.getWidth());
        double windowHeight = Math.min(config.getWindowHeight(), visual.getHeight());
        stage.setWidth(windowWidth);
        stage.setHeight(windowHeight);
        stage.setMaximized(config.isWindowMaximized());

        stage.setOnCloseRequest(event -> {
            event.consume();
            if (mainWindow.confirmExit()) {
                mainWindow.saveWindowState();
                Platform.exit();
            }
        });

        stage.show();
        mainWindow.openStartupTargets(getParameters().getRaw());
        openRequests = OpenRequests.listen(AppPaths.home(), paths -> Platform.runLater(() -> {
            stage.setIconified(false);
            stage.toFront();
            stage.requestFocus();
            mainWindow.openStartupTargets(paths);
        }));
    }

    @Override
    public void stop() {
        if (openRequests != null) openRequests.interrupt();
        if (mainWindow != null) {
            mainWindow.saveWindowState();
            mainWindow.shutdown();
        }
    }
}
