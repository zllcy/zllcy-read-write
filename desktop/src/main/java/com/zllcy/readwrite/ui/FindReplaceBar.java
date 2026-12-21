package com.zllcy.readwrite.ui;

import com.zllcy.readwrite.search.SearchEngine;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.IndexRange;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import org.fxmisc.richtext.CodeArea;

import java.util.function.Supplier;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * 停靠在编辑区上方的查找 / 替换栏。支持区分大小写、正则表达式、实时计数与回绕查找。
 */
public final class FindReplaceBar extends VBox {
    private static final String INPUT_ERROR_CLASS = "input-error";
    private static final String COUNTER_ERROR_CLASS = "error-text";

    private final Supplier<CodeArea> areaSupplier;

    private final ToggleButton caseButton = new ToggleButton("Aa");
    private final ToggleButton regexButton = new ToggleButton(".*");
    private final TextField queryField = new TextField();
    private final Label counterLabel = new Label();
    private final HBox replaceRow;
    private final TextField replacementField = new TextField();
    private final Button replaceButton = new Button("替换");
    private final Button replaceAllButton = new Button("全部替换");

    private boolean replaceMode;
    private Pattern pattern;
    private boolean patternInvalid;
    private boolean patternAvailable;
    private int totalMatches = -1;

    private SearchEngine.Match currentMatch;
    private SearchEngine.Match liveMatch;
    private String statusOverride;
    private boolean replacementInvalid;
    private boolean internalEdit;

    public FindReplaceBar(Supplier<CodeArea> areaSupplier) {
        this.areaSupplier = areaSupplier;
        getStyleClass().add("find-bar");
        setSpacing(6);
        setPadding(new Insets(8, 12, 8, 12));

        caseButton.getStyleClass().add("find-toggle");
        caseButton.setTooltip(new Tooltip("区分大小写"));
        caseButton.setFocusTraversable(false);
        regexButton.getStyleClass().add("find-toggle");
        regexButton.setTooltip(new Tooltip("使用正则表达式"));
        regexButton.setFocusTraversable(false);

        queryField.setPromptText("查找");
        queryField.setPrefColumnCount(24);
        HBox.setHgrow(queryField, Priority.ALWAYS);

        counterLabel.getStyleClass().add("find-counter");
        counterLabel.setMinWidth(112);

        Button previousButton = iconButton("chevron-up", "上一个 (Shift+F3)", this::findPrevious);
        Button nextButton = iconButton("chevron-down", "下一个 (F3)", this::findNext);
        Button closeButton = iconButton("close", "关闭 (Esc)", this::close);

        HBox findRow = new HBox(6, caseButton, regexButton, queryField, counterLabel,
                previousButton, nextButton, closeButton);
        findRow.setAlignment(Pos.CENTER_LEFT);

        replacementField.setPromptText("替换为");
        replacementField.setPrefColumnCount(24);
        HBox.setHgrow(replacementField, Priority.ALWAYS);
        replaceButton.getStyleClass().add("small-button");
        replaceAllButton.getStyleClass().add("small-button");
        replaceButton.setFocusTraversable(false);
        replaceAllButton.setFocusTraversable(false);
        replaceRow = new HBox(6, replacementField, replaceButton, replaceAllButton);
        replaceRow.setAlignment(Pos.CENTER_LEFT);
        replaceRow.setVisible(false);
        replaceRow.setManaged(false);

        getChildren().addAll(findRow, replaceRow);

        setVisible(false);
        setManaged(false);

        queryField.textProperty().addListener((obs, oldText, newText) -> onQueryChanged());
        replacementField.textProperty().addListener((obs, oldText, newText) -> {
            replacementInvalid = false;
            statusOverride = null;
            replacementField.getStyleClass().remove(INPUT_ERROR_CLASS);
            if (isShowing()) {
                updateCounter();
            }
        });
        caseButton.selectedProperty().addListener((obs, o, n) -> onQueryChanged());
        regexButton.selectedProperty().addListener((obs, o, n) -> onQueryChanged());

        queryField.setOnAction(e -> findNext());
        replacementField.setOnAction(e -> replaceCurrent());
        replaceButton.setOnAction(e -> replaceCurrent());
        replaceAllButton.setOnAction(e -> replaceAll());

        addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.ESCAPE) {
                close();
                event.consume();
            }
        });
    }

    private Button iconButton(String icon, String tooltip, Runnable action) {
        Button button = new Button();
        button.setGraphic(Icons.icon(icon, 16));
        button.getStyleClass().add("icon-button");
        button.setTooltip(new Tooltip(tooltip));
        button.setFocusTraversable(false);
        button.setOnAction(e -> action.run());
        return button;
    }

    // ---------- 显示 / 隐藏 ----------

    public boolean isShowing() {
        return isVisible();
    }

    public boolean isReplaceMode() {
        return replaceMode;
    }

    /**
     * 显示查找栏。initialQuery 非空时替换当前查询（通常来自编辑器中的选中文本）。
     */
    public void showFind(String initialQuery) {
        open(false, initialQuery);
    }

    public void showReplace(String initialQuery) {
        open(true, initialQuery);
    }

    private void open(boolean replace, String initialQuery) {
        boolean wasShowing = isShowing();
        setVisible(true);
        setManaged(true);
        replaceMode = replace;
        replaceRow.setVisible(replace);
        replaceRow.setManaged(replace);

        boolean queryChanged = false;
        if (initialQuery != null && !initialQuery.isEmpty() && !initialQuery.contains("\n")
                && initialQuery.length() <= 200 && !initialQuery.equals(queryField.getText())) {
            queryField.setText(initialQuery); // 触发监听并实时查找
            queryChanged = true;
        }
        if (!queryChanged) {
            if (queryField.getText().isEmpty()) {
                clearQueryError();
                counterLabel.setText("");
            } else if (!wasShowing || replace) {
                // 重新统计当前活动文档中的匹配数
                totalMatches = -1;
                liveMatch = null;
                currentMatch = null;
                updateCounter();
            } else {
                updateCounter();
            }
        }
        queryField.requestFocus();
        queryField.selectAll();
    }

    /**
     * 关闭查找栏并把焦点还给编辑器。
     */
    public void close() {
        setVisible(false);
        setManaged(false);
        liveMatch = null;
        currentMatch = null;
        CodeArea area = areaSupplier.get();
        if (area != null) {
            area.requestFocus();
        }
    }

    /**
     * 切换标签页时调用：保留查询内容，重置匹配状态并重新计数。
     */
    public void onActiveAreaChanged() {
        totalMatches = -1;
        currentMatch = null;
        liveMatch = null;
        statusOverride = null;
        if (isShowing()) {
            compileQuery();
            updateCounter();
        }
    }

    /**
     * 活动文档内容发生变化（非本栏内部替换）时调用。
     */
    public void onDocumentChanged() {
        if (internalEdit) {
            return;
        }
        totalMatches = -1;
        currentMatch = null;
        liveMatch = null;
        statusOverride = null;
        if (isShowing()) {
            compileQuery();
            updateCounter();
        }
    }

    // ---------- 查询 ----------

    private void onQueryChanged() {
        totalMatches = -1;
        statusOverride = null;
        replacementInvalid = false;
        compileQuery();
        if (!isShowing()) {
            return;
        }
        CodeArea area = areaSupplier.get();
        if (area == null) {
            return;
        }
        if (!patternAvailable) {
            currentMatch = null;
            liveMatch = null;
            updateCounter();
            return;
        }

        String text = area.getText();
        IndexRange selection = area.getSelection();
        int from;
        if (liveMatch != null && selection.getStart() == liveMatch.start() && selection.getEnd() == liveMatch.end()) {
            // 在已有匹配上继续输入：从当前匹配起点继续向后找
            from = liveMatch.start();
        } else if (selection.getEnd() > selection.getStart()) {
            from = selection.getStart();
        } else {
            from = selection.getEnd();
        }

        SearchEngine.Match match = SearchEngine.next(pattern, text, from);
        if (match == null && from > 0) {
            match = SearchEngine.next(pattern, text, 0);
        }
        if (match != null) {
            selectMatch(area, match);
        } else {
            currentMatch = null;
            liveMatch = null;
        }
        updateCounter();
    }

    private void compileQuery() {
        String query = queryField.getText();
        if (query.isEmpty()) {
            pattern = null;
            patternAvailable = false;
            patternInvalid = false;
            queryField.getStyleClass().remove(INPUT_ERROR_CLASS);
            return;
        }
        try {
            pattern = SearchEngine.compile(query, caseButton.isSelected(), regexButton.isSelected());
            patternAvailable = true;
            patternInvalid = false;
            queryField.getStyleClass().remove(INPUT_ERROR_CLASS);
        } catch (PatternSyntaxException e) {
            pattern = null;
            patternAvailable = false;
            patternInvalid = true;
            if (!queryField.getStyleClass().contains(INPUT_ERROR_CLASS)) {
                queryField.getStyleClass().add(INPUT_ERROR_CLASS);
            }
            counterLabel.setTooltip(new Tooltip("正则表达式错误：" + e.getDescription()));
        }
    }

    private boolean ensurePattern() {
        compileQuery();
        if (!patternAvailable) {
            currentMatch = null;
            if (patternInvalid && isShowing()) {
                counterLabel.setText("正则表达式无效");
                applyCounterStyle(true);
            } else if (isShowing()) {
                counterLabel.setText("");
            }
            return false;
        }
        return true;
    }

    private void selectMatch(CodeArea area, SearchEngine.Match match) {
        currentMatch = match;
        liveMatch = match;
        area.selectRange(match.start(), match.end());
        area.requestFollowCaret();
    }

    // ---------- 查找下一个 / 上一个 ----------

    public void findNext() {
        CodeArea area = areaSupplier.get();
        if (area == null) {
            return;
        }
        if (!isShowing()) {
            if (queryField.getText().isEmpty() || !patternAvailable) {
                showFind(null);
                return;
            }
        }
        statusOverride = null;
        if (!ensurePattern()) {
            return;
        }
        totalMatches = -1;
        String text = area.getText();
        IndexRange selection = area.getSelection();
        SearchEngine.Match match = SearchEngine.next(pattern, text, selection.getEnd());
        if (match == null) {
            match = SearchEngine.next(pattern, text, 0);
        }
        applyNavigationResult(area, match);
    }

    public void findPrevious() {
        CodeArea area = areaSupplier.get();
        if (area == null) {
            return;
        }
        if (!isShowing()) {
            if (queryField.getText().isEmpty() || !patternAvailable) {
                showFind(null);
                return;
            }
        }
        statusOverride = null;
        if (!ensurePattern()) {
            return;
        }
        totalMatches = -1;
        String text = area.getText();
        IndexRange selection = area.getSelection();
        SearchEngine.Match match = SearchEngine.previous(pattern, text, selection.getStart());
        if (match == null) {
            match = SearchEngine.previous(pattern, text, text.length());
        }
        applyNavigationResult(area, match);
    }

    private void applyNavigationResult(CodeArea area, SearchEngine.Match match) {
        if (match == null) {
            currentMatch = null;
            liveMatch = null;
            if (isShowing()) {
                updateCounter();
            }
            return;
        }
        selectMatch(area, match);
        if (isShowing()) {
            updateCounter();
        }
    }

    // ---------- 替换 ----------

    public void replaceCurrent() {
        CodeArea area = areaSupplier.get();
        if (area == null || !isShowing() || !replaceMode) {
            return;
        }
        statusOverride = null;
        if (!ensurePattern()) {
            return;
        }
        String text = area.getText();
        IndexRange selection = area.getSelection();
        SearchEngine.Match match = currentMatch;
        boolean selectionIsMatch = match != null
                && selection.getStart() == match.start() && selection.getEnd() == match.end();
        if (!selectionIsMatch) {
            findNext();
            return;
        }

        String replacement = replacementField.getText();
        String expanded;
        try {
            expanded = SearchEngine.expandReplacement(pattern, text, match, replacement, regexButton.isSelected());
        } catch (IllegalArgumentException e) {
            showReplacementError(e.getMessage());
            return;
        }
        clearReplacementError();

        internalEdit = true;
        try {
            area.replaceText(match.start(), match.end(), expanded);
        } finally {
            internalEdit = false;
        }

        totalMatches = -1;
        String newText = area.getText();
        int searchFrom = match.start() + expanded.length();
        SearchEngine.Match next = SearchEngine.next(pattern, newText, searchFrom);
        if (next == null) {
            next = SearchEngine.next(pattern, newText, 0);
        }
        if (next != null) {
            selectMatch(area, next);
        } else {
            currentMatch = null;
            liveMatch = null;
            area.moveTo(Math.min(searchFrom, newText.length()));
        }
        updateCounter();
    }

    public void replaceAll() {
        CodeArea area = areaSupplier.get();
        if (area == null || !isShowing() || !replaceMode) {
            return;
        }
        statusOverride = null;
        if (!ensurePattern()) {
            return;
        }
        String text = area.getText();
        int count = SearchEngine.count(pattern, text);
        if (count == 0) {
            currentMatch = null;
            liveMatch = null;
            totalMatches = 0;
            updateCounter();
            return;
        }

        String newText;
        try {
            newText = SearchEngine.replaceAll(pattern, text, replacementField.getText(), regexButton.isSelected());
        } catch (IllegalArgumentException e) {
            showReplacementError(e.getMessage());
            return;
        }
        clearReplacementError();

        if (!newText.equals(text)) {
            int caret = area.getCaretPosition();
            internalEdit = true;
            try {
                area.replaceText(0, text.length(), newText);
                area.moveTo(Math.min(caret, newText.length()));
            } finally {
                internalEdit = false;
            }
        }
        currentMatch = null;
        liveMatch = null;
        totalMatches = -1;
        statusOverride = "已替换 " + count + " 处";
        counterLabel.setTooltip(null);
        updateCounter();
    }

    private void showReplacementError(String message) {
        replacementInvalid = true;
        if (!replacementField.getStyleClass().contains(INPUT_ERROR_CLASS)) {
            replacementField.getStyleClass().add(INPUT_ERROR_CLASS);
        }
        counterLabel.setTooltip(new Tooltip(message));
        updateCounter();
    }

    private void clearReplacementError() {
        replacementInvalid = false;
        replacementField.getStyleClass().remove(INPUT_ERROR_CLASS);
    }

    // ---------- 计数显示 ----------

    private void updateCounter() {
        if (patternInvalid) {
            counterLabel.setText("正则表达式无效");
            applyCounterStyle(true);
            return;
        }
        if (queryField.getText().isEmpty()) {
            counterLabel.setText("");
            applyCounterStyle(false);
            counterLabel.setTooltip(null);
            return;
        }
        if (replacementInvalid) {
            counterLabel.setText("替换文本有误");
            applyCounterStyle(true);
            return;
        }
        if (!patternAvailable) {
            counterLabel.setText("");
            return;
        }
        counterLabel.setTooltip(null);
        if (statusOverride != null) {
            counterLabel.setText(statusOverride);
            applyCounterStyle(false);
            return;
        }
        CodeArea area = areaSupplier.get();
        if (area == null) {
            counterLabel.setText("");
            return;
        }
        String text = area.getText();
        if (totalMatches < 0) {
            totalMatches = SearchEngine.count(pattern, text);
        }
        if (totalMatches == 0) {
            counterLabel.setText("无结果");
            applyCounterStyle(false);
            return;
        }
        IndexRange selection = area.getSelection();
        SearchEngine.Match match = currentMatch;
        boolean selectionIsMatch = match != null && selection.getEnd() > selection.getStart()
                && selection.getStart() == match.start() && selection.getEnd() == match.end();
        if (selectionIsMatch) {
            int ordinal = SearchEngine.countBefore(pattern, text, match.start()) + 1;
            counterLabel.setText(ordinal + " / " + totalMatches);
        } else {
            counterLabel.setText("共 " + totalMatches + " 处");
        }
        applyCounterStyle(false);
    }

    private void applyCounterStyle(boolean error) {
        if (error) {
            if (!counterLabel.getStyleClass().contains(COUNTER_ERROR_CLASS)) {
                counterLabel.getStyleClass().add(COUNTER_ERROR_CLASS);
            }
        } else {
            counterLabel.getStyleClass().remove(COUNTER_ERROR_CLASS);
        }
    }

    private void clearQueryError() {
        patternInvalid = false;
        queryField.getStyleClass().remove(INPUT_ERROR_CLASS);
        counterLabel.setTooltip(null);
        applyCounterStyle(false);
    }

    /** 当前查找文本（供测试或外部读取）。 */
    public String queryText() {
        return queryField.getText();
    }
}
