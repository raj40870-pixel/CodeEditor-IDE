package com.rajkumar.codereditor.util;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.rajkumar.codereditor.BuildConfig;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AppUpdateManager {

    public static final String WEBSITE_URL = "https://code-eidter-apk-website.vercel.app/";
    public static final String VERSION_API_URL = WEBSITE_URL + "version.json";
    private static final int CONNECTION_TIMEOUT_MS = 10_000;
    private static final int READ_TIMEOUT_MS = 15_000;
    private static final int MAX_RESPONSE_CHARS = 64 * 1024;
    private static final ExecutorService VERSION_CHECK_EXECUTOR =
            Executors.newSingleThreadExecutor();

    public static void openWebsite(Activity activity) {
        openUrl(activity, WEBSITE_URL);
    }

    public static void checkLatestVersion(Activity activity) {
        Toast.makeText(activity, "Checking the official website...", Toast.LENGTH_SHORT).show();
        VERSION_CHECK_EXECUTOR.execute(() -> {
            try {
                LatestVersionInfo latestVersion = fetchLatestVersion();
                activity.runOnUiThread(() -> showLatestVersion(activity, latestVersion));
            } catch (IOException | JSONException e) {
                activity.runOnUiThread(() -> {
                    if (!activity.isFinishing() && !activity.isDestroyed()) {
                        Toast.makeText(
                                activity,
                                "Could not check the latest version: " + e.getMessage(),
                                Toast.LENGTH_LONG
                        ).show();
                    }
                });
            }
        });
    }

    static LatestVersionInfo parseLatestVersion(String response) throws JSONException {
        JSONObject json = new JSONObject(response);
        int versionCode = json.getInt("versionCode");
        String versionName = json.getString("versionName").trim();
        if (versionCode <= 0 || versionName.isEmpty()) {
            throw new JSONException("The website returned invalid version information.");
        }
        return new LatestVersionInfo(versionCode, versionName);
    }

    private static LatestVersionInfo fetchLatestVersion() throws IOException, JSONException {
        HttpURLConnection connection = (HttpURLConnection) new URL(VERSION_API_URL).openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(CONNECTION_TIMEOUT_MS);
        connection.setReadTimeout(READ_TIMEOUT_MS);
        connection.setUseCaches(false);
        connection.setRequestProperty("Accept", "application/json");

        try {
            int responseCode = connection.getResponseCode();
            if (responseCode != HttpURLConnection.HTTP_OK) {
                throw new IOException("Website returned HTTP " + responseCode + ".");
            }

            StringBuilder response = new StringBuilder();
            try (InputStream input = connection.getInputStream();
                 BufferedReader reader = new BufferedReader(
                         new InputStreamReader(input, StandardCharsets.UTF_8))) {
                char[] buffer = new char[2048];
                int length;
                while ((length = reader.read(buffer)) != -1) {
                    if (response.length() + length > MAX_RESPONSE_CHARS) {
                        throw new IOException("The website version response is too large.");
                    }
                    response.append(buffer, 0, length);
                }
            }
            return parseLatestVersion(response.toString());
        } finally {
            connection.disconnect();
        }
    }

    private static void showLatestVersion(Activity activity, LatestVersionInfo latestVersion) {
        if (activity.isFinishing() || activity.isDestroyed()) {
            return;
        }

        int installedVersionCode = BuildConfig.VERSION_CODE;
        if (latestVersion.versionCode > installedVersionCode) {
            String message = "A new version of Code Editor is available on the official website!\n\n"
                    + "• Latest: v" + latestVersion.versionName + " (Build " + latestVersion.versionCode + ")\n"
                    + "• Installed: v" + BuildConfig.VERSION_NAME + " (Build " + installedVersionCode + ")\n\n"
                    + "Tap 'Update' to visit the official website and download the APK.";

            new AlertDialog.Builder(activity)
                    .setTitle("Update Available")
                    .setMessage(message)
                    .setPositiveButton("Update", (dialog, which) -> openWebsite(activity))
                    .setNegativeButton("Later", null)
                    .show();
        } else {
            String message = "You are using the latest version of Code Editor (v" + BuildConfig.VERSION_NAME + ").";
            new AlertDialog.Builder(activity)
                    .setTitle("Latest Version Check")
                    .setMessage(message)
                    .setPositiveButton("OK", null)
                    .show();
        }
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
