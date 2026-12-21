package com.zllcy.readwrite.ui;

import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.stage.Stage;

import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * 应用图标（蓝色底板上摊开的书本 + 铅笔，书本体现阅读，铅笔体现书写）。
 * 图标源文件为 resources/icons/zllcy-read-write.svg，各尺寸 PNG 与 Windows ICO 由它导出。
 */
public final class AppIcon {
    private static final int[] STAGE_SIZES = {16, 24, 32, 48, 64, 128, 256};
    private static final String RESOURCE_PREFIX = "/icons/zllcy-read-write-";

    private AppIcon() {
    }

    /** 为窗口设置多尺寸图标（标题栏、任务栏与 Alt+Tab）。 */
    public static void apply(Stage stage) {
        if (stage == null) {
            return;
        }
        List<Image> icons = new ArrayList<>();
        for (int size : STAGE_SIZES) {
            URL url = AppIcon.class.getResource(RESOURCE_PREFIX + size + ".png");
            if (url == null) {
                continue;
            }
            Image image = new Image(url.toExternalForm(), size, size, true, true);
            if (!image.isError()) {
                icons.add(image);
            }
        }
        if (!icons.isEmpty()) {
            stage.getIcons().setAll(icons);
        }
    }

    /** 创建用于界面展示的图标节点（等比缩放，平滑采样）。 */
    public static ImageView imageView(double displaySize) {
        URL url = AppIcon.class.getResource(RESOURCE_PREFIX + "256.png");
        if (url == null) {
            throw new IllegalStateException("缺少图标资源：" + RESOURCE_PREFIX + "256.png");
        }
        ImageView view = new ImageView(new Image(url.toExternalForm()));
        view.setFitWidth(displaySize);
        view.setFitHeight(displaySize);
        view.setPreserveRatio(true);
        view.setSmooth(true);
        return view;
    }
}
