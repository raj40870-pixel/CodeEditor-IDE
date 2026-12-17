package com.rajkumar.codereditor.ai;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Hardware-backed AES-256-GCM encryption for user AI API keys using AndroidKeyStore.
 */
public class AiKeyStore {

    private static final String PREFS_NAME = "termcode_ai_secure_prefs";
    private static final String KEY_ALIAS = "TermCodeAiApiKeyMaster";
    private static final String ANDROID_KEYSTORE = "AndroidKeyStore";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";

    private static final String KEY_PROVIDER = "ai_provider";
    private static final String KEY_MODEL = "ai_model";
    private static final String KEY_CUSTOM_URL = "ai_custom_url";
    private static final String KEY_ENC_API_KEY = "ai_enc_api_key";
    private static final String KEY_ENC_IV = "ai_enc_iv";
    private static final String KEY_VERIFIED_MODELS = "ai_verified_models";

    private final SharedPreferences prefs;

    public AiKeyStore(Context context) {
        this.prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    private SecretKey getOrCreateSecretKey() throws Exception {
        KeyStore ks = KeyStore.getInstance(ANDROID_KEYSTORE);
        ks.load(null);
        if (ks.containsAlias(KEY_ALIAS)) {
            KeyStore.Entry entry = ks.getEntry(KEY_ALIAS, null);
            if (entry instanceof KeyStore.SecretKeyEntry) {
                return ((KeyStore.SecretKeyEntry) entry).getSecretKey();
            }
        }
        KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE);
        kg.init(new KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build());
        return kg.generateKey();
    }

    public boolean saveConfig(String provider, String apiKey, String model, String customUrl) {
        SharedPreferences.Editor ed = prefs.edit();
        ed.putString(KEY_PROVIDER, provider != null ? provider : "gemini");
        ed.putString(KEY_MODEL, model != null ? model : "");
        ed.putString(KEY_CUSTOM_URL, customUrl != null ? customUrl.trim() : "");

        if (apiKey != null && !apiKey.trim().isEmpty()) {
            try {
                Cipher cipher = Cipher.getInstance(TRANSFORMATION);
                cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey());
                byte[] encrypted = cipher.doFinal(apiKey.trim().getBytes(StandardCharsets.UTF_8));
                byte[] iv = cipher.getIV();
                ed.putString(KEY_ENC_API_KEY, Base64.encodeToString(encrypted, Base64.NO_WRAP));
                ed.putString(KEY_ENC_IV, Base64.encodeToString(iv, Base64.NO_WRAP));
            } catch (Exception e) {
                ed.apply();
                return false;
            }
        }
        ed.apply();
        return true;
    }

    public String getApiKey() {
        String encB64 = prefs.getString(KEY_ENC_API_KEY, "");
        String ivB64 = prefs.getString(KEY_ENC_IV, "");
        if (encB64.isEmpty() || ivB64.isEmpty()) return "";
        try {
            byte[] encrypted = Base64.decode(encB64, Base64.NO_WRAP);
            byte[] iv = Base64.decode(ivB64, Base64.NO_WRAP);
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), new GCMParameterSpec(128, iv));
            byte[] plain = cipher.doFinal(encrypted);
            return new String(plain, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    public String getProvider() {
        return prefs.getString(KEY_PROVIDER, "gemini");
    }

    public String getModel() {
        return prefs.getString(KEY_MODEL, "");
    }

    public String getCustomUrl() {
        return prefs.getString(KEY_CUSTOM_URL, "");
    }

    public void saveVerifiedModels(java.util.List<String> models) {
        org.json.JSONArray arr = new org.json.JSONArray();
        if (models != null) {
            for (String m : models) arr.put(m);
        }
        prefs.edit().putString(KEY_VERIFIED_MODELS, arr.toString()).apply();
    }

    public java.util.List<String> getVerifiedModels() {
        java.util.List<String> list = new java.util.ArrayList<>();
        String raw = prefs.getString(KEY_VERIFIED_MODELS, "");
        if (raw.isEmpty()) return list;
        try {
            org.json.JSONArray arr = new org.json.JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                String m = arr.optString(i, "");
                if (!m.isEmpty()) list.add(m);
            }
        } catch (Exception ignored) {}
        return list;
    }

    public void clearApiKey() {
        prefs.edit().remove(KEY_ENC_API_KEY).remove(KEY_ENC_IV).remove(KEY_VERIFIED_MODELS).apply();
    }
}
