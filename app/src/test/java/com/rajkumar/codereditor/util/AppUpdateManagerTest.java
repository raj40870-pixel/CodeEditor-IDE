package com.rajkumar.codereditor.util;

import static org.junit.Assert.assertEquals;

import org.json.JSONException;
import org.junit.Test;
import org.junit.runner.RunWith;

import org.robolectric.annotation.Config;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class AppUpdateManagerTest {

    @Test
    public void parsesWebsiteVersion() throws JSONException {
        LatestVersionInfo version = AppUpdateManager.parseLatestVersion(
                "{\"versionCode\":23,\"versionName\":\"1.3.9\"}"
        );

        assertEquals(23, version.versionCode);
        assertEquals("1.3.9", version.versionName);
    }

    @Test
    public void rejectsInvalidWebsiteVersion() {
        assertInvalidVersion("{\"versionCode\":0,\"versionName\":\"1.3.9\"}");
        assertInvalidVersion("{\"versionCode\":23,\"versionName\":\" \"}");
        assertInvalidVersion("{\"versionName\":\"1.3.9\"}");
    }

    private void assertInvalidVersion(String response) {
        try {
            AppUpdateManager.parseLatestVersion(response);
        } catch (JSONException expected) {
            return;
        }
        throw new AssertionError("Invalid version response was accepted: " + response);
    }
}
