package com.rajkumar.codereditor.util;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.util.Log;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.rajkumar.codereditor.BuildConfig;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AppUpdateManager {

    private static final String TAG = "AppUpdateManager";
    public static final String WEBSITE_URL = "https://termcode-ide-website.pages.dev/";
    public static final String VERSION_API_URL = WEBSITE_URL + "version.json";
    public static final String DEFAULT_STORE_URL = "https://www.phonepeappstore.com/apps/education/code-editor/app.code.editor/?page=details&id=app.code.editor";
    private static final int CONNECTION_TIMEOUT_MS = 10_000;
    private static final int READ_TIMEOUT_MS = 15_000;
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final java.util.regex.Pattern INDUS_VERSION_PATTERN =
            java.util.regex.Pattern.compile("versionLabel(?:\\\"|&quot;):\\[0,(?:\\\"|&quot;)([^\"&]+)(?:\\\"|&quot;)");

    public static void openWebsite(Activity activity) {
        openUrl(activity, WEBSITE_URL);
    }

    public static void checkLatestVersion(Activity activity) {
        checkForUpdates(activity, true);
    }

    static LatestVersionInfo parseLatestVersion(String response) throws JSONException {
        JSONObject json = new JSONObject(response);
        int versionCode = json.optInt("versionCode", 0);
        String versionName = json.optString("versionName", "").trim();
        if (versionCode <= 0 || versionName.isEmpty()) {
            throw new JSONException("The website returned invalid version information.");
        }
        return new LatestVersionInfo(versionCode, versionName);
    }

    public static void checkForUpdates(Activity activity, boolean isManualCheck) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
            return;
        }

        if (isManualCheck) {
            Toast.makeText(activity, "Checking for latest updates...", Toast.LENGTH_SHORT).show();
        }

        EXECUTOR.execute(() -> {
            try {
                String rawJson = fetchUrl(VERSION_API_URL, "application/json");
                if (rawJson != null) {
                    LatestVersionInfo latestVersion = parseLatestVersion(rawJson);
                    JSONObject json = new JSONObject(rawJson);
                    String apkUrl = json.optString("apkUrl", WEBSITE_URL + "apk/CodeEditor-latest.apk");
                    String storeUrl = json.optString("storeUrl", DEFAULT_STORE_URL);
                    String releaseNotes = json.optString("releaseNotes", "New update available with bug fixes and improvements.");

                    int currentVersionCode = BuildConfig.VERSION_CODE;
                    boolean hasNewerVersion = latestVersion.versionCode > currentVersionCode;

                    if (hasNewerVersion) {
                        String indusVersion = fetchIndusLiveVersion(storeUrl);
                        boolean indusPublished = indusVersion != null && indusVersion.equalsIgnoreCase(latestVersion.versionName);

                        activity.runOnUiThread(() -> {
                            if (activity.isFinishing() || activity.isDestroyed()) return;
                            if (indusPublished) {
                                showUpdateDialog(activity, latestVersion.versionName, releaseNotes, storeUrl, apkUrl, true);
                            } else if (isManualCheck) {
                                showUpdateDialog(activity, latestVersion.versionName,
                                        releaseNotes + "\n\n(Note: Indian App Store review is still pending, or download directly via GitHub Releases.)",
                                        storeUrl, apkUrl, false);
                            }
                        });
                    } else if (isManualCheck) {
                        activity.runOnUiThread(() -> {
                            if (activity.isFinishing() || activity.isDestroyed()) return;
                            new AlertDialog.Builder(activity)
                                    .setTitle("You're Up to Date!")
                                    .setMessage("You are running the latest version of CodeEditor IDE (v" + BuildConfig.VERSION_NAME + ").")
                                    .setPositiveButton("OK", null)
                                    .show();
                        });
                    }
                } else if (isManualCheck) {
                    activity.runOnUiThread(() -> {
                        if (!activity.isFinishing() && !activity.isDestroyed()) {
                            Toast.makeText(activity, "Update check failed", Toast.LENGTH_SHORT).show();
                        }
                    });
                }
            } catch (Exception e) {
                Log.e(TAG, "Update check error: " + e.getMessage(), e);
                if (isManualCheck) {
                    activity.runOnUiThread(() -> {
                        if (!activity.isFinishing() && !activity.isDestroyed()) {
                            Toast.makeText(activity, "Could not check updates: " + e.getMessage(), Toast.LENGTH_LONG).show();
                        }
                    });
                }
            }
        });
    }

    private static String fetchUrl(String urlStr, String acceptHeader) throws Exception {
        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(CONNECTION_TIMEOUT_MS);
        conn.setReadTimeout(READ_TIMEOUT_MS);
        conn.setUseCaches(false);
        conn.setRequestProperty("Accept", acceptHeader);
        conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) CodeEditorIDE");
        try {
            if (conn.getResponseCode() != HttpURLConnection.HTTP_OK) {
                return null;
            }
            StringBuilder sb = new StringBuilder();
            try (InputStream input = conn.getInputStream();
                 BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line);
                }
            }
            return sb.toString();
        } finally {
            conn.disconnect();
        }
    }

    private static String fetchIndusLiveVersion(String storeUrl) {
        try {
            String html = fetchUrl(storeUrl, "text/html");
            if (html == null) return null;
            java.util.regex.Matcher m = INDUS_VERSION_PATTERN.matcher(html);
            if (m.find()) {
                return m.group(1).trim();
            }
        } catch (Exception e) {
            Log.w(TAG, "Indus Appstore check skipped: " + e.getMessage());
        }
        return null;
    }

    private static void showUpdateDialog(Activity activity, String versionName, String releaseNotes, String storeUrl, String apkUrl, boolean indusLive) {
        if (activity.isFinishing() || activity.isDestroyed()) return;

        AlertDialog.Builder builder = new AlertDialog.Builder(activity)
                .setTitle("New Update Available: v" + versionName)
                .setMessage(releaseNotes + "\n\nChoose how you want to update:")
                .setNeutralButton("Direct Download APK", (dialog, which) -> openUrl(activity, apkUrl))
                .setNegativeButton("Later", null);

        if (indusLive) {
            builder.setPositiveButton("Indian App Store", (dialog, which) -> openUrl(activity, storeUrl));
        } else {
            builder.setPositiveButton("Open Website", (dialog, which) -> openWebsite(activity));
        }
        builder.show();
    }

    public static void startInAppDownloadAndInstall(Activity activity, String apkUrl, String versionName) {
        openWebsite(activity);
    }

    private static void openUrl(Activity activity, String url) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            activity.startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(activity, "Could not open browser: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
}
