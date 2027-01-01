package com.rajkumar.codereditor.ai;

import android.app.Activity;
import android.app.AlertDialog;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import com.rajkumar.codereditor.terminal.TermuxEnvironment;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Helper for installing & launching OpenCode CLI (`opencode-cli.zip`) from GitHub
 * with a proper Android Download Progress Dialog and automatic BYOK API key sync.
 */
public final class OpenCodeCliHelper {

    public static final String OPENCODE_ZIP_URL =
            "https://github.com/raj40870-pixel/library/releases/download/v1.3.1/opencode-cli.zip";

    public interface RunCallback {
        void onExecute(String shellCommand, String displayPrompt);
    }

    private OpenCodeCliHelper() {}

    public static boolean isInstalled(TermuxEnvironment env) {
        if (env == null) return false;
        File py = new File(env.getHomePath(), ".opencode/bin/opencode.py");
        return py.isFile() && py.length() > 100;
    }

    public static void ensureInstalledAndShow(
            Activity activity,
            TermuxEnvironment env,
            String workspaceDir,
            RunCallback callback
    ) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;

        if (isInstalled(env)) {
            showAgentDialog(activity, env, workspaceDir, callback);
            return;
        }

        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(52, 36, 52, 36);

        TextView tvStatus = new TextView(activity);
        tvStatus.setText("Downloading opencode-cli.zip from GitHub...");
        tvStatus.setTextSize(13.5f);
        tvStatus.setPadding(0, 0, 0, 20);
        layout.addView(tvStatus);

        ProgressBar pb = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100);
        pb.setProgress(0);
        pb.setIndeterminate(true);
        layout.addView(pb);

        AlertDialog progressDialog = new AlertDialog.Builder(activity)
                .setTitle("Installing OpenCode CLI")
                .setView(layout)
                .setCancelable(false)
                .create();
        progressDialog.show();

        new Thread(() -> {
            try {
                File binDir = new File(env.getHomePath(), ".opencode/bin");
                if (!binDir.exists()) binDir.mkdirs();

                URL url = new URL(OPENCODE_ZIP_URL);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(30000);
                conn.setInstanceFollowRedirects(true);
                conn.connect();

                int code = conn.getResponseCode();
                if (code != HttpURLConnection.HTTP_OK) {
                    throw new RuntimeException("HTTP " + code);
                }
                int total = conn.getContentLength();

                File zipFile = new File(binDir, "opencode-cli.zip");
                try (InputStream in = conn.getInputStream();
                     FileOutputStream out = new FileOutputStream(zipFile)) {
                    byte[] buf = new byte[4096];
                    int len;
                    long downloaded = 0;
                    while ((len = in.read(buf)) != -1) {
                        out.write(buf, 0, len);
                        downloaded += len;
                        if (total > 0) {
                            int pct = (int) ((downloaded * 100L) / total);
                            long kb = Math.max(1, downloaded / 1024);
                            activity.runOnUiThread(() -> {
                                pb.setIndeterminate(false);
                                pb.setProgress(pct);
                                tvStatus.setText("Downloading opencode-cli.zip (" + kb + " KB) — " + pct + "%");
                            });
                        }
                    }
                }
                conn.disconnect();

                activity.runOnUiThread(() -> {
                    pb.setIndeterminate(true);
                    tvStatus.setText("Extracting OpenCode CLI into ~/.opencode/bin...");
                });

                try (ZipInputStream zis = new ZipInputStream(new java.io.FileInputStream(zipFile))) {
                    ZipEntry entry;
                    byte[] buf = new byte[4096];
                    while ((entry = zis.getNextEntry()) != null) {
                        if (entry.isDirectory()) continue;
                        File outFile = new File(binDir, new File(entry.getName()).getName());
                        try (FileOutputStream fos = new FileOutputStream(outFile)) {
                            int r;
                            while ((r = zis.read(buf)) != -1) {
                                fos.write(buf, 0, r);
                            }
                        }
                        outFile.setExecutable(true, false);
                        zis.closeEntry();
                    }
                }
                zipFile.delete();

                activity.runOnUiThread(() -> {
                    if (progressDialog.isShowing()) progressDialog.dismiss();
                    Toast.makeText(activity, "✅ OpenCode CLI installed!", Toast.LENGTH_SHORT).show();
                    showAgentDialog(activity, env, workspaceDir, callback);
                });
            } catch (Exception e) {
                activity.runOnUiThread(() -> {
                    if (progressDialog.isShowing()) progressDialog.dismiss();
                    Toast.makeText(activity, "Install failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    public static void showAgentDialog(Activity activity, TermuxEnvironment env, String workspaceDir, RunCallback callback) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;

        AiKeyStore keyStore = new AiKeyStore(activity);
        String provider = keyStore.getProvider();
        String apiKey = keyStore.getApiKey();

        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 28, 48, 12);

        TextView info = new TextView(activity);
        String keyStatus = (apiKey != null && !apiKey.isEmpty())
                ? "BYOK Key Synced: " + provider.toUpperCase(Locale.ROOT)
                : "No AI key saved yet (set one in AI Tab first).";
        info.setText("OpenCode CLI Ready (~/.opencode/bin)\nWorkspace: " + workspaceDir + "\n" + keyStatus);
        info.setTextSize(12.5f);
        info.setPadding(0, 0, 0, 20);
        layout.addView(info);

        EditText input = new EditText(activity);
        input.setHint("e.g. Fix bugs in main.cpp and verify it compiles");
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setMinLines(2);
        input.setMaxLines(5);
        layout.addView(input);

        LinearLayout chipRow = new LinearLayout(activity);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        chipRow.setPadding(0, 12, 0, 4);
        android.widget.Button btnPreset = new android.widget.Button(activity);
        btnPreset.setText("🐞 Fix Bugs & Verify Run");
        btnPreset.setTextSize(11.5f);
        btnPreset.setAllCaps(false);
        btnPreset.setOnClickListener(v -> input.setText("Find and fix any bugs in the project files, then compile and run to verify."));
        chipRow.addView(btnPreset);
        layout.addView(chipRow);

        new AlertDialog.Builder(activity)
                .setTitle("🤖 OpenCode CLI Agent")
                .setView(layout)
                .setPositiveButton("Run Agent", (d, w) -> {
                    String prompt = input.getText() != null ? input.getText().toString().trim() : "";
                    if (prompt.isEmpty()) {
                        Toast.makeText(activity, "Enter a task prompt for OpenCode", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String cmd = buildCommand(activity, prompt);
                    callback.onExecute(cmd, prompt);
                })
                .setNeutralButton("Check Version", (d, w) -> showInstalledVersionDialog(activity, env))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private static void showInstalledVersionDialog(Activity activity, TermuxEnvironment env) {
        File py = env != null ? new File(env.getHomePath(), ".opencode/bin/opencode.py") : null;
        if (py == null || !py.isFile()) {
            Toast.makeText(activity, "OpenCode CLI is not installed yet.", Toast.LENGTH_SHORT).show();
            return;
        }
        String versionLine = "OpenCode CLI v1.43.4 (CodeEditor Native Agent)";
        try (java.io.BufferedReader br = new java.io.BufferedReader(new java.io.FileReader(py))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.startsWith("VERSION = ")) {
                    versionLine = line.substring("VERSION = ".length()).replace("\"", "").trim();
                    break;
                }
            }
        } catch (Exception ignored) {}
        new AlertDialog.Builder(activity)
                .setTitle("✅ OpenCode CLI Installed")
                .setMessage(versionLine + "\n\nLocation: " + py.getAbsolutePath() + "\nSize: " + (py.length() / 1024) + " KB")
                .setPositiveButton("OK", null)
                .show();
    }

    public static String buildCommand(Activity activity, String prompt) {
        AiKeyStore keyStore = new AiKeyStore(activity);
        String provider = keyStore.getProvider().toLowerCase(Locale.ROOT).trim();
        String apiKey = keyStore.getApiKey();
        String model = keyStore.getModel();

        StringBuilder sb = new StringBuilder();
        sb.append("export PATH=\"$HOME/.opencode/bin:$PREFIX/bin:$PATH\"; ");

        if (apiKey != null && !apiKey.isEmpty()) {
            String safeKey = shellQuote(apiKey);
            if (provider.contains("gemini") || provider.contains("google")) {
                sb.append("export GEMINI_API_KEY=").append(safeKey).append("; ");
                sb.append("export GOOGLE_GENERATIVE_AI_API_KEY=").append(safeKey).append("; ");
            } else if (provider.contains("groq")) {
                sb.append("export GROQ_API_KEY=").append(safeKey).append("; ");
            } else if (provider.contains("openrouter")) {
                sb.append("export OPENROUTER_API_KEY=").append(safeKey).append("; ");
            } else if (provider.contains("anthropic") || provider.contains("claude")) {
                sb.append("export ANTHROPIC_API_KEY=").append(safeKey).append("; ");
            } else {
                sb.append("export OPENAI_API_KEY=").append(safeKey).append("; ");
            }
        }
        if (model != null && !model.trim().isEmpty()) {
            sb.append("export OPENCODE_MODEL=").append(shellQuote(model.trim())).append("; ");
        }

        sb.append("OC_DIR=\"$HOME/.opencode/bin\"; ");
        sb.append("OC_PY=\"$OC_DIR/opencode.py\"; ");
        sb.append("if ! command -v python3 >/dev/null 2>&1; then ");
        sb.append("echo '[Python 3 required. Run: pkg install python]'; exit 1; ");
        sb.append("fi; ");
        sb.append("if [ ! -f \"$OC_PY\" ]; then ");
        sb.append("echo '[Downloading OpenCode CLI from GitHub...]'; ");
        sb.append("mkdir -p \"$OC_DIR\"; ");
        sb.append("python3 -c \"import urllib.request, zipfile; ");
        sb.append("urllib.request.urlretrieve('").append(OPENCODE_ZIP_URL).append("', '$OC_DIR/opencode-cli.zip'); ");
        sb.append("zipfile.ZipFile('$OC_DIR/opencode-cli.zip').extractall('$OC_DIR')\"; ");
        sb.append("rm -f \"$OC_DIR/opencode-cli.zip\"; ");
        sb.append("chmod 755 \"$OC_DIR/opencode\" \"$OC_PY\" 2>/dev/null; ");
        sb.append("fi; ");

        if (prompt == null || prompt.trim().isEmpty()) {
            sb.append("python3 \"$OC_PY\" --version");
        } else {
            sb.append("python3 \"$OC_PY\" run ").append(shellQuote(prompt.trim()));
        }
        return sb.toString();
    }

    private static String shellQuote(String s) {
        return "'" + s.replace("'", "'\"'\"'") + "'";
    }
}
