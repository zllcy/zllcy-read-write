package com.zllcy.readwrite.ui;

import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.util.Duration;

/** Floating feedback for the bookshelf, outside the list and pagination layout. */
final class ShelfNotice extends HBox {
    private final Label text = new Label();
    private final Button cancel = new Button("取消");
    private final PauseTransition delay = new PauseTransition();
    private final FadeTransition fade = new FadeTransition(Duration.millis(160), this);

    ShelfNotice(Runnable onCancel) {
        super(12);
        setAlignment(Pos.CENTER);
        setMaxSize(USE_PREF_SIZE, USE_PREF_SIZE);
        text.setMinWidth(0);
        text.setMaxWidth(420);
        text.setGraphicTextGap(9);
        cancel.setMinWidth(USE_PREF_SIZE);
        cancel.setOnAction(e -> onCancel.run());
        cancel.managedProperty().bind(cancel.visibleProperty());
        getChildren().addAll(text,cancel);
        delay.setOnFinished(e -> {
            fade.setToValue(0);
            fade.setOnFinished(event -> setVisible(false));
            fade.playFromStart();
        });
        setOnMouseEntered(e -> delay.pause());
        setOnMouseExited(e -> {
            if (delay.getStatus()==javafx.animation.Animation.Status.PAUSED) delay.play();
        });
        clear();
    }

    ReadOnlyBooleanProperty busy() { return cancel.visibleProperty(); }
    void progress(String message) { show(message,"refresh","busy",null); }
    void success(String message) { show(message,"check","success",null); }
    void info(String message) { show(message,"close","info",null); }
    void error(String message) { error(message,message); }
    void error(String message,String details) { show(message,"close","error",details); }

    void clear() {
        delay.stop();
        fade.stop();
        fade.setOnFinished(null);
        cancel.setVisible(false);
        text.setTooltip(null);
        setVisible(false);
    }

    private void show(String message,String icon,String type,String details) {
        clear();
        getStyleClass().setAll("shelf-notice","notice-"+type);
        text.setText(message);
        text.setGraphic(Icons.icon(icon,16));
        if (details!=null) {
            Tooltip tooltip = new Tooltip(details);
            tooltip.setWrapText(true);
            tooltip.setMaxWidth(480);
            tooltip.setShowDelay(Duration.millis(200));
            text.setTooltip(tooltip);
        }
        cancel.setVisible(type.equals("busy"));
        setMouseTransparent(!cancel.isVisible() && details==null);
        setVisible(true);
        setOpacity(0);
        fade.setToValue(1);
        fade.playFromStart();
        if (!cancel.isVisible()) {
            delay.setDuration(Duration.seconds(details==null?3.2:7));
            delay.playFromStart();
            if(isHover()) delay.pause();
        }
    }
}
