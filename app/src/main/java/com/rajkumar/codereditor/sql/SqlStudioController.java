package com.rajkumar.codereditor.sql;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.TableRow;
import android.widget.TextView;

import com.rajkumar.codereditor.R;
import com.rajkumar.codereditor.databinding.LayoutSqlResultsBinding;

import java.util.ArrayList;
import java.util.List;

/**
 * Embedded SSMS-style SQL Studio controller backed by Android's native SQLite engine.
 * Executes SQL scripts and renders bordered Data Grid table boxes, Messages, and Table Schema.
 */
public class SqlStudioController {

    private final Context context;
    private final LayoutSqlResultsBinding binding;
    private final String dbName = "ExamPractice.db";
    private SQLiteDatabase database;

    private enum SubTab { RESULTS, MESSAGES, TABLES }
    private SubTab currentTab = SubTab.RESULTS;

    public SqlStudioController(Context context, LayoutSqlResultsBinding binding) {
        this.context = context;
        this.binding = binding;
        initDatabase();
        bindEvents();
    }

    private void initDatabase() {
        try {
            database = context.openOrCreateDatabase(dbName, Context.MODE_PRIVATE, null);
            // Seed a clean Students table for immediate exam practice if DB is brand new
            try (Cursor c = database.rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name NOT LIKE 'android_%'", null)) {
                if (c.getCount() == 0) {
                    database.execSQL("CREATE TABLE IF NOT EXISTS Students (id INTEGER PRIMARY KEY, name TEXT NOT NULL, course TEXT, marks INTEGER);");
                    database.execSQL("INSERT INTO Students (id, name, course, marks) VALUES (101, 'Kamaljit', 'DBMS', 94), (102, 'Aman', 'Java', 89), (103, 'Priya', 'Web', 87), (104, 'Rohit', 'SQL', 85);");
                }
            }
        } catch (Exception ignored) {}
    }

    private void bindEvents() {
        binding.tvSqlDbBadge.setText("SQLite: " + dbName);
        binding.btnSqlClose.setOnClickListener(v -> binding.sqlResultsPanel.setVisibility(View.GONE));
        binding.btnSqlTabResults.setOnClickListener(v -> switchSubTab(SubTab.RESULTS));
        binding.btnSqlTabMessages.setOnClickListener(v -> switchSubTab(SubTab.MESSAGES));
        binding.btnSqlTabTables.setOnClickListener(v -> {
            refreshTablesSchema();
            switchSubTab(SubTab.TABLES);
        });
    }

    private void switchSubTab(SubTab tab) {
        currentTab = tab;
        binding.svSqlGridVertical.setVisibility(tab == SubTab.RESULTS ? View.VISIBLE : View.GONE);
        binding.svSqlMessages.setVisibility(tab != SubTab.RESULTS ? View.VISIBLE : View.GONE);

        styleTabHeader(binding.btnSqlTabResults, tab == SubTab.RESULTS);
        styleTabHeader(binding.btnSqlTabMessages, tab == SubTab.MESSAGES);
        styleTabHeader(binding.btnSqlTabTables, tab == SubTab.TABLES);
    }

    private void styleTabHeader(TextView tv, boolean active) {
        tv.setTextColor(active ? Color.WHITE : Color.parseColor("#8B8D98"));
        tv.setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
    }

    public void executeScript(String sqlScript) {
        if (database == null || !database.isOpen()) {
            initDatabase();
        }
        binding.sqlResultsPanel.setVisibility(View.VISIBLE);
        binding.sqlResultsPanel.requestLayout();
        long startNs = System.nanoTime();

        List<String> statements = splitStatements(sqlScript);
        if (statements.isEmpty()) {
            showError("No SQL statements to execute.", 0);
            return;
        }

        StringBuilder msgLog = new StringBuilder();
        List<String> lastColumns = null;
        List<String[]> lastRows = null;
        int totalAffected = 0;

        try {
            for (String stmt : statements) {
                String trimmed = normalizeDialectSql(stmt.trim(), msgLog);
                if (trimmed == null || trimmed.isEmpty()) continue;

                String upper = trimmed.toUpperCase();
                boolean returnsRows = upper.startsWith("SELECT")
                        || upper.startsWith("PRAGMA")
                        || upper.startsWith("EXPLAIN")
                        || upper.startsWith("WITH");

                if (returnsRows) {
                    try (Cursor cursor = database.rawQuery(trimmed, null)) {
                        String[] colNames = cursor.getColumnNames();
                        lastColumns = new ArrayList<>();
                        for (String col : colNames) lastColumns.add(col);
                        lastRows = new ArrayList<>();
                        while (cursor.moveToNext()) {
                            String[] row = new String[colNames.length];
                            for (int i = 0; i < colNames.length; i++) {
                                row[i] = cursor.isNull(i) ? "NULL" : cursor.getString(i);
                            }
                            lastRows.add(row);
                        }
                        msgLog.append("(").append(lastRows.size()).append(" row(s) returned)\n");
                    }
                } else {
                    database.execSQL(trimmed);
                    msgLog.append("Command completed successfully: ").append(previewSql(trimmed)).append("\n");
                    totalAffected++;
                }
            }

            long elapsedMs = Math.max(1L, (System.nanoTime() - startNs) / 1_000_000L);

            if (lastColumns != null && lastRows != null) {
                renderGrid(lastColumns, lastRows);
                switchSubTab(SubTab.RESULTS);
                binding.tvSqlFooterStatus.setTextColor(Color.parseColor("#4CAF50"));
                binding.tvSqlFooterStatus.setText("✓ Query executed successfully");
                binding.tvSqlFooterRows.setText(lastRows.size() + " rows • " + elapsedMs + " ms");
            } else {
                binding.tlSqlGrid.removeAllViews();
                switchSubTab(SubTab.MESSAGES);
                binding.tvSqlFooterStatus.setTextColor(Color.parseColor("#4CAF50"));
                binding.tvSqlFooterStatus.setText("✓ " + totalAffected + " statement(s) succeeded");
                binding.tvSqlFooterRows.setText("Done • " + elapsedMs + " ms");
            }

            msgLog.append("\nCompletion time: ").append(elapsedMs).append(" ms");
            binding.tvSqlMessages.setTextColor(Color.parseColor("#D4D4D8"));
            binding.tvSqlMessages.setText(msgLog.toString());

        } catch (Exception ex) {
            long elapsedMs = Math.max(1L, (System.nanoTime() - startNs) / 1_000_000L);
            showError(ex.getMessage() != null ? ex.getMessage() : "SQL Execution Error", elapsedMs);
        }
    }

    private void showError(String errorMsg, long elapsedMs) {
        binding.tvSqlMessages.setTextColor(Color.parseColor("#EF5350"));
        binding.tvSqlMessages.setText("SQL Error:\n" + errorMsg);
        binding.tvSqlFooterStatus.setTextColor(Color.parseColor("#EF5350"));
        binding.tvSqlFooterStatus.setText("✗ Execution failed");
        binding.tvSqlFooterRows.setText(elapsedMs + " ms");
        switchSubTab(SubTab.MESSAGES);
    }

    private void renderGrid(List<String> columns, List<String[]> rows) {
        binding.tlSqlGrid.removeAllViews();
        float d = context.getResources().getDisplayMetrics().density;
        int padH = (int) (10 * d);
        int padV = (int) (6 * d);

        // Header row
        TableRow header = new TableRow(context);
        header.addView(buildCell("#", true, true, padH, padV));
        for (String col : columns) {
            header.addView(buildCell(col, true, false, padH, padV));
        }
        binding.tlSqlGrid.addView(header);

        // Data rows
        for (int r = 0; r < rows.size(); r++) {
            TableRow tr = new TableRow(context);
            tr.addView(buildCell(String.valueOf(r + 1), false, true, padH, padV));
            String[] values = rows.get(r);
            for (String val : values) {
                tr.addView(buildCell(val, false, false, padH, padV));
            }
            binding.tlSqlGrid.addView(tr);
        }
    }

    private TextView buildCell(String text, boolean isHeader, boolean isIndex, int padH, int padV) {
        TextView tv = new TextView(context);
        tv.setText(text);
        tv.setBackgroundResource(isHeader ? R.drawable.bg_sql_header : R.drawable.bg_sql_cell);
        tv.setPadding(padH, padV, padH, padV);
        tv.setTypeface(Typeface.MONOSPACE, isHeader ? Typeface.BOLD : Typeface.NORMAL);
        tv.setTextSize(11.5f);
        tv.setGravity(isIndex ? Gravity.CENTER : Gravity.START | Gravity.CENTER_VERTICAL);
        if (isHeader) {
            tv.setTextColor(Color.parseColor("#E2E8F0"));
        } else if (isIndex) {
            tv.setTextColor(Color.parseColor("#71717A"));
        } else if ("NULL".equals(text)) {
            tv.setTextColor(Color.parseColor("#64748B"));
        } else {
            tv.setTextColor(Color.parseColor("#D4D4D8"));
        }
        return tv;
    }

    private void refreshTablesSchema() {
        if (database == null || !database.isOpen()) return;
        StringBuilder sb = new StringBuilder("Tables in " + dbName + ":\n\n");
        try (Cursor c = database.rawQuery(
                "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name NOT LIKE 'android_%' ORDER BY name", null)) {
            while (c.moveToNext()) {
                String tname = c.getString(0);
                sb.append("• ").append(tname).append(" (");
                try (Cursor cols = database.rawQuery("PRAGMA table_info(\"" + tname + "\")", null)) {
                    boolean first = true;
                    while (cols.moveToNext()) {
                        if (!first) sb.append(", ");
                        sb.append(cols.getString(1)).append(" ").append(cols.getString(2));
                        first = false;
                    }
                }
                sb.append(")\n");
            }
        } catch (Exception e) {
            sb.append("Error reading schema: ").append(e.getMessage());
        }
        binding.tvSqlMessages.setTextColor(Color.parseColor("#93C5FD"));
        binding.tvSqlMessages.setText(sb.toString());
    }

    private List<String> splitStatements(String sql) {
        List<String> list = new ArrayList<>();
        if (sql == null) return list;
        StringBuilder cur = new StringBuilder();
        boolean inSingleQuote = false;
        boolean inLineComment = false;
        for (int i = 0; i < sql.length(); i++) {
            char ch = sql.charAt(i);
            char next = (i + 1 < sql.length()) ? sql.charAt(i + 1) : '\0';
            if (inLineComment) {
                if (ch == '\n') {
                    inLineComment = false;
                    cur.append(ch);
                }
                continue;
            }
            if (!inSingleQuote && ch == '-' && next == '-') {
                inLineComment = true;
                i++;
                continue;
            }
            if (ch == '\'') {
                inSingleQuote = !inSingleQuote;
                cur.append(ch);
            } else if (ch == ';' && !inSingleQuote) {
                String s = cur.toString().trim();
                if (!s.isEmpty()) list.add(s);
                cur.setLength(0);
            } else {
                cur.append(ch);
            }
        }
        String tail = cur.toString().trim();
        if (!tail.isEmpty()) list.add(tail);
        return list;
    }

    private String normalizeDialectSql(String stmt, StringBuilder msgLog) {
        if (stmt == null || stmt.isEmpty()) return "";
        String upper = stmt.toUpperCase().replaceAll("\\s+", " ").trim();
        if (upper.equals("SHOW TABLES") || upper.startsWith("SHOW TABLES ")) {
            return "SELECT name AS Tables_in_" + dbName.replace(".db", "")
                    + " FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name NOT LIKE 'android_%' ORDER BY name";
        }
        if (upper.startsWith("DESCRIBE ") || upper.startsWith("DESC ")) {
            String[] parts = stmt.trim().split("\\s+");
            if (parts.length >= 2) {
                String table = parts[1].replaceAll("[\"`';]", "");
                return "PRAGMA table_info(\"" + table + "\")";
            }
        }
        if (upper.startsWith("CREATE DATABASE ") || upper.startsWith("USE ")) {
            msgLog.append("Info: Using active SQLite database ").append(dbName)
                  .append(" (skipped '").append(previewSql(stmt)).append("')\n");
            return "";
        }
        // Normalize common MySQL DDL keywords cleanly for SQLite
        String normalized = stmt.replaceAll("(?i)\\bINT\\s+AUTO_INCREMENT\\b", "INTEGER")
                .replaceAll("(?i)\\bAUTO_INCREMENT\\b", "AUTOINCREMENT");
        return normalized;
    }

    private String previewSql(String stmt) {
        String oneLine = stmt.replace('\n', ' ').replaceAll("\\s+", " ").trim();
        return oneLine.length() > 48 ? oneLine.substring(0, 48) + "..." : oneLine;
    }
}
