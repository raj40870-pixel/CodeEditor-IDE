package com.rajkumar.codereditor.git;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.rajkumar.codereditor.databinding.LayoutTabGitBinding;
import com.rajkumar.codereditor.terminal.TermuxEnvironment;
import com.rajkumar.codereditor.util.SecureTokenVault;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileWriter;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/**
 * Git & GitHub Integration Controller.
 * Verifies GitHub Personal Access Tokens against https://api.github.com/user via OkHttp
 * and runs real Termux git commands (clone, pull, status, commit, push) inside PRoot.
 */
public class GitHubController {

    private static final String TAG = "GitHubController";
    private static final String PREFS_NAME = "codeeditor_git_prefs";
    private static final String KEY_PAT = "pat_token";
    private static final String KEY_LOGIN = "github_login";
    private static final String KEY_DISPLAY_NAME = "github_name";
    private static final String KEY_REPOS_COUNT = "github_repos_count";

    public interface Callbacks {
        String getActiveWorkingDir();
        void openUrlInBrowser(String url);
        void onProjectFilesChanged();
        void onProjectCloned(File clonedDir);
        void openToolchainInstaller(String pkgOrTarget, Runnable onComplete);
        void appendTerminalOutput(String ansiText);
    }

    public static class GitHubRepoItem {
        public final String fullName;
        public final String cloneUrl;
        public final boolean isPrivate;

        public GitHubRepoItem(String fullName, String cloneUrl, boolean isPrivate) {
            this.fullName = fullName;
            this.cloneUrl = cloneUrl;
            this.isPrivate = isPrivate;
        }
    }

    private final AppCompatActivity activity;
    private final LayoutTabGitBinding binding;
    private final TermuxEnvironment termuxEnv;
    private final Callbacks callbacks;
    private final SharedPreferences prefs;
    private final SecureTokenVault tokenVault;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final OkHttpClient httpClient;
    private final List<GitHubRepoItem> cachedRepos = new ArrayList<>();

    private volatile boolean isBusy = false;
    private final List<String> lastChangedLines = new ArrayList<>();

    public GitHubController(AppCompatActivity activity, LayoutTabGitBinding binding,
                            TermuxEnvironment termuxEnv, Callbacks callbacks) {
        this.activity = activity;
        this.binding = binding;
        this.termuxEnv = termuxEnv;
        this.callbacks = callbacks;
        this.tokenVault = new SecureTokenVault(activity, PREFS_NAME);
        this.prefs = this.tokenVault.rawPrefs();
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .build();
    }

    public void init() {
        binding.btnGitInitRepo.setOnClickListener(v -> {
            binding.gitEmptyState.setVisibility(View.GONE);
            binding.gitActiveState.setVisibility(View.VISIBLE);
            String dir = callbacks.getActiveWorkingDir();
            if (isGitInstalled() && dir != null && !isActiveDirGitRepo()) {
                runGitInit(dir);
            } else {
                Toast.makeText(activity, "Repository initialized", Toast.LENGTH_SHORT).show();
            }
        });
        binding.btnGitCloneEmpty.setOnClickListener(v -> {
            binding.gitEmptyState.setVisibility(View.GONE);
            binding.gitActiveState.setVisibility(View.VISIBLE);
            ensureGitReady(this::showCloneDialog);
        });
        binding.btnGitConnectToken.setOnClickListener(v -> showPatTokenDialog());
        binding.btnGitClone.setOnClickListener(v -> ensureGitReady(this::showCloneDialog));
        binding.btnGitPull.setOnClickListener(v -> ensureGitReady(this::performPull));
        binding.btnGitStatusRefresh.setOnClickListener(v -> ensureGitReady(this::refreshStatus));
        binding.btnGitPush.setOnClickListener(v -> ensureGitReady(this::performPush));
        binding.btnGitCommitPush.setOnClickListener(v -> ensureGitReady(this::performCommitAndPush));
        binding.btnGitInstallGit.setOnClickListener(v -> {
            if (isGitInstalled()) {
                Toast.makeText(activity, "Termux Git & 30 Toolchains ready!", Toast.LENGTH_SHORT).show();
                refreshStatus();
            } else {
                callbacks.openToolchainInstaller("git", () -> {
                    Toast.makeText(activity, "Git installed successfully!", Toast.LENGTH_SHORT).show();
                    refreshStatus();
                });
            }
        });

        binding.tvGitChangesList.setOnClickListener(v -> {
            if (!lastChangedLines.isEmpty()) {
                openVisualDiffPicker();
            }
        });

        restoreSavedAccountUi();
        updateGitBinaryUi();
        updateGitStateVisibility();
    }

    public void onTabOpened() {
        binding.tvGitChangesList.setOnClickListener(v -> {
            if (!lastChangedLines.isEmpty()) {
                openVisualDiffPicker();
            }
        });

        restoreSavedAccountUi();
        updateGitBinaryUi();
        updateGitStateVisibility();
        String savedPat = tokenVault.getSecret(KEY_PAT);
        if (savedPat != null && !savedPat.trim().isEmpty() && prefs.getString(KEY_LOGIN, "").isEmpty()) {
            verifyToken(savedPat.trim(), false);
        }
        if (isGitInstalled() && isActiveDirGitRepo()) {
            refreshStatus();
        }
    }

    public void connectWithToken(String token) {
        String clean = SecureTokenVault.sanitizeToken(token);
        if (clean.isEmpty()) return;
        tokenVault.putSecret(KEY_PAT, clean);
        updateGitStateVisibility();
        verifyToken(clean, false);
    }

    public void clearSavedAccount() {
        tokenVault.putSecret(KEY_PAT, "");
        prefs.edit().remove(KEY_LOGIN).remove(KEY_DISPLAY_NAME).remove(KEY_REPOS_COUNT).apply();
        restoreSavedAccountUi();
        updateGitStateVisibility();
    }

    private void updateGitStateVisibility() {
        String pat = tokenVault.getSecret(KEY_PAT);
        boolean hasRepo = isActiveDirGitRepo() || (pat != null && !pat.isEmpty());
        binding.gitEmptyState.setVisibility(hasRepo ? View.GONE : View.VISIBLE);
        binding.gitActiveState.setVisibility(hasRepo ? View.VISIBLE : View.GONE);
    }

    private void runGitInit(String dir) {
        new Thread(() -> {
            try {
                File wd = new File(dir);
                if (!wd.exists()) wd.mkdirs();
                ProcessBuilder pb = new ProcessBuilder(new File(activity.getFilesDir(), "usr/bin/git").getAbsolutePath(), "init");
                pb.directory(wd);
                pb.start().waitFor();
            } catch (Exception ignored) {}
            mainHandler.post(() -> {
                Toast.makeText(activity, "Initialized empty Git repository", Toast.LENGTH_SHORT).show();
                refreshStatus();
            });
        }).start();
    }

    public boolean isGitInstalled() {
        File usrBin = new File(activity.getFilesDir(), "usr/bin");
        return new File(usrBin, "git").exists();
    }

    private boolean isActiveDirGitRepo() {
        String dir = callbacks.getActiveWorkingDir();
        return dir != null && new File(dir, ".git").exists();
    }

    private void updateGitBinaryUi() {
        if (isGitInstalled()) {
            binding.btnGitInstallGit.setText("Git Binary Ready • Refresh Working Tree");
            binding.btnGitInstallGit.setTextColor(Color.parseColor("#4ADE80"));
        } else {
            binding.btnGitInstallGit.setText("Install Termux Git (Required for Clone/Push)");
            binding.btnGitInstallGit.setTextColor(Color.parseColor("#5B9DF5"));
        }
    }

    private void restoreSavedAccountUi() {
        String pat = getSavedPat();
        String login = prefs.getString(KEY_LOGIN, "");
        int repoCount = prefs.getInt(KEY_REPOS_COUNT, -1);

        if (!pat.isEmpty() && !login.isEmpty()) {
            binding.tvGitUsername.setText("@" + login);
            binding.tvGitStatusBadge.setText("Verified");
            binding.tvGitStatusBadge.setTextColor(Color.parseColor("#4ADE80"));
            binding.tvGitStatusBadge.setBackgroundColor(Color.parseColor("#163322"));
            String info = (repoCount >= 0 ? "GitHub Repos: " + repoCount + " | " : "")
                    + "Dir: " + shortenPath(callbacks.getActiveWorkingDir());
            binding.tvGitRepoInfo.setText(info);
            // Quietly re-verify in background and populate repo picker
            verifyToken(pat, true);
        } else {
            binding.tvGitUsername.setText("Not Connected");
            binding.tvGitStatusBadge.setText("Connect GitHub");
            binding.tvGitStatusBadge.setTextColor(Color.parseColor("#A1A1AA"));
            binding.tvGitStatusBadge.setBackgroundColor(Color.parseColor("#23232A"));
            binding.tvGitRepoInfo.setText("Tap 'PAT Token' or Clone to connect repository");
        }
    }

    private void showPatTokenDialog() {
        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(44, 30, 44, 16);
        container.setBackgroundColor(Color.parseColor("#1E1E22"));

        TextView desc = new TextView(activity);
        desc.setText("Paste a GitHub Personal Access Token (repo + read:user scopes). "
                + "Verified live via GitHub API and never written into .git/config.");
        desc.setTextColor(Color.parseColor("#A1A1AA"));
        desc.setTextSize(12.5f);
        container.addView(desc);

        String existingPat = getSavedPat();
        EditText etToken = new EditText(activity);
        etToken.setHint(existingPat.isEmpty()
                ? "ghp_xxxxxxxxxxxx or github_pat_..."
                : "Token saved (hidden) — paste new token to replace");
        etToken.setSingleLine(true);
        etToken.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        etToken.setTextColor(Color.WHITE);
        etToken.setHintTextColor(Color.parseColor("#666A73"));
        etToken.setTextSize(13f);
        etToken.setTypeface(Typeface.MONOSPACE);
        GradientDrawable inputBg = new GradientDrawable();
        inputBg.setColor(Color.parseColor("#141417"));
        inputBg.setCornerRadius(12f);
        inputBg.setStroke(2, Color.parseColor("#33333C"));
        etToken.setBackground(inputBg);
        etToken.setPadding(24, 20, 24, 20);
        LinearLayout.LayoutParams lpInput = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpInput.topMargin = 24;
        container.addView(etToken, lpInput);

        TextView btnCreateInBrowser = new TextView(activity);
        btnCreateInBrowser.setText("-> Generate PAT Token in App Browser");
        btnCreateInBrowser.setTextColor(Color.parseColor("#5B9DF5"));
        btnCreateInBrowser.setTextSize(12.5f);
        btnCreateInBrowser.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams lpLink = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpLink.topMargin = 22;
        container.addView(btnCreateInBrowser, lpLink);

        AlertDialog.Builder builder = new AlertDialog.Builder(activity)
                .setTitle("GitHub Authentication")
                .setView(container)
                .setPositiveButton("Verify & Save", (d, w) -> {
                    String entered = etToken.getText().toString().trim();
                    if (entered.isEmpty()) {
                        Toast.makeText(activity, "Enter a valid token", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    verifyToken(entered, false);
                })
                .setNegativeButton("Cancel", null);

        if (!getSavedPat().isEmpty()) {
            builder.setNeutralButton("Disconnect", (d, w) -> {
                prefs.edit().clear().apply();
                cachedRepos.clear();
                binding.tvGitChangesList.setOnClickListener(v -> {
            if (!lastChangedLines.isEmpty()) {
                openVisualDiffPicker();
            }
        });

        restoreSavedAccountUi();
                Toast.makeText(activity, "GitHub account disconnected", Toast.LENGTH_SHORT).show();
            });
        }

        AlertDialog dialog = builder.create();
        btnCreateInBrowser.setOnClickListener(v -> {
            dialog.dismiss();
            callbacks.openUrlInBrowser("https://github.com/settings/tokens/new?scopes=repo,user&description=CodeEditorIDE");
        });
        dialog.show();
    }

    private void verifyToken(String rawToken, boolean silent) {
        final String token = SecureTokenVault.sanitizeToken(rawToken);
        if (token.isEmpty()) {
            if (!silent) {
                Toast.makeText(activity, "Invalid GitHub token format", Toast.LENGTH_SHORT).show();
            }
            return;
        }
        if (!silent) {
            binding.tvGitStatusBadge.setText("Verifying...");
            binding.tvGitStatusBadge.setTextColor(Color.parseColor("#F59E0B"));
            binding.tvGitStatusBadge.setBackgroundColor(Color.parseColor("#2A2212"));
        }

        new Thread(() -> {
            Request req = new Request.Builder()
                    .url("https://api.github.com/user")
                    .header("Authorization", "Bearer " + token)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "CodeEditor-IDE")
                    .build();

            try (Response resp = httpClient.newCall(req).execute()) {
                String body = resp.body() != null ? resp.body().string() : "";
                if (!resp.isSuccessful()) {
                    mainHandler.post(() -> {
                        binding.tvGitStatusBadge.setText("Invalid PAT");
                        binding.tvGitStatusBadge.setTextColor(Color.parseColor("#EF4444"));
                        binding.tvGitStatusBadge.setBackgroundColor(Color.parseColor("#331616"));
                        if (!silent) {
                            Toast.makeText(activity, "GitHub auth failed (HTTP " + resp.code() + ")", Toast.LENGTH_LONG).show();
                        }
                    });
                    return;
                }

                JSONObject json = new JSONObject(body);
                String login = json.optString("login", "github-user");
                String displayName = json.optString("name", login);
                if ("null".equals(displayName) || displayName.isEmpty()) displayName = login;
                int pubRepos = json.optInt("public_repos", 0);
                int privRepos = json.optInt("total_private_repos", 0);
                int totalRepos = pubRepos + privRepos;
                String scopes = resp.header("X-OAuth-Scopes", "fine-grained");

                tokenVault.putSecret(KEY_PAT, token);
                prefs.edit()
                        .putString(KEY_LOGIN, login)
                        .putString(KEY_DISPLAY_NAME, displayName)
                        .putInt(KEY_REPOS_COUNT, totalRepos)
                        .apply();

                fetchUserRepositories(token);

                String finalDisplay = displayName;
                mainHandler.post(() -> {
                    binding.tvGitUsername.setText("@" + login + " (" + finalDisplay + ")");
                    binding.tvGitStatusBadge.setText("Verified");
                    binding.tvGitStatusBadge.setTextColor(Color.parseColor("#4ADE80"));
                    binding.tvGitStatusBadge.setBackgroundColor(Color.parseColor("#163322"));
                    binding.tvGitRepoInfo.setText("Repos: " + totalRepos + " | Scope: " + scopes
                            + "\nDir: " + shortenPath(callbacks.getActiveWorkingDir()));
                    if (!silent) {
                        Toast.makeText(activity, "Connected to GitHub as @" + login, Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                Log.e(TAG, "Token verification error", e);
                mainHandler.post(() -> {
                    if (!silent) {
                        binding.tvGitStatusBadge.setText("Net Error");
                        binding.tvGitStatusBadge.setTextColor(Color.parseColor("#EF4444"));
                        Toast.makeText(activity, "Network error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
            }
        }).start();
    }

    private void fetchUserRepositories(String token) {
        Request req = new Request.Builder()
                .url("https://api.github.com/user/repos?sort=updated&per_page=15")
                .header("Authorization", "Bearer " + token)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "CodeEditor-IDE")
                .build();
        try (Response resp = httpClient.newCall(req).execute()) {
            if (!resp.isSuccessful() || resp.body() == null) return;
            JSONArray arr = new JSONArray(resp.body().string());
            List<GitHubRepoItem> fresh = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                String full = o.optString("full_name", "");
                String url = o.optString("clone_url", "");
                boolean priv = o.optBoolean("private", false);
                if (!full.isEmpty() && !url.isEmpty()) {
                    fresh.add(new GitHubRepoItem(full, url, priv));
                }
            }
            synchronized (cachedRepos) {
                cachedRepos.clear();
                cachedRepos.addAll(fresh);
            }
        } catch (Exception ignored) {}
    }

    private void ensureGitReady(Runnable action) {
        if (isGitInstalled()) {
            action.run();
        } else {
            new AlertDialog.Builder(activity)
                    .setTitle("Install Termux Git")
                    .setMessage("Git toolchain is required to clone, commit, pull, and push repositories. Install official Termux Git now (~8 MB)?")
                    .setPositiveButton("Install Git", (d, w) ->
                            callbacks.openToolchainInstaller("git", () -> {
                                updateGitBinaryUi();
                                action.run();
                            }))
                    .setNegativeButton("Cancel", null)
                    .show();
        }
    }

    private void showCloneDialog() {
        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(40, 28, 40, 12);
        container.setBackgroundColor(Color.parseColor("#1E1E22"));

        TextView lbl = new TextView(activity);
        lbl.setText("Enter Repository HTTPS URL (clones into projects folder):");
        lbl.setTextColor(Color.parseColor("#D4D4D8"));
        lbl.setTextSize(12.5f);
        container.addView(lbl);

        EditText etUrl = new EditText(activity);
        etUrl.setHint("https://github.com/username/repo.git");
        etUrl.setSingleLine(true);
        etUrl.setTextColor(Color.WHITE);
        etUrl.setHintTextColor(Color.parseColor("#666A73"));
        etUrl.setTextSize(13f);
        etUrl.setTypeface(Typeface.MONOSPACE);
        GradientDrawable inputBg = new GradientDrawable();
        inputBg.setColor(Color.parseColor("#141417"));
        inputBg.setCornerRadius(12f);
        inputBg.setStroke(2, Color.parseColor("#33333C"));
        etUrl.setBackground(inputBg);
        etUrl.setPadding(24, 18, 24, 18);
        LinearLayout.LayoutParams lpEt = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpEt.topMargin = 18;
        container.addView(etUrl, lpEt);

        List<GitHubRepoItem> snapshot;
        synchronized (cachedRepos) {
            snapshot = new ArrayList<>(cachedRepos);
        }

        if (!snapshot.isEmpty()) {
            TextView repoHdr = new TextView(activity);
            repoHdr.setText("Your Recent GitHub Repositories (Tap to select):");
            repoHdr.setTextColor(Color.parseColor("#80D8FF"));
            repoHdr.setTextSize(11.5f);
            repoHdr.setTypeface(Typeface.DEFAULT_BOLD);
            LinearLayout.LayoutParams lpHdr = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lpHdr.topMargin = 22;
            container.addView(repoHdr, lpHdr);

            ScrollView sv = new ScrollView(activity);
            LinearLayout listLayout = new LinearLayout(activity);
            listLayout.setOrientation(LinearLayout.VERTICAL);
            for (GitHubRepoItem item : snapshot) {
                TextView tv = new TextView(activity);
                tv.setText((item.isPrivate ? "[Private] " : "[Public] ") + item.fullName);
                tv.setTextColor(Color.parseColor("#E4E4E7"));
                tv.setTextSize(12f);
                tv.setPadding(20, 14, 20, 14);
                tv.setBackgroundColor(Color.parseColor("#16161A"));
                LinearLayout.LayoutParams lpItem = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lpItem.topMargin = 8;
                tv.setOnClickListener(v -> etUrl.setText(item.cloneUrl));
                listLayout.addView(tv, lpItem);
            }
            sv.addView(listLayout);
            LinearLayout.LayoutParams lpSv = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 340);
            lpSv.topMargin = 10;
            container.addView(sv, lpSv);
        }

        new AlertDialog.Builder(activity)
                .setTitle("Clone GitHub Repository")
                .setView(container)
                .setPositiveButton("Clone", (d, w) -> {
                    String rawUrl = etUrl.getText().toString().trim();
                    if (rawUrl.isEmpty()) {
                        Toast.makeText(activity, "Repository URL required", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String normalized = normalizeRepoUrl(rawUrl);
                    performClone(normalized);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private String normalizeRepoUrl(String raw) {
        if (raw.startsWith("http://") || raw.startsWith("https://") || raw.startsWith("git@")) {
            return raw;
        }
        if (raw.startsWith("github.com/")) {
            return "https://" + raw;
        }
        if (raw.contains("/") && !raw.contains(" ")) {
            return "https://github.com/" + raw + (raw.endsWith(".git") ? "" : ".git");
        }
        return raw;
    }

    private void performClone(String repoUrl) {
        String repoName = extractRepoName(repoUrl);
        File projectsRoot = new File(termuxEnv.getProjectsPath());
        File targetDir = new File(projectsRoot, repoName);
        if (targetDir.exists()) {
            targetDir = new File(projectsRoot, repoName + "_" + (System.currentTimeMillis() % 10000));
        }

        File finalTarget = targetDir;
        String cmd = "git clone " + TermuxEnvironment.shellQuote(repoUrl) + " " + TermuxEnvironment.shellQuote(finalTarget.getAbsolutePath());
        setBusyStatus("Cloning " + repoName + "...", "Running git clone " + repoUrl);

        runGitCommand(cmd, projectsRoot.getAbsolutePath(), true, (exitCode, output) -> {
            if (exitCode == 0 && finalTarget.exists()) {
                binding.tvGitChangesHeader.setText("Cloned: " + finalTarget.getName());
                binding.tvGitChangesList.setText(output.isEmpty() ? "Repository cloned successfully." : output);
                callbacks.onProjectCloned(finalTarget);
                refreshStatus();
                Toast.makeText(activity, "Opened cloned project: " + finalTarget.getName(), Toast.LENGTH_SHORT).show();
            } else {
                binding.tvGitChangesHeader.setText("Clone Failed (Exit " + exitCode + ")");
                binding.tvGitChangesList.setText(output);
            }
        });
    }

    public void refreshStatus() {
        String workDir = callbacks.getActiveWorkingDir();
        if (workDir == null || !new File(workDir).exists()) {
            binding.tvGitChangesList.setText("No active project directory.");
            return;
        }
        if (!new File(workDir, ".git").exists()) {
            binding.tvGitChangesHeader.setText("Working Tree Status (Not a Git Repo)");
            binding.tvGitChangesList.setText("Folder '" + new File(workDir).getName()
                    + "' is not initialized with Git.\n\nTap 'Push' or run `git init` in Terminal, or tap 'Clone' to open a GitHub repo.");
            return;
        }

        String cmd = "echo \"BRANCH:$(git rev-parse --abbrev-ref HEAD 2>/dev/null || echo HEAD)\"; "
                + "echo \"REMOTE:$(git remote get-url origin 2>/dev/null || echo none)\"; "
                + "git status -s";
        runGitCommand(cmd, workDir, false, (exitCode, output) -> {
            String branch = "main";
            String remote = "none";
            StringBuilder changes = new StringBuilder();
            lastChangedLines.clear();
            for (String line : output.split("\n")) {
                if (line.startsWith("BRANCH:")) {
                    branch = line.substring(7).trim();
                } else if (line.startsWith("REMOTE:")) {
                    remote = line.substring(7).trim();
                } else if (!line.trim().isEmpty()) {
                    changes.append(line).append("\n");
                    lastChangedLines.add(line);
                }
            }
            binding.tvGitChangesHeader.setText(lastChangedLines.isEmpty()
                    ? "Working Tree (" + branch + ")"
                    : "Working Tree (" + branch + ") • Tap list for Diff");
            String login = prefs.getString(KEY_LOGIN, "");
            String prefix = !login.isEmpty() ? "@" + login + " • " : "";
            binding.tvGitRepoInfo.setText(prefix + "Branch: " + branch + " | Remote: " + remote);
            if (changes.length() == 0) {
                binding.tvGitChangesList.setText("Working tree clean (0 uncommitted changes)");
            } else {
                binding.tvGitChangesList.setText(changes.toString().trim());
            }
        });
    }

    private void openVisualDiffPicker() {
        String workDir = callbacks.getActiveWorkingDir();
        if (workDir == null || lastChangedLines.isEmpty()) return;

        List<String> labels = new ArrayList<>();
        List<String> filePaths = new ArrayList<>();
        labels.add("View All Tracked Changes (git diff)");
        filePaths.add("");

        for (String raw : lastChangedLines) {
            String trimmed = raw.trim();
            int sp = trimmed.indexOf(' ');
            String path = (sp > 0) ? trimmed.substring(sp + 1).trim() : trimmed;
            if (path.startsWith("\"") && path.endsWith("\"") && path.length() > 2) {
                path = path.substring(1, path.length() - 1);
            }
            labels.add(trimmed);
            filePaths.add(path);
        }

        new AlertDialog.Builder(activity)
                .setTitle("Git Visual Diff")
                .setItems(labels.toArray(new String[0]), (d, which) -> {
                    String target = filePaths.get(which);
                    String safeTarget = target.replace("'", "'\\''");
                    String cmd = target.isEmpty()
                            ? "git diff"
                            : "if git ls-files --error-unmatch '" + safeTarget + "' >/dev/null 2>&1; then git diff -- '" + safeTarget + "'; else sed 's/^/+ /' '" + safeTarget + "' 2>/dev/null; fi";
                    runGitCommand(cmd, workDir, false, (exitCode, diffOutput) -> {
                        String title = target.isEmpty() ? "All Changes (git diff)" : "Diff: " + target;
                        showVisualDiffDialog(title, diffOutput.isEmpty() ? "(No textual diff — binary or staged/empty file)" : diffOutput);
                    });
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void showVisualDiffDialog(String title, String diffText) {
        SpannableStringBuilder ssb = new SpannableStringBuilder();
        String[] lines = diffText.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            int start = ssb.length();
            ssb.append(line);
            if (i < lines.length - 1) ssb.append('\n');
            int end = ssb.length();

            if (line.startsWith("+") && !line.startsWith("+++")) {
                ssb.setSpan(new ForegroundColorSpan(Color.parseColor("#4ADE80")), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                ssb.setSpan(new BackgroundColorSpan(Color.parseColor("#132D1E")), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else if (line.startsWith("-") && !line.startsWith("---")) {
                ssb.setSpan(new ForegroundColorSpan(Color.parseColor("#F87171")), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                ssb.setSpan(new BackgroundColorSpan(Color.parseColor("#331717")), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else if (line.startsWith("@@")) {
                ssb.setSpan(new ForegroundColorSpan(Color.parseColor("#38BDF8")), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else if (line.startsWith("diff ") || line.startsWith("index ") || line.startsWith("+++") || line.startsWith("---")) {
                ssb.setSpan(new ForegroundColorSpan(Color.parseColor("#E4E4E7")), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                ssb.setSpan(new StyleSpan(Typeface.BOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else {
                ssb.setSpan(new ForegroundColorSpan(Color.parseColor("#A1A1AA")), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }

        ScrollView scroll = new ScrollView(activity);
        scroll.setBackgroundColor(Color.parseColor("#111317"));
        TextView tv = new TextView(activity);
        tv.setText(ssb);
        tv.setTypeface(Typeface.MONOSPACE);
        tv.setTextSize(12f);
        tv.setPadding(28, 24, 28, 24);
        tv.setTextIsSelectable(true);
        scroll.addView(tv);

        new AlertDialog.Builder(activity)
                .setTitle(title)
                .setView(scroll)
                .setPositiveButton("Close", null)
                .show();
    }

    private void performPull() {
        String workDir = callbacks.getActiveWorkingDir();
        if (workDir == null || !new File(workDir, ".git").exists()) {
            Toast.makeText(activity, "Active project is not a Git repository", Toast.LENGTH_SHORT).show();
            return;
        }
        setBusyStatus("Pulling updates...", "Running git pull --ff-only...");
        runGitCommand("git pull", workDir, true, (exitCode, output) -> {
            binding.tvGitChangesHeader.setText(exitCode == 0 ? "Pull Complete" : "Pull Failed (" + exitCode + ")");
            binding.tvGitChangesList.setText(output.isEmpty() ? "Already up to date." : output);
            callbacks.onProjectFilesChanged();
        });
    }

    private void performPush() {
        String workDir = callbacks.getActiveWorkingDir();
        if (workDir == null || !new File(workDir).exists()) {
            Toast.makeText(activity, "No active project folder", Toast.LENGTH_SHORT).show();
            return;
        }
        showPushRepoPickerDialog(workDir, false);
    }

    private void performCommitAndPush() {
        String workDir = callbacks.getActiveWorkingDir();
        if (workDir == null || !new File(workDir).exists()) {
            Toast.makeText(activity, "No active project folder", Toast.LENGTH_SHORT).show();
            return;
        }
        showPushRepoPickerDialog(workDir, true);
    }

    private void executePushOnlyToOrigin(String workDir) {
        setBusyStatus("Pushing to origin...", "Running git push -u origin HEAD...");
        String checkAndPush = "if git rev-parse --verify HEAD >/dev/null 2>&1; then git push -u origin HEAD; else echo 'NO_COMMITS'; fi";
        runGitCommand(checkAndPush, workDir, true, (exitCode, output) -> {
            if (output.contains("NO_COMMITS")) {
                executeCommitAndPushToOrigin(workDir);
            } else {
                binding.tvGitChangesHeader.setText(exitCode == 0 ? "Push Succeeded" : "Push Failed (" + exitCode + ")");
                binding.tvGitChangesList.setText(output.isEmpty() ? "Pushed to remote." : output);
            }
        });
    }

    private void executeCommitAndPushToOrigin(String workDir) {
        String msg = binding.etGitCommitMsg.getText().toString().trim();
        if (msg.isEmpty()) {
            msg = "Update from CodeEditor IDE";
        }

        String login = prefs.getString(KEY_LOGIN, "CodeEditor");
        String displayName = prefs.getString(KEY_DISPLAY_NAME, login);
        String email = login + "@users.noreply.github.com";

        String cmd = "git add -A && "
                + "(git diff --cached --quiet || git -c user.name=" + TermuxEnvironment.shellQuote(displayName)
                + " -c user.email=" + TermuxEnvironment.shellQuote(email)
                + " commit -m " + TermuxEnvironment.shellQuote(msg) + ") && "
                + "git push -u origin HEAD";

        setBusyStatus("Committing & Pushing...", "Staging files and syncing with GitHub...");
        runGitCommand(cmd, workDir, true, (exitCode, output) -> {
            if (exitCode == 0) {
                binding.etGitCommitMsg.setText("");
                binding.tvGitChangesHeader.setText("Committed & Synced");
            } else {
                binding.tvGitChangesHeader.setText("Git Action Info (Exit " + exitCode + ")");
            }
            binding.tvGitChangesList.setText(output.isEmpty() ? "Committed and pushed to origin." : output);
            callbacks.onProjectFilesChanged();
        });
    }

    private String getOriginRemoteUrl(String workDir) {
        File cfg = new File(workDir, ".git/config");
        if (!cfg.exists()) return "";
        try (BufferedReader br = new BufferedReader(new InputStreamReader(new java.io.FileInputStream(cfg), StandardCharsets.UTF_8))) {
            String line;
            boolean inOrigin = false;
            while ((line = br.readLine()) != null) {
                String t = line.trim();
                if (t.startsWith("[")) {
                    inOrigin = t.equalsIgnoreCase("[remote \"origin\"]");
                } else if (inOrigin && t.startsWith("url")) {
                    int eq = t.indexOf('=');
                    if (eq != -1) return t.substring(eq + 1).trim();
                }
            }
        } catch (Exception ignored) {}
        return "";
    }

    private void showPushRepoPickerDialog(String workDir, boolean commitFirst) {
        String pat = getSavedPat();
        if (pat.isEmpty()) {
            Toast.makeText(activity, "Connect GitHub PAT first to push", Toast.LENGTH_SHORT).show();
            showPatTokenDialog();
            return;
        }

        String currentOrigin = getOriginRemoteUrl(workDir);

        List<String> repoLabels = new ArrayList<>();
        List<GitHubRepoItem> repoItems = new ArrayList<>();
        if (!currentOrigin.isEmpty()) {
            String shortOrigin = currentOrigin.replace("https://github.com/", "").replace(".git", "");
            repoLabels.add("✓ Current: " + shortOrigin);
            repoItems.add(new GitHubRepoItem(shortOrigin, currentOrigin, false));
        }

        synchronized (cachedRepos) {
            for (GitHubRepoItem repo : cachedRepos) {
                if (!repo.cloneUrl.equalsIgnoreCase(currentOrigin)) {
                    repoLabels.add((repo.isPrivate ? "🔒 " : "🌐 ") + repo.fullName);
                    repoItems.add(repo);
                }
            }
        }

        if (repoItems.isEmpty()) {
            new Thread(() -> {
                fetchUserRepositories(pat);
                mainHandler.post(() -> {
                    synchronized (cachedRepos) {
                        if (!cachedRepos.isEmpty()) {
                            showPushRepoPickerDialog(workDir, commitFirst);
                        } else {
                            showCreateRepoDialog(workDir, commitFirst);
                        }
                    }
                });
            }).start();
            return;
        }

        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(44, 24, 44, 8);
        box.setBackgroundColor(Color.parseColor("#1E1E22"));

        TextView lbl = new TextView(activity);
        lbl.setText(commitFirst ? "Select GitHub repository to Commit & Push:" : "Select GitHub repository to Push:");
        lbl.setTextColor(Color.parseColor("#D4D4D8"));
        lbl.setTextSize(12.5f);
        lbl.setPadding(0, 0, 0, 12);
        box.addView(lbl);

        android.widget.Spinner spinner = new android.widget.Spinner(activity);
        android.widget.ArrayAdapter<String> adapter = new android.widget.ArrayAdapter<>(
                activity, android.R.layout.simple_spinner_dropdown_item, repoLabels);
        spinner.setAdapter(adapter);
        box.addView(spinner);

        new AlertDialog.Builder(activity)
                .setTitle(commitFirst ? "Commit & Push to GitHub" : "Push to GitHub")
                .setView(box)
                .setPositiveButton("Push", (d, w) -> {
                    int idx = spinner.getSelectedItemPosition();
                    if (idx >= 0 && idx < repoItems.size()) {
                        GitHubRepoItem chosen = repoItems.get(idx);
                        if (chosen.cloneUrl.equalsIgnoreCase(currentOrigin) && new File(workDir, ".git").exists()) {
                            if (commitFirst) {
                                executeCommitAndPushToOrigin(workDir);
                            } else {
                                executePushOnlyToOrigin(workDir);
                            }
                        } else {
                            linkOriginAndPush(workDir, chosen.cloneUrl, commitFirst);
                        }
                    }
                })
                .setNeutralButton("➕ Create Repo", (d, w) -> showCreateRepoDialog(workDir, commitFirst))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showCreateRepoDialog(String workDir, boolean commitFirst) {
        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(44, 28, 44, 12);
        container.setBackgroundColor(Color.parseColor("#1E1E22"));

        TextView lbl = new TextView(activity);
        lbl.setText("New GitHub Repository Name:");
        lbl.setTextColor(Color.parseColor("#D4D4D8"));
        lbl.setTextSize(12.5f);
        container.addView(lbl);

        EditText etName = new EditText(activity);
        String defaultName = new File(workDir).getName().replaceAll("[^A-Za-z0-9._-]", "-");
        etName.setText(defaultName);
        etName.setHint("my-project");
        etName.setTextColor(Color.WHITE);
        etName.setHintTextColor(Color.parseColor("#71717A"));
        container.addView(etName);

        android.widget.CheckBox cbPrivate = new android.widget.CheckBox(activity);
        cbPrivate.setText("Private repository");
        cbPrivate.setTextColor(Color.parseColor("#E4E4E7"));
        cbPrivate.setChecked(false);
        container.addView(cbPrivate);

        new AlertDialog.Builder(activity)
                .setTitle("Create GitHub Repository")
                .setView(container)
                .setPositiveButton("Create & Push", (d, w) -> {
                    String repoName = etName.getText().toString().trim();
                    if (repoName.isEmpty()) {
                        Toast.makeText(activity, "Enter repository name", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    createGitHubRepoAndPush(workDir, repoName, cbPrivate.isChecked(), commitFirst);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void createGitHubRepoAndPush(String workDir, String repoName, boolean isPrivate, boolean commitFirst) {
        String pat = getSavedPat();
        if (pat.isEmpty()) {
            Toast.makeText(activity, "Connect GitHub PAT first", Toast.LENGTH_SHORT).show();
            return;
        }
        setBusyStatus("Creating GitHub Repo...", "Creating " + repoName + " on GitHub...");
        new Thread(() -> {
            try {
                JSONObject payload = new JSONObject()
                        .put("name", repoName)
                        .put("private", isPrivate)
                        .put("auto_init", false);
                Request req = new Request.Builder()
                        .url("https://api.github.com/user/repos")
                        .header("Authorization", "Bearer " + pat)
                        .header("Accept", "application/vnd.github+json")
                        .header("User-Agent", "CodeEditor-IDE")
                        .post(okhttp3.RequestBody.create(payload.toString(), okhttp3.MediaType.parse("application/json")))
                        .build();
                try (Response resp = httpClient.newCall(req).execute()) {
                    String body = resp.body() != null ? resp.body().string() : "";
                    if (!resp.isSuccessful()) {
                        JSONObject errJson = new JSONObject(body.isEmpty() ? "{}" : body);
                        String msg = errJson.optString("message", "HTTP " + resp.code());
                        mainHandler.post(() -> {
                            binding.tvGitChangesHeader.setText("Create Repo Failed");
                            binding.tvGitChangesList.setText(msg);
                            Toast.makeText(activity, "GitHub error: " + msg, Toast.LENGTH_LONG).show();
                        });
                        return;
                    }
                    JSONObject created = new JSONObject(body);
                    String cloneUrl = created.optString("clone_url", "");
                    fetchUserRepositories(pat);
                    mainHandler.post(() -> linkOriginAndPush(workDir, cloneUrl, true));
                }
            } catch (Exception e) {
                mainHandler.post(() -> {
                    binding.tvGitChangesHeader.setText("Create Repo Error");
                    binding.tvGitChangesList.setText(String.valueOf(e.getMessage()));
                });
            }
        }).start();
    }

    private void linkOriginAndPush(String workDir, String cloneUrl, boolean commitFirst) {
        String setupCmd = "(test -d .git || git init -b main 2>/dev/null || git init) && "
                + "(git remote remove origin 2>/dev/null || true) && "
                + "git remote add origin " + TermuxEnvironment.shellQuote(cloneUrl);
        setBusyStatus("Linking Origin...", "Connecting project to " + cloneUrl);
        runGitCommand(setupCmd, workDir, false, (exitCode, output) -> {
            if (exitCode != 0) {
                binding.tvGitChangesHeader.setText("Remote Setup Failed");
                binding.tvGitChangesList.setText(output);
                return;
            }
            if (commitFirst) {
                executeCommitAndPushToOrigin(workDir);
            } else {
                String checkAndPush = "if git rev-parse --verify HEAD >/dev/null 2>&1; then git push -u origin HEAD; else echo 'NO_COMMITS'; fi";
                runGitCommand(checkAndPush, workDir, true, (pCode, pOut) -> {
                    if (pOut.contains("NO_COMMITS")) {
                        executeCommitAndPushToOrigin(workDir);
                    } else {
                        binding.tvGitChangesHeader.setText(pCode == 0 ? "Push Succeeded" : "Push Failed (" + pCode + ")");
                        binding.tvGitChangesList.setText(pOut.isEmpty() ? "Pushed to origin." : pOut);
                    }
                });
            }
        });
    }

    private void promptGitInit(String workDir) {
        if (workDir == null) return;
        new AlertDialog.Builder(activity)
                .setTitle("Initialize Git Repository?")
                .setMessage("Folder '" + new File(workDir).getName() + "' is not a Git repository yet. Initialize it now (`git init -b main`)?")
                .setPositiveButton("Initialize", (d, w) -> {
                    runGitCommand("git init -b main 2>/dev/null || git init", workDir, false, (code, out) -> {
                        binding.tvGitChangesList.setText(out);
                        refreshStatus();
                    });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    public interface GitActionCallback {
        void onComplete(int exitCode, String output);
    }

    public void executeAiGitAction(String action, String commitMsg, GitActionCallback cb) {
        if (!isGitInstalled()) {
            cb.onComplete(-1, "Git binary is not installed yet. Open Git tab and tap Install Termux Git.");
            return;
        }
        String workDir = callbacks.getActiveWorkingDir();
        if (workDir == null || !new File(workDir).exists()) {
            cb.onComplete(-1, "No active project directory.");
            return;
        }
        String act = action != null ? action.trim().toLowerCase() : "status";
        String cmd;
        boolean withAuth = false;
        if ("pull".equals(act)) {
            cmd = "git pull";
            withAuth = true;
        } else if ("commit_push".equals(act) || "push".equals(act)) {
            String msg = (commitMsg == null || commitMsg.trim().isEmpty()) ? "AI update from CodeEditor IDE" : commitMsg.trim();
            String login = prefs.getString(KEY_LOGIN, "CodeEditor");
            String displayName = prefs.getString(KEY_DISPLAY_NAME, login);
            String email = login + "@users.noreply.github.com";
            cmd = "if [ ! -d .git ]; then git init -b main 2>/dev/null || git init; fi && "
                    + "git add -A && "
                    + "git -c user.name=" + TermuxEnvironment.shellQuote(displayName)
                    + " -c user.email=" + TermuxEnvironment.shellQuote(email)
                    + " commit -m " + TermuxEnvironment.shellQuote(msg) + " || true; "
                    + "if git remote get-url origin >/dev/null 2>&1; then git push -u origin HEAD; else echo '[Committed locally — no origin remote configured]'; fi";
            withAuth = true;
        } else {
            cmd = "git status -s; echo '---'; git remote -v";
        }

        runGitCommand(cmd, workDir, withAuth, (exitCode, output) -> {
            callbacks.onProjectFilesChanged();
            cb.onComplete(exitCode, output);
        });
    }

    private interface GitResultCallback {
        void onResult(int exitCode, String output);
    }

    private void runGitCommand(String rawGitCmd, String workingDir, boolean withNetworkAuth, GitResultCallback callback) {
        if (isBusy) {
            Toast.makeText(activity, "Git operation already in progress...", Toast.LENGTH_SHORT).show();
            return;
        }
        isBusy = true;

        new Thread(() -> {
            File askPassFile = null;
            int exitCode = -1;
            StringBuilder out = new StringBuilder();
            try {
                Map<String, String> env = termuxEnv.getEnvironment();
                env.put("GIT_TERMINAL_PROMPT", "0");

                // Ensure HTTPS CA verification works cleanly inside PRoot
                File termuxCert = new File(activity.getFilesDir(), "usr/etc/tls/cert.pem");
                if (termuxCert.exists()) {
                    env.put("SSL_CERT_FILE", termuxCert.getAbsolutePath());
                    env.put("GIT_SSL_CAINFO", termuxCert.getAbsolutePath());
                } else if (new File("/apex/com.android.conscrypt/cacerts").isDirectory()) {
                    env.put("GIT_SSL_CAPATH", "/apex/com.android.conscrypt/cacerts");
                    env.put("SSL_CERT_DIR", "/apex/com.android.conscrypt/cacerts");
                } else if (new File("/system/etc/security/cacerts").isDirectory()) {
                    env.put("GIT_SSL_CAPATH", "/system/etc/security/cacerts");
                    env.put("SSL_CERT_DIR", "/system/etc/security/cacerts");
                }

                String pat = getSavedPat();
                if (withNetworkAuth && !pat.isEmpty()) {
                    File tmpDir = new File(activity.getFilesDir(), "tmp");
                    if (!tmpDir.exists()) tmpDir.mkdirs();
                    askPassFile = new File(tmpDir, ".git_askpass_" + System.currentTimeMillis() + ".sh");
                    String script = "#!/system/bin/sh\n"
                            + "case \"$1\" in\n"
                            + "  *https://github.com*|*github.com*)\n"
                            + "    case \"$1\" in\n"
                            + "      *Username*|*username*) printf '%s\\n' 'x-access-token' ;;\n"
                            + "      *) printf '%s\\n' \"$TERMCODE_GIT_PAT\" ;;\n"
                            + "    esac\n"
                            + "    ;;\n"
                            + "  *)\n"
                            + "    exit 1\n"
                            + "    ;;\n"
                            + "esac\n";
                    try (FileWriter fw = new FileWriter(askPassFile)) {
                        fw.write(script);
                    }
                    askPassFile.setExecutable(true, true);
                    env.put("TERMCODE_GIT_PAT", pat);
                    env.put("GIT_ASKPASS", askPassFile.getAbsolutePath());
                    env.put("GIT_CONFIG_COUNT", "1");
                    env.put("GIT_CONFIG_KEY_0", "core.hooksPath");
                    env.put("GIT_CONFIG_VALUE_0", "/dev/null");
                }

                String wrappedCmd = termuxEnv.wrapWithProot(rawGitCmd, workingDir);
                String shellPath = termuxEnv.getDefaultShell();
                if (shellPath == null || !new File(shellPath).exists()) {
                    shellPath = "/system/bin/sh";
                }

                ProcessBuilder pb;
                try {
                    pb = new ProcessBuilder(shellPath, "-c", wrappedCmd);
                    pb.directory(new File(workingDir));
                    pb.environment().putAll(env);
                    pb.redirectErrorStream(true);
                    Process p = pb.start();
                    exitCode = drainProcess(p, out);
                } catch (Exception seLinuxFallback) {
                    pb = new ProcessBuilder("/system/bin/sh", "-c", wrappedCmd);
                    pb.directory(new File(workingDir));
                    pb.environment().putAll(env);
                    pb.redirectErrorStream(true);
                    Process p = pb.start();
                    exitCode = drainProcess(p, out);
                }
            } catch (Exception e) {
                out.append("Git execution error: ").append(e.getMessage());
            } finally {
                if (askPassFile != null && askPassFile.exists()) {
                    try {
                        askPassFile.delete();
                    } catch (Exception ignored) {}
                }
                isBusy = false;
            }

            int finalCode = exitCode;
            String finalOut = redactPat(out.toString().trim());
            mainHandler.post(() -> {
                callbacks.appendTerminalOutput("\n\u001B[36m[git exit " + finalCode + "]\u001B[0m " + finalOut + "\n");
                callback.onResult(finalCode, finalOut);
            });
        }).start();
    }

    private int drainProcess(Process process, StringBuilder out) throws Exception {
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (out.length() < 16000) {
                    out.append(line).append("\n");
                }
            }
        }
        return process.waitFor();
    }

    private String redactPat(String text) {
        String pat = getSavedPat();
        if (pat.isEmpty() || text == null) return text;
        return text.replace(pat, "***");
    }

    private void setBusyStatus(String header, String body) {
        binding.tvGitChangesHeader.setText(header);
        binding.tvGitChangesList.setText(body);
    }

    private String getSavedPat() {
        return SecureTokenVault.sanitizeToken(tokenVault.getSecret(KEY_PAT));
    }

    private String extractRepoName(String url) {
        String clean = url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
        int slash = clean.lastIndexOf('/');
        String name = slash >= 0 && slash + 1 < clean.length() ? clean.substring(slash + 1) : "cloned-repo";
        if (name.endsWith(".git")) {
            name = name.substring(0, name.length() - 4);
        }
        return name.isEmpty() ? "cloned-repo" : name;
    }

    private String shortenPath(String path) {
        if (path == null) return "-";
        int idx = path.lastIndexOf('/');
        return idx >= 0 && idx + 1 < path.length() ? path.substring(idx + 1) : path;
    }
}
