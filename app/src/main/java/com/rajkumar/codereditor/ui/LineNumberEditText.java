package com.rajkumar.codereditor.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.Layout;
import android.text.TextWatcher;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.text.Spannable;
import android.text.style.BackgroundColorSpan;
import android.view.ScaleGestureDetector;
import android.view.ViewConfiguration;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatEditText;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class LineNumberEditText extends AppCompatEditText {

    private final Paint lineNumberPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gutterBgPaint = new Paint();
    private final Paint dividerPaint = new Paint();
    private final Paint indentGuidePaint = new Paint();
    private final Paint errorUnderlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint errorLineNumberPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final android.graphics.Path errorSquigglePath = new android.graphics.Path();
    private final Rect rect = new Rect();
    private final Set<Integer> errorLogicalLines = new HashSet<>();

    private int gutterWidth;
    private int digitCount = 2;
    private final float density;

    // Horizontal Scrolling & Dragging
    private int touchSlop;
    private float downX;
    private float downY;
    private float lastDragX;
    private float lastDragY;
    private boolean isHorizontalDragging = false;
    private boolean isVerticalDragging = false;
    private int maxContentWidth = 0;
    private boolean isHorizontallyScrollingEnabled = true;

    // Pinch-to-zoom
    private ScaleGestureDetector scaleGestureDetector;
    private float currentFontSizeSp = 14.5f;
    private static final float MIN_FONT_SIZE_SP = 9.0f;
    private static final float MAX_FONT_SIZE_SP = 40.0f;
    private OnFontSizeChangeListener onFontSizeChangeListener;

    public interface OnFontSizeChangeListener {
        void onFontSizeChanged(float newSizeSp);
    }

    // Undo / Redo history
    private final LinkedList<String> undoStack = new LinkedList<>();
    private final LinkedList<String> redoStack = new LinkedList<>();
    private boolean isUndoRedoOperation = false;
    private static final int MAX_HISTORY = 50;

    // Smart Auto-Closing Brackets & Quotes
    private boolean autoCloseEnabled = true;
    private boolean isSelfModifying = false;

    // Smart Java Case Auto-Correction
    private boolean javaCaseFixEnabled = true;

    // Theme & Syntax Highlighting
    private SyntaxHighlighter.Theme currentTheme = SyntaxHighlighter.THEME_VS_CODE;
    private String currentLanguage = "C++";
    private final Runnable highlightRunnable = this::highlightSyntax;
    private final Runnable analyzeErrorsRunnable = this::analyzeSyntaxErrors;

    public LineNumberEditText(@NonNull Context context) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        init();
    }

    public LineNumberEditText(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        density = context.getResources().getDisplayMetrics().density;
        init();
    }

    public LineNumberEditText(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        density = context.getResources().getDisplayMetrics().density;
        init();
    }

    private void init() {
        setTypeface(Typeface.MONOSPACE);
        setBackgroundColor(Color.parseColor("#181818"));
        setTextColor(Color.parseColor("#E6E6E6"));
        setFontSizeSp(14.5f);

        touchSlop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
        setHorizontallyScrolling(false);

        lineNumberPaint.setColor(Color.parseColor("#666666"));
        lineNumberPaint.setTextSize(getTextSize() * 0.85f);
        lineNumberPaint.setTypeface(Typeface.MONOSPACE);
        lineNumberPaint.setTextAlign(Paint.Align.RIGHT);

        errorUnderlinePaint.setColor(Color.parseColor("#F85149"));
        errorUnderlinePaint.setStyle(Paint.Style.STROKE);
        errorUnderlinePaint.setStrokeCap(Paint.Cap.ROUND);
        errorUnderlinePaint.setStrokeJoin(Paint.Join.ROUND);
        errorUnderlinePaint.setStrokeWidth(1.4f * density);
        errorLineNumberPaint.setColor(Color.parseColor("#F87171"));
        errorLineNumberPaint.setTextSize(getTextSize() * 0.85f);
        errorLineNumberPaint.setTypeface(Typeface.MONOSPACE);
        errorLineNumberPaint.setTextAlign(Paint.Align.RIGHT);

        scaleGestureDetector = new ScaleGestureDetector(getContext(), new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            private float initialSpan;
            private float initialSize;

            @Override
            public boolean onScaleBegin(ScaleGestureDetector detector) {
                initialSpan = detector.getCurrentSpan();
                initialSize = currentFontSizeSp;
                return true;
            }

            @Override
            public boolean onScale(ScaleGestureDetector detector) {
                float span = detector.getCurrentSpan();
                if (initialSpan > 0) {
                    float ratio = span / initialSpan;
                    float targetSize = initialSize * ratio;
                    if (targetSize < MIN_FONT_SIZE_SP) targetSize = MIN_FONT_SIZE_SP;
                    if (targetSize > MAX_FONT_SIZE_SP) targetSize = MAX_FONT_SIZE_SP;
                    if (Math.abs(targetSize - currentFontSizeSp) >= 0.25f) {
                        setFontSizeSp(targetSize);
                    }
                }
                return true;
            }

            @Override
            public void onScaleEnd(ScaleGestureDetector detector) {
                if (onFontSizeChangeListener != null) {
                    onFontSizeChangeListener.onFontSizeChanged(currentFontSizeSp);
                }
            }
        });

        // Blends seamlessly like the reference screenshot
        gutterBgPaint.setColor(Color.parseColor("#181818"));
        dividerPaint.setColor(Color.parseColor("#262626"));
        dividerPaint.setStrokeWidth(1.2f * density);
        indentGuidePaint.setColor(Color.parseColor("#2B303B"));
        indentGuidePaint.setStrokeWidth(1f * density);

        gutterWidth = (int) (38 * density);
        applyEditorPadding();

        addTextChangedListener(new TextWatcher() {
            private String beforeText;

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                if (!isUndoRedoOperation && !isSelfModifying) {
                    beforeText = s.toString();
                }
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (isSelfModifying || isUndoRedoOperation) return;

                // Smart Java Case Auto-Correction
                if (javaCaseFixEnabled && isJavaFile() && count == 1 && before == 0 && start >= 0 && start < s.length()) {
                    char c = s.charAt(start);
                    if (c == ' ' || c == '\n' || c == '.' || c == '(' || c == ';' || c == ',' || c == '<' || c == '[' || c == '}' || c == ')' || c == ']') {
                        checkAndApplyJavaCaseFix(s, start, c);
                    }
                }

                if (!autoCloseEnabled) return;
                if (count == 1 && before == 0 && start >= 0 && start < s.length()) {
                    char c = s.charAt(start);
                    if (c == '(' || c == '{' || c == '[' || c == '"' || c == '\'') {
                        char closing;
                        if (c == '(') closing = ')';
                        else if (c == '{') closing = '}';
                        else if (c == '[') closing = ']';
                        else if (c == '"') closing = '"';
                        else closing = '\'';

                        final int insertPos = start + 1;
                        post(() -> {
                            if (isSelfModifying) return;
                            isSelfModifying = true;
                            try {
                                Editable ed = getText();
                                if (ed != null && insertPos <= ed.length()) {
                                    ed.insert(insertPos, String.valueOf(closing));
                                    setSelection(insertPos);
                                }
                            } finally {
                                isSelfModifying = false;
                            }
                        });
                    } else if (c == '\n' && start > 0) {
                        char prev = s.charAt(start - 1);
                        if (prev == '{' && start + 1 < s.length() && s.charAt(start + 1) == '}') {
                            final int insertPos = start + 1;
                            post(() -> {
                                if (isSelfModifying) return;
                                isSelfModifying = true;
                                try {
                                    Editable ed = getText();
                                    if (ed != null && insertPos <= ed.length()) {
                                        ed.insert(insertPos, "    \n");
                                        setSelection(insertPos + 4);
                                    }
                                } finally {
                                    isSelfModifying = false;
                                }
                            });
                        }
                    }
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (!isUndoRedoOperation && !isSelfModifying && beforeText != null) {
                    undoStack.addLast(beforeText);
                    if (undoStack.size() > MAX_HISTORY) {
                        undoStack.removeFirst();
                    }
                    redoStack.clear();
                }
                updateGutterWidth();
                if (!isSelfModifying) {
                    removeCallbacks(highlightRunnable);
                    postDelayed(highlightRunnable, 150);
                    removeCallbacks(analyzeErrorsRunnable);
                    postDelayed(analyzeErrorsRunnable, 450);
                }
            }
        });
    }

    private void applyEditorPadding() {
        int leftPad = gutterWidth + (int) (14 * density);
        int topPad = (int) (12 * density);
        int rightPad = (int) (16 * density);
        int botPad = (int) (16 * density);
        setPadding(leftPad, topPad, rightPad, botPad);
    }

    private void updateGutterWidth() {
        int lines = Math.max(1, getLineCount());
        int digits = String.valueOf(lines).length();
        if (digits < 2) digits = 2;

        float charWidth = lineNumberPaint.measureText("9");
        int newGutterWidth = (int) (charWidth * digits + (18 * density));
        if (newGutterWidth < (int) (38 * density)) {
            newGutterWidth = (int) (38 * density);
        }

        if (newGutterWidth != gutterWidth) {
            gutterWidth = newGutterWidth;
            digitCount = digits;
            applyEditorPadding();
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int scrollX = getScrollX();
        int scrollY = getScrollY();
        int viewHeight = getHeight();
        int viewWidth = getWidth();

        // 1. Clip and draw editor text to the right of the gutter
        canvas.save();
        canvas.clipRect(scrollX + gutterWidth, scrollY, scrollX + viewWidth, scrollY + viewHeight);
        super.onDraw(canvas);
        Layout textLayout = getLayout();
        if (textLayout != null) {
            CharSequence txt = getText();
            int firstL = Math.max(0, textLayout.getLineForVertical(scrollY));
            int lastL = Math.min(getLineCount() - 1, textLayout.getLineForVertical(scrollY + viewHeight));

            // Draw red-line error highlights and underlines
            if (!errorLogicalLines.isEmpty() && txt != null) {
                int logicalLine = 1;
                int firstLs = textLayout.getLineStart(firstL);
                for (int k = 0; k < firstLs && k < txt.length(); k++) {
                    if (txt.charAt(k) == '\n') logicalLine++;
                }
                for (int i = firstL; i <= lastL; i++) {
                    int ls = textLayout.getLineStart(i);
                    boolean startsLogical = (i == 0 || (ls > 0 && txt.charAt(ls - 1) == '\n'));
                    if (i > firstL && startsLogical) {
                        logicalLine++;
                    }
                    if (errorLogicalLines.contains(logicalLine)) {
                        int le = textLayout.getLineEnd(i);
                        int firstNonWs = ls;
                        while (firstNonWs < le && (txt.charAt(firstNonWs) == ' ' || txt.charAt(firstNonWs) == '\t')) {
                            firstNonWs++;
                        }
                        float startX = (firstNonWs < le)
                                ? getTotalPaddingLeft() + textLayout.getPrimaryHorizontal(firstNonWs)
                                : getTotalPaddingLeft() + textLayout.getLineLeft(i);
                        float endX = Math.max(startX + (12f * density), getTotalPaddingLeft() + textLayout.getLineRight(i));
                        float yBase = textLayout.getLineBaseline(i) + getTotalPaddingTop() + (3.0f * density);
                        float step = 3.0f * density;
                        float amp = 1.3f * density;

                        errorSquigglePath.reset();
                        errorSquigglePath.moveTo(startX, yBase);
                        boolean up = true;
                        for (float x = startX + step; x <= endX; x += step) {
                            errorSquigglePath.lineTo(x, up ? (yBase - amp) : (yBase + amp));
                            up = !up;
                        }
                        canvas.drawPath(errorSquigglePath, errorUnderlinePaint);
                    }
                }
            }

            float spaceW = getPaint().measureText("    ");
            if (spaceW > 4f && txt != null) {
                for (int i = firstL; i <= lastL; i++) {
                    int ls = textLayout.getLineStart(i);
                    int le = textLayout.getLineEnd(i);
                    int spaces = 0;
                    while (ls + spaces < le && txt.charAt(ls + spaces) == ' ') spaces++;
                    int guides = spaces / 4;
                    if (guides > 0) {
                        float top = textLayout.getLineTop(i) + getTotalPaddingTop();
                        float bottom = textLayout.getLineBottom(i) + getTotalPaddingTop();
                        for (int g = 1; g <= guides; g++) {
                            float gx = getTotalPaddingLeft() + (g * spaceW);
                            canvas.drawLine(gx, top, gx, bottom, indentGuidePaint);
                        }
                    }
                }
            }
        }
        canvas.restore();

        // 2. Draw seamless gutter background
        Layout layout = getLayout();
        if (layout != null) {
            canvas.drawRect(scrollX, scrollY, scrollX + gutterWidth, scrollY + viewHeight, gutterBgPaint);

            // 3. Draw subtle vertical divider
            canvas.drawLine(scrollX + gutterWidth, scrollY, scrollX + gutterWidth, scrollY + viewHeight, dividerPaint);

            // 4. Draw line numbers pinned to gutter
            canvas.getClipBounds(rect);
            int lineCount = getLineCount();
            int firstLine = layout.getLineForVertical(rect.top);
            int lastLine = layout.getLineForVertical(rect.bottom);

            CharSequence text = getText();
            int logicalLineNumber = 1;

            if (text != null) {
                int firstLineStart = layout.getLineStart(firstLine);
                for (int i = 0; i < firstLineStart && i < text.length(); i++) {
                    if (text.charAt(i) == '\n') {
                        logicalLineNumber++;
                    }
                }
            }

            float xPos = scrollX + gutterWidth - (8 * density);

            for (int i = firstLine; i <= lastLine && i < lineCount; i++) {
                int lineStart = layout.getLineStart(i);
                boolean isLogicalLine = (i == 0 || (text != null && lineStart > 0 && text.charAt(lineStart - 1) == '\n'));

                if (isLogicalLine) {
                    int baseline = getLineBounds(i, null);
                    Paint p = errorLogicalLines.contains(logicalLineNumber) ? errorLineNumberPaint : lineNumberPaint;
                    canvas.drawText(String.valueOf(logicalLineNumber), xPos, baseline, p);
                    logicalLineNumber++;
                }
            }
        }
    }

    public void insertSymbol(String symbol) {
        int start = Math.max(0, getSelectionStart());
        int end = Math.max(0, getSelectionEnd());
        Editable editable = getText();
        if (editable == null) return;

        // Auto-fix preceding Java case if typing delimiter symbol
        if (isJavaFile() && javaCaseFixEnabled && start == end && start > 0 && symbol != null && !symbol.isEmpty()) {
            char firstChar = symbol.charAt(0);
            if (firstChar == '.' || firstChar == ';' || firstChar == '(' || firstChar == '{' || firstChar == '[' || firstChar == ',' || firstChar == ':') {
                checkAndApplyJavaCaseFix(editable, start, firstChar);
            }
        }

        if (symbol.equals("Tab")) {
            editable.replace(start, end, "    ");
            setSelection(start + 4);
            return;
        }

        // Pair insertion or wrapping
        if (start != end) {
            String selected = editable.subSequence(start, end).toString();
            if (symbol.equals("{}") || symbol.equals("{")) {
                editable.replace(start, end, "{\n    " + selected + "\n}");
            } else if (symbol.equals("()") || symbol.equals("(")) {
                editable.replace(start, end, "(" + selected + ")");
            } else if (symbol.equals("[]") || symbol.equals("[")) {
                editable.replace(start, end, "[" + selected + "]");
            } else if (symbol.equals("\"\"") || symbol.equals("\"")) {
                editable.replace(start, end, "\"" + selected + "\"");
            } else if (symbol.equals("''") || symbol.equals("'")) {
                editable.replace(start, end, "'" + selected + "'");
            } else {
                editable.replace(start, end, symbol);
            }
        } else {
            if (symbol.equals("{}")) {
                editable.insert(start, "{}");
                setSelection(start + 1);
            } else if (symbol.equals("()")) {
                editable.insert(start, "()");
                setSelection(start + 1);
            } else if (symbol.equals("[]")) {
                editable.insert(start, "[]");
                setSelection(start + 1);
            } else if (symbol.equals("\"\"")) {
                editable.insert(start, "\"\"");
                setSelection(start + 1);
            } else if (symbol.equals("''")) {
                editable.insert(start, "''");
                setSelection(start + 1);
            } else {
                isSelfModifying = true;
                try {
                    editable.insert(start, symbol);
                    setSelection(start + symbol.length());
                } finally {
                    isSelfModifying = false;
                }
            }
        }
    }

    public void completeKeyword(String keyword) {
        int cursor = Math.max(0, getSelectionStart());
        Editable editable = getText();
        if (editable == null) return;

        // Find the start of the current word being typed before cursor
        int wordStart = cursor;
        while (wordStart > 0) {
            char c = editable.charAt(wordStart - 1);
            if (Character.isLetterOrDigit(c) || c == '_' || c == '#' || c == '!') {
                wordStart--;
            } else {
                break;
            }
        }

        String toInsert = keyword;
        if (keyword.equals("include") && wordStart > 0 && editable.charAt(wordStart - 1) == '#') {
            toInsert = "include ";
        } else if (keyword.equals("include") && (wordStart == cursor || !editable.subSequence(wordStart, cursor).toString().startsWith("#"))) {
            toInsert = "#include ";
        } else {
            toInsert = keyword + " ";
        }

        editable.replace(wordStart, cursor, toInsert);
        setSelection(wordStart + toInsert.length());
    }

    public String getCurrentWordPrefix() {
        int cursor = Math.max(0, getSelectionStart());
        Editable editable = getText();
        if (editable == null || cursor == 0) return "";

        int wordStart = cursor;
        while (wordStart > 0) {
            char c = editable.charAt(wordStart - 1);
            if (Character.isLetterOrDigit(c) || c == '_' || c == '#' || c == '!') {
                wordStart--;
            } else {
                break;
            }
        }
        return editable.subSequence(wordStart, cursor).toString();
    }

    public void insertKeyword(String keyword) {
        completeKeyword(keyword);
    }

    public void pasteText(String text) {
        if (text == null || text.isEmpty()) return;
        int start = Math.max(0, getSelectionStart());
        int end = Math.max(0, getSelectionEnd());
        Editable editable = getText();
        if (editable == null) return;
        editable.replace(start, end, text);
        setSelection(start + text.length());
        highlightSyntax();
    }

    public void outdentCurrentLine() {
        Editable editable = getText();
        if (editable == null) return;
        int sel = Math.max(0, getSelectionStart());
        int lineStart = sel;
        while (lineStart > 0 && editable.charAt(lineStart - 1) != '\n') {
            lineStart--;
        }
        int removeCount = 0;
        while (removeCount < 4 && lineStart + removeCount < editable.length()
                && editable.charAt(lineStart + removeCount) == ' ') {
            removeCount++;
        }
        if (removeCount == 0 && lineStart < editable.length() && editable.charAt(lineStart) == '\t') {
            removeCount = 1;
        }
        if (removeCount > 0) {
            editable.delete(lineStart, lineStart + removeCount);
        }
    }

    public boolean canUndo() {
        return !undoStack.isEmpty();
    }

    public boolean canRedo() {
        return !redoStack.isEmpty();
    }

    public void undo() {
        if (canUndo()) {
            isUndoRedoOperation = true;
            String current = getText() != null ? getText().toString() : "";
            redoStack.addLast(current);
            String previous = undoStack.removeLast();
            setText(previous);
            setSelection(Math.min(previous.length(), getSelectionStart()));
            isUndoRedoOperation = false;
        }
    }

    public void redo() {
        if (canRedo()) {
            isUndoRedoOperation = true;
            String current = getText() != null ? getText().toString() : "";
            undoStack.addLast(current);
            String next = redoStack.removeLast();
            setText(next);
            setSelection(Math.min(next.length(), getSelectionStart()));
            isUndoRedoOperation = false;
        }
    }

    public void setOnFontSizeChangeListener(OnFontSizeChangeListener listener) {
        this.onFontSizeChangeListener = listener;
    }

    public void setFontSizeSp(float sizeSp) {
        if (sizeSp < MIN_FONT_SIZE_SP) sizeSp = MIN_FONT_SIZE_SP;
        if (sizeSp > MAX_FONT_SIZE_SP) sizeSp = MAX_FONT_SIZE_SP;
        this.currentFontSizeSp = sizeSp;
        setTextSize(TypedValue.COMPLEX_UNIT_SP, currentFontSizeSp);
    }

    public float getFontSizeSp() {
        return currentFontSizeSp;
    }

    public void setAutoCloseEnabled(boolean enabled) {
        this.autoCloseEnabled = enabled;
    }

    public boolean isAutoCloseEnabled() {
        return autoCloseEnabled;
    }

    public void setJavaCaseFixEnabled(boolean enabled) {
        this.javaCaseFixEnabled = enabled;
    }

    public boolean isJavaCaseFixEnabled() {
        return javaCaseFixEnabled;
    }

    public boolean isJavaFile() {
        return currentLanguage != null && (
                currentLanguage.toLowerCase().endsWith(".java") ||
                currentLanguage.equalsIgnoreCase("java")
        );
    }

    private void checkAndApplyJavaCaseFix(CharSequence s, int triggerPos, char triggerChar) {
        if (triggerPos <= 0 || s == null) return;
        if (JavaCaseHelper.isInsideStringOrComment(s, triggerPos)) return;

        int wordEnd = triggerPos;
        int wordStart = triggerPos;
        while (wordStart > 0) {
            char prev = s.charAt(wordStart - 1);
            if (Character.isLetterOrDigit(prev) || prev == '_' || prev == '@') {
                wordStart--;
            } else {
                break;
            }
        }

        if (wordStart < wordEnd) {
            String word = s.subSequence(wordStart, wordEnd).toString();
            String replacement = JavaCaseHelper.getReplacement(word, triggerChar);
            if (replacement != null && !replacement.equals(word)) {
                final int wStart = wordStart;
                final int wEnd = wordEnd;
                final String finalReplacement = replacement;
                post(() -> {
                    if (isSelfModifying) return;
                    isSelfModifying = true;
                    try {
                        Editable ed = getText();
                        if (ed != null && wEnd <= ed.length()) {
                            String current = ed.subSequence(wStart, wEnd).toString();
                            if (current.equals(word)) {
                                int oldCursor = getSelectionStart();
                                ed.replace(wStart, wEnd, finalReplacement);
                                int diff = finalReplacement.length() - word.length();
                                if (diff != 0 && oldCursor >= wEnd) {
                                    setSelection(Math.min(ed.length(), oldCursor + diff));
                                }
                            }
                        }
                    } finally {
                        isSelfModifying = false;
                    }
                });
            }
        }
    }

    public void setCurrentLanguage(String language) {
        this.currentLanguage = language;
        highlightSyntax();
        analyzeSyntaxErrors();
    }

    public String getCurrentLanguage() {
        return currentLanguage;
    }

    public void applyTheme(SyntaxHighlighter.Theme theme) {
        if (theme == null) return;
        this.currentTheme = theme;
        setBackgroundColor(theme.bgColor);
        setTextColor(theme.textColor);
        gutterBgPaint.setColor(theme.gutterColor);
        dividerPaint.setColor(theme.dividerColor);
        lineNumberPaint.setColor(theme.lineNumberColor);
        invalidate();
        highlightSyntax();
    }

    public SyntaxHighlighter.Theme getCurrentTheme() {
        return currentTheme;
    }

    public void highlightSyntax() {
        if (isSelfModifying) return;
        Editable s = getText();
        if (s != null && s.length() > 0) {
            isSelfModifying = true;
            try {
                SyntaxHighlighter.highlight(s, currentLanguage);
            } finally {
                isSelfModifying = false;
            }
        }
    }

    @Override
    public void setTextSize(int unit, float size) {
        super.setTextSize(unit, size);
        if (lineNumberPaint != null) {
            lineNumberPaint.setTextSize(getTextSize() * 0.85f);
            updateGutterWidth();
            invalidate();
        }
    }

    @Override
    public void setTypeface(@Nullable Typeface tf) {
        super.setTypeface(tf);
        if (lineNumberPaint != null && tf != null) {
            lineNumberPaint.setTypeface(tf);
            updateGutterWidth();
            invalidate();
        }
    }

    @Override
    public void setTypeface(@Nullable Typeface tf, int style) {
        super.setTypeface(tf, style);
        if (lineNumberPaint != null && tf != null) {
            lineNumberPaint.setTypeface(tf);
            updateGutterWidth();
            invalidate();
        }
    }

    @Override
    public void setHorizontallyScrolling(boolean whether) {
        super.setHorizontallyScrolling(whether);
        this.isHorizontallyScrollingEnabled = whether;
        if (!whether) {
            scrollTo(0, getScrollY());
        }
    }

    public boolean isHorizontallyScrollingEnabled() {
        return isHorizontallyScrollingEnabled;
    }

    private void updateMaxContentWidth() {
        Layout layout = getLayout();
        if (layout == null) {
            maxContentWidth = 0;
            return;
        }
        float maxWidth = 0;
        int count = layout.getLineCount();
        for (int i = 0; i < count; i++) {
            float w = layout.getLineWidth(i);
            if (w > maxWidth) {
                maxWidth = w;
            }
        }
        maxContentWidth = (int) Math.ceil(maxWidth);
    }

    private int computeMaxScrollX() {
        int viewWidth = getWidth();
        if (viewWidth <= 0) return 0;
        int totalWidth = getCompoundPaddingLeft() + maxContentWidth + getCompoundPaddingRight();
        if (totalWidth <= viewWidth) return 0;
        return (totalWidth - viewWidth) + (int) (60 * density);
    }

    @Override
    protected int computeHorizontalScrollRange() {
        return Math.max(getWidth(), getCompoundPaddingLeft() + maxContentWidth + getCompoundPaddingRight());
    }

    @Override
    protected int computeHorizontalScrollOffset() {
        return getScrollX();
    }

    @Override
    protected int computeHorizontalScrollExtent() {
        return getWidth();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (scaleGestureDetector != null) {
            scaleGestureDetector.onTouchEvent(event);
        }

        if (event.getPointerCount() > 1) {
            isHorizontalDragging = false;
            if (getParent() != null) {
                getParent().requestDisallowInterceptTouchEvent(true);
            }
            return true;
        }

        if (!isHorizontallyScrollingEnabled) {
            return super.onTouchEvent(event);
        }

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                lastDragX = downX;
                lastDragY = downY;
                isHorizontalDragging = false;
                isVerticalDragging = false;
                updateMaxContentWidth();
                super.onTouchEvent(event);
                return true;

            case MotionEvent.ACTION_MOVE:
                float currentX = event.getX();
                float currentY = event.getY();
                float deltaX = currentX - downX;
                float deltaY = currentY - downY;

                if (!isHorizontalDragging && !isVerticalDragging) {
                    if (Math.abs(deltaX) > touchSlop && Math.abs(deltaX) > Math.abs(deltaY) * 1.1f) {
                        isHorizontalDragging = true;
                        if (getParent() != null) {
                            getParent().requestDisallowInterceptTouchEvent(true);
                        }
                    } else if (Math.abs(deltaY) > touchSlop) {
                        isVerticalDragging = true;
                    }
                }

                if (isHorizontalDragging) {
                    if (getParent() != null) {
                        getParent().requestDisallowInterceptTouchEvent(true);
                    }
                    float dx = lastDragX - currentX;
                    int maxScrollX = computeMaxScrollX();
                    int newScrollX = Math.max(0, Math.min(maxScrollX, getScrollX() + (int) dx));
                    scrollTo(newScrollX, getScrollY());
                    lastDragX = currentX;
                    return true;
                }
                break;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (isHorizontalDragging) {
                    isHorizontalDragging = false;
                    return true;
                }
                break;
        }

        return super.onTouchEvent(event);
    }

    public void analyzeSyntaxErrors() {
        Editable ed = getText();
        String code = ed != null ? ed.toString() : "";
        Set<Integer> detected = SyntaxErrorAnalyzer.analyze(code, currentLanguage);
        if (!detected.equals(errorLogicalLines)) {
            errorLogicalLines.clear();
            errorLogicalLines.addAll(detected);
            invalidate();
        }
    }
}
