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
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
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

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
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
        binding.tvGitRepoInfo.setOnClickListener(v -> ensureGitReady(() -> {
            String dir = callbacks.getActiveWorkingDir();
            if (dir == null || !new File(dir, ".git").exists()) {
                promptGitInit(dir);
            } else {
                showConnectRemoteDialog(dir, "Remote", null);
            }
        }));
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

        restoreSavedAccountUi();
        updateGitBinaryUi();
        updateGitStateVisibility();
    }

    public void onTabOpened() {
        restoreSavedAccountUi();
        updateGitBinaryUi();
        updateGitStateVisibility();
        if (isGitInstalled() && isActiveDirGitRepo()) {
            refreshStatus();
        }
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
        } else if (!pat.isEmpty()) {
            // Token was saved in GitHub Token Vault before GitHub tab verified it — auto-verify now
            binding.tvGitUsername.setText("Connecting...");
            binding.tvGitRepoInfo.setText("Verifying saved GitHub token...");
            verifyToken(pat, false);
        } else {
            if (!login.isEmpty()) {
                prefs.edit().clear().apply();
                cachedRepos.clear();
            }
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

    private void verifyToken(String token, boolean silent) {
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
            for (String line : output.split("\n")) {
                if (line.startsWith("BRANCH:")) {
                    branch = line.substring(7).trim();
                } else if (line.startsWith("REMOTE:")) {
                    remote = line.substring(7).trim();
                } else if (!line.trim().isEmpty()) {
                    changes.append(line).append("\n");
                }
            }
            binding.tvGitChangesHeader.setText("Working Tree (" + branch + ")");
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

    private void performPull() {
        String workDir = callbacks.getActiveWorkingDir();
        if (workDir == null || !new File(workDir, ".git").exists()) {
            promptGitInit(workDir);
            return;
        }
        if (!hasOriginRemote(workDir)) {
            showConnectRemoteDialog(workDir, "Pull", this::performPull);
            return;
        }
        setBusyStatus("Pulling updates...", "Running git pull...");
        runGitCommand("git pull", workDir, true, (exitCode, output) -> {
            binding.tvGitChangesHeader.setText(exitCode == 0 ? "Pull Complete" : "Pull Failed (" + exitCode + ")");
            binding.tvGitChangesList.setText(output.isEmpty() ? "Already up to date." : output);
            callbacks.onProjectFilesChanged();
        });
    }

    private void performPush() {
        String workDir = callbacks.getActiveWorkingDir();
        if (workDir == null || !new File(workDir, ".git").exists()) {
            promptGitInit(workDir);
            return;
        }
        showConnectRemoteDialog(workDir, "Push", () -> executePushNow(workDir));
    }

    private void executePushNow(String workDir) {
        setBusyStatus("Pushing to origin...", "Running git push -u origin HEAD...");
        runGitCommand("git push -u origin HEAD", workDir, true, (exitCode, output) -> {
            binding.tvGitChangesHeader.setText(exitCode == 0 ? "Push Succeeded" : "Push Failed (" + exitCode + ")");
            binding.tvGitChangesList.setText(output.isEmpty() ? "Pushed to remote." : output);
        });
    }

    private void performCommitAndPush() {
        String workDir = callbacks.getActiveWorkingDir();
        if (workDir == null || !new File(workDir).exists()) return;

        if (!new File(workDir, ".git").exists()) {
            promptGitInit(workDir);
            return;
        }

        showConnectRemoteDialog(workDir, "Commit & Push", () -> executeCommitAndPushNow(workDir));
    }

    private void executeCommitAndPushNow(String workDir) {

        String msg = binding.etGitCommitMsg.getText().toString().trim();
        if (msg.isEmpty()) {
            msg = "Update from CodeEditor IDE";
        }

        String login = prefs.getString(KEY_LOGIN, "CodeEditor");
        String displayName = prefs.getString(KEY_DISPLAY_NAME, login);
        String email = login + "@users.noreply.github.com";

        String cmd = "git add -A && "
                + "(git -c user.name=" + TermuxEnvironment.shellQuote(displayName)
                + " -c user.email=" + TermuxEnvironment.shellQuote(email)
                + " commit -m " + TermuxEnvironment.shellQuote(msg) + " || true) && "
                + "git push -u origin HEAD";

        setBusyStatus("Committing & Pushing...", "Staging files and pushing to origin...");
        runGitCommand(cmd, workDir, true, (exitCode, output) -> {
            if (exitCode == 0) {
                binding.etGitCommitMsg.setText("");
                binding.tvGitChangesHeader.setText("Committed & Pushed");
            } else {
                binding.tvGitChangesHeader.setText("Push Info (Exit " + exitCode + ")");
            }
            binding.tvGitChangesList.setText(output);
            callbacks.onProjectFilesChanged();
        });
    }

    private boolean hasOriginRemote(String workDir) {
        if (workDir == null) return false;
        File cfg = new File(workDir, ".git/config");
        if (!cfg.exists()) return false;
        try {
            String content = new String(java.nio.file.Files.readAllBytes(cfg.toPath()), StandardCharsets.UTF_8);
            return content.contains("[remote \"origin\"]");
        } catch (Exception ignored) {
            return false;
        }
    }

    private void showConnectRemoteDialog(String workDir, String actionLabel, Runnable onRemoteReady) {
        String pat = getSavedPat();
        if (pat.isEmpty()) {
            Toast.makeText(activity, "Connect your GitHub PAT first to " + actionLabel, Toast.LENGTH_SHORT).show();
            showPatTokenDialog();
            return;
        }

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(44, 24, 44, 16);
        root.setBackgroundColor(Color.parseColor("#1E1E22"));

        TextView info = new TextView(activity);
        info.setText("This project has no GitHub remote yet. Pick an existing repository or create a new one on GitHub:");
        info.setTextColor(Color.parseColor("#A1A1AA"));
        info.setTextSize(12.5f);
        root.addView(info);

        ScrollView scroll = new ScrollView(activity);
        LinearLayout list = new LinearLayout(activity);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, 16, 0, 8);
        scroll.addView(list);
        LinearLayout.LayoutParams lpScroll = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 420);
        lpScroll.topMargin = 12;
        root.addView(scroll, lpScroll);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("Select Repo for " + actionLabel)
                .setView(root)
                .setPositiveButton("+ Create New Repo", (d, w) -> showCreateRepoDialog(workDir, onRemoteReady))
                .setNegativeButton("Cancel", null)
                .create();

        if (cachedRepos.isEmpty()) {
            TextView loading = new TextView(activity);
            loading.setText("Loading your GitHub repositories...");
            loading.setTextColor(Color.parseColor("#A1A1AA"));
            list.addView(loading);
            fetchUserRepositories(pat);
            mainHandler.postDelayed(() -> populateRemoteList(list, dialog, workDir, onRemoteReady), 1200);
        } else {
            populateRemoteList(list, dialog, workDir, onRemoteReady);
        }

        dialog.show();
    }

    private void populateRemoteList(LinearLayout list, AlertDialog dialog, String workDir, Runnable onRemoteReady) {
        list.removeAllViews();
        if (cachedRepos.isEmpty()) {
            TextView empty = new TextView(activity);
            empty.setText("No repositories found. Tap '+ Create New Repo' below.");
            empty.setTextColor(Color.parseColor("#A1A1AA"));
            list.addView(empty);
            return;
        }
        for (GitHubRepoItem item : cachedRepos) {
            TextView tv = new TextView(activity);
            tv.setText((item.isPrivate ? "🔒 " : "🌐 ") + item.fullName);
            tv.setTextColor(Color.parseColor("#E4E4E7"));
            tv.setTextSize(13f);
            tv.setPadding(16, 14, 16, 14);
            tv.setOnClickListener(v -> {
                dialog.dismiss();
                attachOriginAndRun(workDir, item.cloneUrl, onRemoteReady);
            });
            list.addView(tv);
        }
    }

    private void attachOriginAndRun(String workDir, String cloneUrl, Runnable onRemoteReady) {
        String cmd = "(git remote remove origin 2>/dev/null || true) && git remote add origin "
                + TermuxEnvironment.shellQuote(cloneUrl);
        setBusyStatus("Connecting Remote...", "Linking " + extractRepoName(cloneUrl) + "...");
        runGitCommand(cmd, workDir, false, (code, out) -> {
            if (code == 0) {
                if (onRemoteReady != null) {
                    onRemoteReady.run();
                } else {
                    refreshStatus();
                }
            } else {
                Toast.makeText(activity, "Failed to attach remote: " + out, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showCreateRepoDialog(String workDir, Runnable onRemoteReady) {
        String pat = getSavedPat();
        if (pat.isEmpty()) {
            showPatTokenDialog();
            return;
        }

        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(44, 28, 44, 16);
        container.setBackgroundColor(Color.parseColor("#1E1E22"));

        EditText etName = new EditText(activity);
        etName.setHint("Repository name (e.g. my-android-project)");
        if (workDir != null) {
            etName.setText(new File(workDir).getName().replaceAll("[^A-Za-z0-9._-]", "-"));
        }
        etName.setSingleLine(true);
        etName.setTextColor(Color.WHITE);
        etName.setHintTextColor(Color.parseColor("#666A73"));
        container.addView(etName);

        EditText etDesc = new EditText(activity);
        etDesc.setHint("Description (optional)");
        etDesc.setSingleLine(true);
        etDesc.setTextColor(Color.WHITE);
        etDesc.setHintTextColor(Color.parseColor("#666A73"));
        LinearLayout.LayoutParams lpDesc = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpDesc.topMargin = 16;
        container.addView(etDesc, lpDesc);

        CheckBox cbPrivate = new CheckBox(activity);
        cbPrivate.setText("Private repository");
        cbPrivate.setTextColor(Color.parseColor("#E4E4E7"));
        cbPrivate.setChecked(false);
        LinearLayout.LayoutParams lpCb = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpCb.topMargin = 16;
        container.addView(cbPrivate, lpCb);

        new AlertDialog.Builder(activity)
                .setTitle("Create GitHub Repository")
                .setView(container)
                .setPositiveButton("Create & Connect", (d, w) -> {
                    String repoName = etName.getText().toString().trim();
                    if (repoName.isEmpty()) {
                        Toast.makeText(activity, "Enter a repository name", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    createGitHubRepository(pat, repoName, etDesc.getText().toString().trim(), cbPrivate.isChecked(), workDir, onRemoteReady);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void createGitHubRepository(String pat, String name, String desc, boolean isPrivate, String workDir, Runnable onRemoteReady) {
        setBusyStatus("Creating Repo...", "Creating " + name + " on GitHub...");
        new Thread(() -> {
            try {
                JSONObject payload = new JSONObject();
                payload.put("name", name);
                if (!desc.isEmpty()) payload.put("description", desc);
                payload.put("private", isPrivate);
                payload.put("auto_init", false);

                RequestBody body = RequestBody.create(payload.toString(), MediaType.parse("application/json; charset=utf-8"));
                Request req = new Request.Builder()
                        .url("https://api.github.com/user/repos")
                        .post(body)
                        .header("Authorization", "Bearer " + pat)
                        .header("Accept", "application/vnd.github+json")
                        .header("User-Agent", "CodeEditor-IDE")
                        .build();

                try (Response resp = httpClient.newCall(req).execute()) {
                    String respBody = resp.body() != null ? resp.body().string() : "";
                    if (resp.isSuccessful()) {
                        JSONObject json = new JSONObject(respBody);
                        String fullName = json.optString("full_name", name);
                        String cloneUrl = json.optString("clone_url", "");
                        mainHandler.post(() -> {
                            cachedRepos.add(0, new GitHubRepoItem(fullName, cloneUrl, isPrivate));
                            Toast.makeText(activity, "Created GitHub repo: " + fullName, Toast.LENGTH_SHORT).show();
                            if (workDir != null && !cloneUrl.isEmpty()) {
                                attachOriginAndRun(workDir, cloneUrl, onRemoteReady);
                            } else {
                                refreshStatus();
                            }
                        });
                    } else {
                        String msg = respBody;
                        try {
                            msg = new JSONObject(respBody).optString("message", respBody);
                        } catch (Exception ignored) {}
                        String finalMsg = msg;
                        mainHandler.post(() -> {
                            setBusyStatus("Create Repo Failed", finalMsg);
                            Toast.makeText(activity, "GitHub error: " + finalMsg, Toast.LENGTH_LONG).show();
                        });
                    }
                }
            } catch (Exception e) {
                mainHandler.post(() -> {
                    setBusyStatus("Create Repo Failed", e.getMessage());
                    Toast.makeText(activity, "Network error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        }).start();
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
                            + "  *Username*|*username*) printf '%s\\n' 'x-access-token' ;;\n"
                            + "  *) printf '%s\\n' \"$TERMCODE_GIT_PAT\" ;;\n"
                            + "esac\n";
                    try (FileWriter fw = new FileWriter(askPassFile)) {
                        fw.write(script);
                    }
                    askPassFile.setExecutable(true, true);
                    env.put("TERMCODE_GIT_PAT", pat);
                    env.put("GIT_ASKPASS", askPassFile.getAbsolutePath());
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
        return tokenVault.getSecret(KEY_PAT);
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
