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
    public static final String WEBSITE_URL = "https://code-eidter-apk-website.vercel.app/";
    public static final String VERSION_API_URL = WEBSITE_URL + "version.json";
    private static final int CONNECTION_TIMEOUT_MS = 10_000;
    private static final int READ_TIMEOUT_MS = 15_000;
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();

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
                URL url = new URL(VERSION_API_URL);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(CONNECTION_TIMEOUT_MS);
                conn.setReadTimeout(READ_TIMEOUT_MS);
                conn.setUseCaches(false);
                conn.setRequestProperty("Accept", "application/json");

                int responseCode = conn.getResponseCode();
                if (responseCode == HttpURLConnection.HTTP_OK) {
                    StringBuilder sb = new StringBuilder();
                    try (InputStream input = conn.getInputStream();
                         BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = reader.readLine()) != null) {
                            sb.append(line);
                        }
                    }

                    String rawJson = sb.toString();
                    LatestVersionInfo latestVersion = parseLatestVersion(rawJson);
                    JSONObject json = new JSONObject(rawJson);
                    String apkUrl = json.optString("apkUrl", WEBSITE_URL + "apk/CodeEditor-latest.apk");
                    String releaseNotes = json.optString("releaseNotes", "New update available with bug fixes and improvements.");

                    int currentVersionCode = BuildConfig.VERSION_CODE;

                    activity.runOnUiThread(() -> {
                        if (activity.isFinishing() || activity.isDestroyed()) return;

                        if (latestVersion.versionCode > currentVersionCode) {
                            showUpdateDialog(activity, latestVersion.versionName, releaseNotes, apkUrl);
                        } else if (isManualCheck) {
                            new AlertDialog.Builder(activity)
                                    .setTitle("You're Up to Date!")
                                    .setMessage("You are running the latest version of Code Editor (v" + BuildConfig.VERSION_NAME + ").")
                                    .setPositiveButton("OK", null)
                                    .show();
                        }
                    });
                } else if (isManualCheck) {
                    activity.runOnUiThread(() -> {
                        if (!activity.isFinishing() && !activity.isDestroyed()) {
                            Toast.makeText(activity, "Update check failed (HTTP " + responseCode + ")", Toast.LENGTH_SHORT).show();
                        }
                    });
                }
                conn.disconnect();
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

    private static void showUpdateDialog(Activity activity, String versionName, String releaseNotes, String apkUrl) {
        if (activity.isFinishing() || activity.isDestroyed()) return;

        new AlertDialog.Builder(activity)
                .setTitle("🚀 New Update Available: v" + versionName)
                .setMessage(releaseNotes + "\n\nA newer version is available. Please visit our official website to download the latest update.")
                .setPositiveButton("🌐 Open Website", (dialog, which) -> {
                    openWebsite(activity);
                })
                .setNegativeButton("Later", null)
                .show();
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
