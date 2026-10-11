package com.rajkumar.codereditor.util;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

public class AppUpdateManager {

    public static final String WEBSITE_URL = "https://code-eidter-apk-website.vercel.app/";
    public static final String GITHUB_REPO_URL = "https://github.com/raj40870-pixel/code-eidter-app";
    public static final String GITHUB_RELEASES_URL = GITHUB_REPO_URL + "/releases/latest";

    public static void openWebsite(Activity activity) {
        openUrl(activity, WEBSITE_URL);
    }

    public static void openGitHubRepo(Activity activity) {
        openUrl(activity, GITHUB_REPO_URL);
    }

    public static void openGitHubReleases(Activity activity) {
        openUrl(activity, GITHUB_RELEASES_URL);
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
