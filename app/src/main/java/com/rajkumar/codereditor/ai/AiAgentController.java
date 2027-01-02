package com.rajkumar.codereditor.ai;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import com.rajkumar.codereditor.databinding.LayoutTabAiBinding;
import com.rajkumar.codereditor.terminal.TermuxEnvironment;
import com.rajkumar.codereditor.terminal.TerminalView;
import com.rajkumar.codereditor.terminal.ToolchainInstaller;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileWriter;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * BYOK Multi-Provider Agentic AI Controller (Gemini, OpenAI, Groq, OpenRouter, Custom)
 * with AES-256-GCM encrypted API keys, live /models fetching, saved chat memory,
 * and full file/folder/terminal/browser tools.
 */
public class AiAgentController {

    public interface Callbacks {
        String getWorkspaceDir();
        void refreshExplorer();
        void openFileInEditor(File file);
        void closeFileInEditor(File file);
        void openWebPreview(File htmlFile);
        void openUrlInBrowser(String url);
        void openNavigationDrawer();
        void startVoiceInput();
        void startFileAttachmentPicker();
        TerminalView getTerminalView();
    }

    private static final MediaType JSON_MT = MediaType.get("application/json; charset=utf-8");

    private final Context context;
    private final LayoutTabAiBinding binding;
    private final TermuxEnvironment termuxEnv;
    private final Callbacks callbacks;
    private final AiKeyStore keyStore;
    private final AiChatStore chatStore;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final OkHttpClient httpClient = new OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build();

    private AiChatStore.ChatSession currentSession;
    private final AtomicBoolean isRunning = new AtomicBoolean(false);
    private final AtomicBoolean stopRequested = new AtomicBoolean(false);
    private final List<String> cachedModels = new ArrayList<>();
    private PendingAttachment pendingAttachment;

    private static class PendingAttachment {
        final String fileName;
        final String mimeType;
        final String base64Data;
        final String extractedText;
        PendingAttachment(String fileName, String mimeType, String base64Data, String extractedText) {
            this.fileName = fileName;
            this.mimeType = mimeType;
            this.base64Data = base64Data;
            this.extractedText = extractedText;
        }
    }

    public AiAgentController(Context context, LayoutTabAiBinding binding, TermuxEnvironment termuxEnv, Callbacks callbacks) {
        this.context = context;
        this.binding = binding;
        this.termuxEnv = termuxEnv;
        this.callbacks = callbacks;
        this.keyStore = new AiKeyStore(context);
        this.chatStore = new AiChatStore(context);
    }

    public void init() {
        cachedModels.clear();
        cachedModels.addAll(keyStore.getVerifiedModels());
        List<AiChatStore.ChatSession> sessions = chatStore.listSessions();
        if (sessions.isEmpty()) {
            currentSession = chatStore.createSession("New AI Chat");
        } else {
            currentSession = sessions.get(0);
        }
        renderHeader();
        renderMessages();

        binding.btnAiMenu.setOnClickListener(v -> callbacks.openNavigationDrawer());
        binding.btnAiNewChat.setOnClickListener(v -> startNewChat());
        binding.btnAiHistory.setOnClickListener(v -> showChatHistoryDialog());
        binding.btnAiKeySettings.setOnClickListener(v -> showApiKeyDialog());
        binding.tvAiModelPill.setOnClickListener(v -> {
            if (!cachedModels.isEmpty()) {
                showModelPickerDialog();
            } else if (!keyStore.getApiKey().isEmpty()) {
                verifyAndFetchModels(keyStore.getProvider(), keyStore.getApiKey(), keyStore.getCustomUrl());
            } else {
                showApiKeyDialog();
            }
        });
        binding.btnAiStop.setOnClickListener(v -> {
            stopRequested.set(true);
            binding.tvAiRunningStatus.setText("⏹ Stopping agent...");
        });
        binding.btnAiAttach.setOnClickListener(v -> callbacks.startFileAttachmentPicker());
        binding.btnAiClearAttachment.setOnClickListener(v -> clearPendingAttachment());
        binding.btnAiMic.setOnClickListener(v -> callbacks.startVoiceInput());
        binding.btnAiSend.setOnClickListener(v -> onSendClicked());
    }

    public void appendSpokenText(String spoken) {
        if (spoken == null || spoken.trim().isEmpty()) return;
        String current = binding.etAiPrompt.getText().toString();
        String updated = current.isEmpty()
                ? spoken.trim()
                : (current.endsWith(" ") || current.endsWith("\n") ? current + spoken.trim() : current + " " + spoken.trim());
        binding.etAiPrompt.setText(updated);
        binding.etAiPrompt.setSelection(updated.length());
    }

    private void renderHeader() {
        if (currentSession != null) {
            binding.tvAiChatTitle.setText(currentSession.title);
        }
        String key = keyStore.getApiKey();
        String provider = keyStore.getProvider();
        String model = keyStore.getModel();
        if (key.isEmpty()) {
            binding.tvAiModelPill.setText("🔑 Not connected — Tap Key to setup");
            binding.tvAiModelPill.setTextColor(Color.parseColor("#F85149"));
        } else {
            String dispModel = model.isEmpty() ? defaultModelFor(provider) : model;
            binding.tvAiModelPill.setText("● " + provider.toUpperCase() + " • " + dispModel + " ▾");
            binding.tvAiModelPill.setTextColor(Color.parseColor("#4ADE80"));
        }
    }

    private void startNewChat() {
        if (isRunning.get()) {
            Toast.makeText(context, "Stop the running agent first", Toast.LENGTH_SHORT).show();
            return;
        }
        currentSession = chatStore.createSession("New AI Chat");
        renderHeader();
        renderMessages();
    }

    private void showChatHistoryDialog() {
        List<AiChatStore.ChatSession> sessions = chatStore.listSessions();
        if (sessions.isEmpty()) {
            Toast.makeText(context, "No saved chats yet", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[sessions.size()];
        for (int i = 0; i < sessions.size(); i++) {
            AiChatStore.ChatSession s = sessions.get(i);
            String activeMark = (currentSession != null && s.id.equals(currentSession.id)) ? "● " : "";
            labels[i] = activeMark + s.title + " (" + s.messages.size() + " msgs)";
        }
        new AlertDialog.Builder(context)
                .setTitle("Saved AI Chats (Tap to Open)")
                .setItems(labels, (d, which) -> {
                    if (isRunning.get()) {
                        Toast.makeText(context, "Stop current task first", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    currentSession = sessions.get(which);
                    renderHeader();
                    renderMessages();
                })
                .setNeutralButton("🗑 Delete Current", (d, w) -> {
                    if (currentSession != null) {
                        chatStore.deleteSession(currentSession.id);
                        List<AiChatStore.ChatSession> rem = chatStore.listSessions();
                        currentSession = rem.isEmpty() ? chatStore.createSession("New AI Chat") : rem.get(0);
                        renderHeader();
                        renderMessages();
                        Toast.makeText(context, "Chat deleted", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void showApiKeyDialog() {
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (16 * context.getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);

        TextView tvNote = new TextView(context);
        tvNote.setText("🔒 Your API key is encrypted locally via AndroidKeyStore (AES-256-GCM) and never leaves your device except to your chosen AI provider.");
        tvNote.setTextSize(11.5f);
        tvNote.setTextColor(Color.parseColor("#4ADE80"));
        root.addView(tvNote);

        TextView tvProv = new TextView(context);
        tvProv.setText("\nAI Provider:");
        tvProv.setTypeface(null, Typeface.BOLD);
        root.addView(tvProv);

        Spinner spProvider = new Spinner(context);
        final String[] providers = {"gemini", "openai", "groq", "openrouter", "custom"};
        final String[] providerLabels = {"Google Gemini (AI Studio / Pro)", "OpenAI (GPT)", "Groq (Fast Free Tier)", "OpenRouter", "Custom OpenAI-Compatible URL"};
        spProvider.setAdapter(new ArrayAdapter<>(context, android.R.layout.simple_spinner_dropdown_item, providerLabels));
        String curProv = keyStore.getProvider();
        for (int i = 0; i < providers.length; i++) {
            if (providers[i].equals(curProv)) spProvider.setSelection(i);
        }
        root.addView(spProvider);

        EditText etCustomUrl = new EditText(context);
        etCustomUrl.setHint("Optional Prefix / Custom Base URL (e.g. https://... or http://localhost:11434/v1)");
        etCustomUrl.setText(keyStore.getCustomUrl());
        etCustomUrl.setTextSize(12.5f);
        root.addView(etCustomUrl);

        TextView tvKey = new TextView(context);
        tvKey.setText("\nAPI Key:");
        tvKey.setTypeface(null, Typeface.BOLD);
        root.addView(tvKey);

        EditText etKey = new EditText(context);
        etKey.setHint("Paste your API key here...");
        etKey.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        etKey.setText(keyStore.getApiKey());
        root.addView(etKey);

        new AlertDialog.Builder(context)
                .setTitle("AI API Key & Model Setup")
                .setView(root)
                .setPositiveButton("Connect & Load Models", (d, w) -> {
                    String prov = providers[spProvider.getSelectedItemPosition()];
                    String key = etKey.getText().toString().trim();
                    String cUrl = etCustomUrl.getText().toString().trim();
                    if (key.isEmpty()) {
                        Toast.makeText(context, "Please enter an API key", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    verifyAndFetchModels(prov, key, cUrl);
                })
                .setNeutralButton("Clear Key", (d, w) -> {
                    keyStore.clearApiKey();
                    cachedModels.clear();
                    renderHeader();
                    Toast.makeText(context, "Encrypted API key cleared", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void verifyAndFetchModels(String provider, String apiKey, String customUrl) {
        Toast.makeText(context, "Connecting & verifying API key...", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                String url;
                Request.Builder rb = new Request.Builder();
                if ("gemini".equals(provider)) {
                    url = "https://generativelanguage.googleapis.com/v1beta/models?key=" + apiKey;
                } else {
                    String base = baseUrlFor(provider, customUrl);
                    url = base + "/models";
                    rb.addHeader("Authorization", "Bearer " + com.rajkumar.codereditor.util.SecureTokenVault.sanitizeToken(apiKey));
                }
                rb.url(url).get();
                try (Response resp = httpClient.newCall(rb.build()).execute()) {
                    String body = resp.body() != null ? resp.body().string() : "";
                    if (!resp.isSuccessful()) {
                        boolean quotaHit = isQuotaOrRateLimit(resp.code(), body);
                        mainHandler.post(() -> new AlertDialog.Builder(context)
                                .setTitle(quotaHit ? "⚠ API Quota / Rate Limit Hit" : "Connection Failed (" + resp.code() + ")")
                                .setMessage(quotaHit
                                        ? "Is API key ki quota ya rate limit khatam ho chuki hai (HTTP " + resp.code() + ").\n\nKripya dusri API key dalein ya model switch karein."
                                        : (body.length() > 400 ? body.substring(0, 400) : body))
                                .setPositiveButton("OK", null).show());
                        return;
                    }
                    List<String> candidates = new ArrayList<>();
                    JSONObject obj = new JSONObject(body);
                    if ("gemini".equals(provider)) {
                        JSONArray arr = obj.optJSONArray("models");
                        if (arr != null) {
                            for (int i = 0; i < arr.length(); i++) {
                                JSONObject m = arr.getJSONObject(i);
                                JSONArray methods = m.optJSONArray("supportedGenerationMethods");
                                boolean canGen = false;
                                if (methods != null) {
                                    for (int j = 0; j < methods.length(); j++) {
                                        if ("generateContent".equals(methods.getString(j))) canGen = true;
                                    }
                                }
                                if (canGen) {
                                    String name = m.optString("name", "").replace("models/", "");
                                    if (!name.isEmpty() && isChatCapableModel(name)) candidates.add(name);
                                }
                            }
                        }
                    } else {
                        JSONArray arr = obj.optJSONArray("data");
                        if (arr != null) {
                            for (int i = 0; i < Math.min(arr.length(), 60); i++) {
                                String id = arr.getJSONObject(i).optString("id", "");
                                if (!id.isEmpty() && isChatCapableModel(id)) candidates.add(id);
                            }
                        }
                    }

                    // Prioritize likely best/latest chat models and probe up to 12 in parallel
                    prioritizeCandidates(candidates);
                    List<String> toProbe = candidates.size() > 12 ? candidates.subList(0, 12) : candidates;
                    mainHandler.post(() -> binding.tvAiModelPill.setText("Testing " + toProbe.size() + " models..."));

                    List<String> workingModels = java.util.Collections.synchronizedList(new ArrayList<>());
                    java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(4);
                    List<java.util.concurrent.Future<?>> futures = new ArrayList<>();
                    final boolean[] sawQuotaHit = {false};
                    for (String m : toProbe) {
                        futures.add(pool.submit(() -> {
                            int probeCode = probeModelWorking(provider, apiKey, customUrl, m);
                            if (probeCode >= 200 && probeCode < 300) {
                                workingModels.add(m);
                            } else if (probeCode == 429) {
                                sawQuotaHit[0] = true;
                            }
                        }));
                    }
                    for (java.util.concurrent.Future<?> f : futures) {
                        try { f.get(15, TimeUnit.SECONDS); } catch (Exception ignored) {}
                    }
                    pool.shutdownNow();

                    // Preserve prioritized order among passing models
                    List<String> orderedWorking = new ArrayList<>();
                    for (String m : toProbe) {
                        if (workingModels.contains(m)) orderedWorking.add(m);
                    }

                    mainHandler.post(() -> {
                        cachedModels.clear();
                        cachedModels.addAll(orderedWorking);
                        if (orderedWorking.isEmpty()) {
                            if (!keyStore.saveConfig(provider, apiKey, defaultModelFor(provider), customUrl)) {
                                Toast.makeText(context, "Could not save key securely", Toast.LENGTH_LONG).show();
                            }
                            renderHeader();
                            new AlertDialog.Builder(context)
                                    .setTitle(sawQuotaHit[0] ? "⚠ API Quota / Rate Limit Hit" : "No Working Models Passed")
                                    .setMessage(sawQuotaHit[0]
                                            ? "Is API key ki quota/rate limit hit ho chuki hai. Kripya nayi API key dalein ya thodi der baad try karein."
                                            : "Is API key par koi bhi chat model live test pass nahi kar paya (deprecated ya server busy). Dusra provider ya nayi key try karein.")
                                    .setPositiveButton("OK", null)
                                    .show();
                            return;
                        }
                        String picked = pickBestDefault(provider, orderedWorking);
                        if (!keyStore.saveConfig(provider, apiKey, picked, customUrl)) {
                            Toast.makeText(context, "Could not save key securely", Toast.LENGTH_LONG).show();
                            return;
                        }
                        keyStore.saveVerifiedModels(orderedWorking);
                        renderHeader();
                        Toast.makeText(context, "✓ " + orderedWorking.size() + " working models verified!", Toast.LENGTH_SHORT).show();
                        showModelPickerDialog();
                    });
                }
            } catch (Exception e) {
                mainHandler.post(() -> Toast.makeText(context, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    private void showModelPickerDialog() {
        if (cachedModels.isEmpty()) return;
        String[] arr = cachedModels.toArray(new String[0]);
        new AlertDialog.Builder(context)
                .setTitle("Verified Models (" + arr.length + ")")
                .setItems(arr, (d, which) -> {
                    keyStore.saveConfig(keyStore.getProvider(), null, arr[which], keyStore.getCustomUrl());
                    renderHeader();
                    Toast.makeText(context, "Selected: " + arr[which], Toast.LENGTH_SHORT).show();
                })
                .setNeutralButton("↻ Refresh", (d, w) -> {
                    String key = keyStore.getApiKey();
                    if (!key.isEmpty()) {
                        verifyAndFetchModels(keyStore.getProvider(), key, keyStore.getCustomUrl());
                    } else {
                        showApiKeyDialog();
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }

    public void handleSelectedAttachment(android.net.Uri uri) {
        if (uri == null) return;
        new Thread(() -> {
            try {
                String name = getFileNameFromUri(uri);
                String mime = context.getContentResolver().getType(uri);
                if (mime == null) mime = "application/octet-stream";
                String lower = name.toLowerCase(java.util.Locale.ROOT);

                if (mime.startsWith("image/")) {
                    try (java.io.InputStream is = context.getContentResolver().openInputStream(uri)) {
                        android.graphics.Bitmap bmp = android.graphics.BitmapFactory.decodeStream(is);
                        if (bmp == null) throw new Exception("Cannot decode image");
                        int maxDim = 1280;
                        int w = bmp.getWidth(), h = bmp.getHeight();
                        if (w > maxDim || h > maxDim) {
                            float scale = Math.min((float) maxDim / w, (float) maxDim / h);
                            bmp = android.graphics.Bitmap.createScaledBitmap(bmp, Math.round(w * scale), Math.round(h * scale), true);
                        }
                        java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
                        bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, baos);
                        String b64 = android.util.Base64.encodeToString(baos.toByteArray(), android.util.Base64.NO_WRAP);
                        setPendingAttachment(new PendingAttachment(name, "image/jpeg", b64, null));
                    }
                } else if ("application/pdf".equals(mime) || lower.endsWith(".pdf")) {
                    try (java.io.InputStream is = context.getContentResolver().openInputStream(uri)) {
                        byte[] bytes = readAllBytes(is, 10 * 1024 * 1024);
                        String b64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP);
                        setPendingAttachment(new PendingAttachment(name, "application/pdf", b64, null));
                    }
                } else if (lower.endsWith(".pptx") || mime.contains("presentationml")) {
                    try (java.io.InputStream is = context.getContentResolver().openInputStream(uri)) {
                        String slideText = extractPptxText(is);
                        if (slideText.trim().isEmpty()) slideText = "(No readable slide text found in PPTX)";
                        setPendingAttachment(new PendingAttachment(name, "text/plain", null, slideText));
                    }
                } else {
                    try (java.io.InputStream is = context.getContentResolver().openInputStream(uri)) {
                        byte[] bytes = readAllBytes(is, 256 * 1024);
                        String text = new String(bytes, StandardCharsets.UTF_8);
                        setPendingAttachment(new PendingAttachment(name, "text/plain", null, text));
                    }
                }
            } catch (Exception e) {
                mainHandler.post(() -> Toast.makeText(context, "Attachment error: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    private void setPendingAttachment(PendingAttachment att) {
        this.pendingAttachment = att;
        mainHandler.post(() -> {
            binding.llAiAttachmentBar.setVisibility(View.VISIBLE);
            binding.tvAiAttachmentName.setText("📎 " + att.fileName);
        });
    }

    private void clearPendingAttachment() {
        this.pendingAttachment = null;
        binding.llAiAttachmentBar.setVisibility(View.GONE);
    }

    private String getFileNameFromUri(android.net.Uri uri) {
        String name = "attachment";
        try (android.database.Cursor c = context.getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) name = c.getString(idx);
            }
        } catch (Exception ignored) {}
        return name;
    }

    private byte[] readAllBytes(java.io.InputStream is, int maxBytes) throws Exception {
        java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n, total = 0;
        while ((n = is.read(buf)) != -1) {
            total += n;
            if (total > maxBytes) throw new Exception("File too large (max " + (maxBytes / (1024 * 1024)) + " MB)");
            baos.write(buf, 0, n);
        }
        return baos.toByteArray();
    }

    private String extractPptxText(java.io.InputStream is) throws Exception {
        java.util.TreeMap<Integer, String> slides = new java.util.TreeMap<>();
        try (java.util.zip.ZipInputStream zis = new java.util.zip.ZipInputStream(is)) {
            java.util.zip.ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                String ename = entry.getName();
                if (ename.startsWith("ppt/slides/slide") && ename.endsWith(".xml")) {
                    int num = 0;
                    try {
                        String digits = ename.replaceAll("[^0-9]", "");
                        if (!digits.isEmpty()) num = Integer.parseInt(digits);
                    } catch (Exception ignored) {}
                    org.xmlpull.v1.XmlPullParser parser = android.util.Xml.newPullParser();
                    parser.setInput(zis, "UTF-8");
                    StringBuilder sb = new StringBuilder();
                    int ev = parser.getEventType();
                    while (ev != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
                        if (ev == org.xmlpull.v1.XmlPullParser.TEXT) {
                            String t = parser.getText();
                            if (t != null && !t.trim().isEmpty()) sb.append(t).append(" ");
                        } else if (ev == org.xmlpull.v1.XmlPullParser.END_TAG && "p".equals(parser.getName())) {
                            sb.append("\n");
                        }
                        ev = parser.next();
                    }
                    slides.put(num, sb.toString().trim());
                }
            }
        }
        StringBuilder out = new StringBuilder();
        for (java.util.Map.Entry<Integer, String> e : slides.entrySet()) {
            out.append("--- Slide ").append(e.getKey()).append(" ---\n").append(e.getValue()).append("\n\n");
        }
        String res = out.toString();
        return res.length() > 16000 ? res.substring(0, 16000) + "\n...[truncated]" : res;
    }

    private void onSendClicked() {
        if (isRunning.get()) {
            Toast.makeText(context, "Agent is already running...", Toast.LENGTH_SHORT).show();
            return;
        }
        String key = keyStore.getApiKey();
        if (key.isEmpty()) {
            showApiKeyDialog();
            return;
        }
        String prompt = binding.etAiPrompt.getText().toString().trim();
        PendingAttachment turnAttachment = this.pendingAttachment;
        if (prompt.isEmpty() && turnAttachment == null) return;
        if (prompt.isEmpty()) prompt = "Analyze this attached file.";
        binding.etAiPrompt.setText("");
        clearPendingAttachment();

        String displayPrompt = turnAttachment != null
                ? "[📎 " + turnAttachment.fileName + "]\n" + prompt
                : prompt;

        synchronized (currentSession.messages) {
            if (currentSession.messages.isEmpty()) {
                currentSession.title = prompt.length() > 32 ? prompt.substring(0, 32) + "..." : prompt;
            }
            currentSession.messages.add(new AiChatStore.ChatMessage("user", displayPrompt, System.currentTimeMillis()));
            chatStore.saveSession(currentSession);
        }
        renderHeader();
        renderMessages();

        isRunning.set(true);
        stopRequested.set(false);
        binding.llAiStatusBar.setVisibility(View.VISIBLE);
        binding.tvAiRunningStatus.setText("⚡ Agent thinking...");

        new Thread(() -> runAgentLoop(key, turnAttachment)).start();
    }

    private void runAgentLoop(String apiKey, PendingAttachment turnAttachment) {
        String provider = keyStore.getProvider();
        String model = keyStore.getModel();
        if (model.isEmpty()) model = defaultModelFor(provider);
        String customUrl = keyStore.getCustomUrl();

        try {
            if ("gemini".equals(provider)) {
                runGeminiAgentLoop(apiKey, model, turnAttachment);
            } else {
                runOpenAiAgentLoop(baseUrlFor(provider, customUrl), apiKey, model, turnAttachment);
            }
        } catch (Exception e) {
            appendAssistantMessage("✗ Error: " + (e.getMessage() != null ? e.getMessage() : "Request failed"));
        } finally {
            isRunning.set(false);
            mainHandler.post(() -> binding.llAiStatusBar.setVisibility(View.GONE));
        }
    }

    private void runGeminiAgentLoop(String apiKey, String model, PendingAttachment turnAttachment) throws Exception {
        JSONArray contents = buildGeminiHistory();
        if (turnAttachment != null && contents.length() > 0) {
            JSONObject lastMsg = contents.getJSONObject(contents.length() - 1);
            JSONArray lastParts = lastMsg.getJSONArray("parts");
            if (turnAttachment.base64Data != null) {
                lastParts.put(new JSONObject().put("inlineData", new JSONObject()
                        .put("mimeType", turnAttachment.mimeType)
                        .put("data", turnAttachment.base64Data)));
            } else if (turnAttachment.extractedText != null) {
                lastParts.put(new JSONObject().put("text",
                        "\n\n[Attached File: " + turnAttachment.fileName + "]\n" + turnAttachment.extractedText));
            }
        }
        JSONArray tools = buildGeminiTools();
        String endpoint = "https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent?key=" + apiKey;

        for (int step = 0; step < 80 && !stopRequested.get(); step++) {
            JSONObject payload = new JSONObject();
            payload.put("systemInstruction", new JSONObject().put("parts", new JSONArray().put(new JSONObject().put("text", buildSystemPrompt()))));
            payload.put("contents", contents);
            payload.put("tools", tools);

            Request req = new Request.Builder().url(endpoint).post(RequestBody.create(payload.toString(), JSON_MT)).build();
            try (Response resp = httpClient.newCall(req).execute()) {
                String body = resp.body() != null ? resp.body().string() : "";
                if (!resp.isSuccessful()) {
                    handleApiHttpError("Gemini", resp.code(), body);
                    return;
                }
                JSONObject root = new JSONObject(body);
                JSONArray candidates = root.optJSONArray("candidates");
                if (candidates == null || candidates.length() == 0) {
                    appendAssistantMessage("✗ Empty response from Gemini.");
                    return;
                }
                JSONObject content = candidates.getJSONObject(0).getJSONObject("content");
                contents.put(content);

                JSONArray parts = content.optJSONArray("parts");
                if (parts == null) return;

                JSONArray functionResponses = new JSONArray();
                StringBuilder textOut = new StringBuilder();
                for (int i = 0; i < parts.length(); i++) {
                    JSONObject p = parts.getJSONObject(i);
                    if (p.has("text")) {
                        textOut.append(p.getString("text"));
                    } else if (p.has("functionCall")) {
                        JSONObject fc = p.getJSONObject("functionCall");
                        String fname = fc.getString("name");
                        JSONObject fargs = fc.optJSONObject("args");
                        if (fargs == null) fargs = new JSONObject();
                        String toolOut = executeTool(fname, fargs);
                        functionResponses.put(new JSONObject()
                                .put("functionResponse", new JSONObject()
                                        .put("name", fname)
                                        .put("response", new JSONObject().put("result", toolOut))));
                    }
                }
                if (textOut.length() > 0) {
                    appendAssistantMessage(textOut.toString().trim());
                }
                if (functionResponses.length() == 0) {
                    return;
                }
                contents.put(new JSONObject().put("role", "user").put("parts", functionResponses));
            }
        }
        if (stopRequested.get()) {
            appendAssistantMessage("⏹ Stopped by user.");
        }
    }

    private void runOpenAiAgentLoop(String baseUrl, String apiKey, String model, PendingAttachment turnAttachment) throws Exception {
        JSONArray messages = buildOpenAiHistory();
        if (turnAttachment != null && messages.length() > 0) {
            JSONObject lastMsg = messages.getJSONObject(messages.length() - 1);
            String origText = lastMsg.optString("content", "");
            if (turnAttachment.mimeType != null && turnAttachment.mimeType.startsWith("image/") && turnAttachment.base64Data != null) {
                JSONArray multi = new JSONArray();
                multi.put(new JSONObject().put("type", "text").put("text", origText));
                multi.put(new JSONObject().put("type", "image_url").put("image_url",
                        new JSONObject().put("url", "data:" + turnAttachment.mimeType + ";base64," + turnAttachment.base64Data)));
                lastMsg.put("content", multi);
            } else if (turnAttachment.extractedText != null) {
                lastMsg.put("content", origText + "\n\n[Attached File: " + turnAttachment.fileName + "]\n" + turnAttachment.extractedText);
            } else if ("application/pdf".equals(turnAttachment.mimeType)) {
                lastMsg.put("content", origText + "\n\n[Attached PDF: " + turnAttachment.fileName + " — Note: Direct PDF reading requires Gemini provider]");
            }
        }
        JSONArray tools = buildOpenAiTools();
        String endpoint = baseUrl + "/chat/completions";

        for (int step = 0; step < 80 && !stopRequested.get(); step++) {
            JSONObject payload = new JSONObject();
            payload.put("model", model);
            payload.put("messages", messages);
            payload.put("tools", tools);

            Request req = new Request.Builder()
                    .url(endpoint)
                    .addHeader("Authorization", "Bearer " + com.rajkumar.codereditor.util.SecureTokenVault.sanitizeToken(apiKey))
                    .post(RequestBody.create(payload.toString(), JSON_MT))
                    .build();
            try (Response resp = httpClient.newCall(req).execute()) {
                String body = resp.body() != null ? resp.body().string() : "";
                if (!resp.isSuccessful()) {
                    handleApiHttpError("API", resp.code(), body);
                    return;
                }
                JSONObject root = new JSONObject(body);
                JSONObject msg = root.getJSONArray("choices").getJSONObject(0).getJSONObject("message");
                messages.put(msg);

                String text = msg.optString("content", "");
                if (!text.isEmpty() && !"null".equals(text)) {
                    appendAssistantMessage(text.trim());
                }
                JSONArray toolCalls = msg.optJSONArray("tool_calls");
                if (toolCalls == null || toolCalls.length() == 0) {
                    return;
                }
                for (int i = 0; i < toolCalls.length(); i++) {
                    JSONObject tc = toolCalls.getJSONObject(i);
                    String id = tc.getString("id");
                    JSONObject fn = tc.getJSONObject("function");
                    String fname = fn.getString("name");
                    JSONObject fargs = new JSONObject(fn.optString("arguments", "{}"));
                    String toolOut = executeTool(fname, fargs);
                    messages.put(new JSONObject()
                            .put("role", "tool")
                            .put("tool_call_id", id)
                            .put("content", toolOut));
                }
            }
        }
        if (stopRequested.get()) {
            appendAssistantMessage("⏹ Stopped by user.");
        }
    }

    private String executeTool(String name, JSONObject args) {
        updateStatus("⚙ " + name + "...");
        try {
            File ws = new File(callbacks.getWorkspaceDir());
            if (!ws.exists()) ws.mkdirs();

            switch (name) {
                case "create_folder": {
                    String path = args.optString("path", "");
                    File dir = resolveSafe(ws, path);
                    if (dir == null) return "Error: Path must be inside workspace.";
                    boolean ok = dir.exists() || dir.mkdirs();
                    mainHandler.post(callbacks::refreshExplorer);
                    appendToolBubble("📁 create_folder: " + path + (ok ? " ✓" : " ✗"));
                    return ok ? "Folder created: " + dir.getAbsolutePath() : "Failed to create folder";
                }
                case "write_file": {
                    String path = args.optString("path", "");
                    String content = args.optString("content", "");
                    File f = resolveSafe(ws, path);
                    if (f == null) return "Error: Path must be inside workspace.";
                    if (f.getParentFile() != null && !f.getParentFile().exists()) f.getParentFile().mkdirs();
                    try (FileWriter fw = new FileWriter(f)) {
                        fw.write(content);
                    }
                    mainHandler.post(() -> {
                        callbacks.refreshExplorer();
                        callbacks.openFileInEditor(f);
                    });
                    appendToolBubble("📄 write_file: " + path + " (" + content.length() + " chars)");
                    return "Saved file: " + f.getAbsolutePath();
                }
                case "read_file": {
                    String path = args.optString("path", "");
                    File f = resolveSafe(ws, path);
                    if (f == null || !f.exists()) return "Error: File not found: " + path;
                    StringBuilder sb = new StringBuilder();
                    try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = br.readLine()) != null) sb.append(line).append("\n");
                    }
                    String txt = sb.toString();
                    return txt.length() > 8000 ? txt.substring(0, 8000) + "\n...[truncated]" : txt;
                }
                case "list_files": {
                    String path = args.optString("path", "");
                    File dir = path.isEmpty() ? ws : resolveSafe(ws, path);
                    if (dir == null || !dir.exists()) return "Directory not found";
                    File[] files = dir.listFiles();
                    if (files == null || files.length == 0) return "(empty)";
                    StringBuilder sb = new StringBuilder();
                    for (File f : files) {
                        sb.append(f.isDirectory() ? "[DIR] " : "[FILE] ").append(f.getName()).append("\n");
                    }
                    return sb.toString();
                }
                case "delete_file": {
                    String path = args.optString("path", "");
                    File f = resolveSafe(ws, path);
                    if (f == null || !f.exists()) return "Error: File not found: " + path;
                    if (f.equals(ws)) return "Error: Cannot delete workspace root.";
                    boolean deleted = deleteRecursively(f);
                    mainHandler.post(() -> {
                        callbacks.refreshExplorer();
                        if (deleted) callbacks.closeFileInEditor(f);
                    });
                    appendToolBubble("🗑 delete_file: " + path + (deleted ? " ✓" : " ✗"));
                    return deleted ? "Deleted: " + path : "Failed to delete: " + path;
                }
                case "run_project_file": {
                    String path = args.optString("path", "");
                    File f = resolveSafe(ws, path);
                    if (f == null || !f.exists() || f.isDirectory()) return "Error: File not found: " + path;
                    String fName = f.getName();
                    String lower = fName.toLowerCase(java.util.Locale.ROOT);
                    if (lower.endsWith(".html") || lower.endsWith(".htm")) {
                        mainHandler.post(() -> callbacks.openWebPreview(f));
                        String audit = auditHtmlResponsiveness(f);
                        appendToolBubble(">_ AI Terminal\n$ preview :8080/" + fName + "\n" + audit + "\n[Exit code 0]");
                        return "Opened Live Web Preview (:8080) for " + fName + ".\n" + audit;
                    }
                    String linuxErr = ensureLinuxReady();
                    if (linuxErr != null) return linuxErr;

                    com.rajkumar.codereditor.runner.RunManager rm = new com.rajkumar.codereditor.runner.RunManager();
                    if (!rm.isSupportedFile(fName)) {
                        return "Unsupported file extension: " + fName + " — use run_terminal.";
                    }
                    com.rajkumar.codereditor.runner.LanguageRunner runner = rm.getRunnerForFile(fName);
                    if (runner == null) return "No built-in runner for " + fName + " — use run_terminal.";

                    String langName = runner.getLanguageName();
                    String missingPkg = resolveToolchainKey(langName);
                    if (missingPkg != null && !ToolchainInstaller.isToolchainInstalled(context, missingPkg)) {
                        String installRes = installToolchainSync(missingPkg);
                        if (installRes.startsWith("Install failed:")) return installRes;
                    }

                    String baseName = fName.contains(".") ? fName.substring(0, fName.lastIndexOf('.')) : fName;
                    String outBin = "$HOME/.bin_cache/" + baseName + ".out";
                    if ("Java".equalsIgnoreCase(langName)) {
                        String javaSrc = readFileText(f);
                        java.util.regex.Matcher jm = java.util.regex.Pattern.compile("public\\s+class\\s+([A-Za-z0-9_]+)").matcher(javaSrc);
                        if (!jm.find()) {
                            jm = java.util.regex.Pattern.compile("class\\s+([A-Za-z0-9_]+)").matcher(javaSrc);
                            if (jm.find()) outBin = "$HOME/.bin_cache/" + jm.group(1) + ".out";
                        } else {
                            outBin = "$HOME/.bin_cache/" + jm.group(1) + ".out";
                        }
                    }
                    String compileCmd = runner.getCompileCommand(fName, outBin);
                    String runCmd = runner.getRunCommand(compileCmd != null ? outBin : fName);
                    String fullRun = (compileCmd != null ? compileCmd + " && " + runCmd : runCmd);
                    String workDir = f.getParentFile() != null ? f.getParentFile().getAbsolutePath() : ws.getAbsolutePath();
                    if (!confirmAiExecution("🛡 Allow AI to Run Project File?",
                            "The AI Assistant wants to run " + fName + " (" + langName + "):\n\n$ " + fullRun)) {
                        appendToolBubble("⛔ Denied run_project_file: " + fName);
                        return "DENIED BY USER: The user declined to run " + fName + ".";
                    }
                    return executeInAiTerminal(fullRun, workDir, fName + " (" + langName + ")");
                }
                case "install_toolchain": {
                    String linuxErr = ensureLinuxReady();
                    if (linuxErr != null) return linuxErr;
                    String target = args.optString("target", "");
                    if (ToolchainInstaller.isToolchainInstalled(context, target)) {
                        return "Already installed: " + target;
                    }
                    updateStatus("⬇ Installing " + target + "...");
                    appendToolBubble("⬇ Installing toolchain: " + target + "...");
                    final String[] resultMsg = {""};
                    final Object lock = new Object();
                    ToolchainInstaller.install(context, target, new ToolchainInstaller.InstallCallback() {
                        @Override public void onProgress(String status, int pct) {
                            updateStatus("⬇ " + target + " (" + pct + "%)");
                        }
                        @Override public void onSuccess(String t, String disp) {
                            synchronized (lock) { resultMsg[0] = "Installed " + disp; lock.notifyAll(); }
                        }
                        @Override public void onError(String t, String err) {
                            synchronized (lock) { resultMsg[0] = "Install failed: " + err; lock.notifyAll(); }
                        }
                    });
                    synchronized (lock) {
                        if (resultMsg[0].isEmpty()) lock.wait(180_000);
                    }
                    return resultMsg[0];
                }
                case "run_terminal": {
                    String cmd = args.optString("command", "");
                    if (isLocalWebServerCommand(cmd)) {
                        File idx = new File(ws, "index.html");
                        if (idx.exists()) {
                            mainHandler.post(() -> callbacks.openWebPreview(idx));
                            String audit = auditHtmlResponsiveness(idx);
                            appendToolBubble(">_ AI Terminal\n$ " + cmd + " -> [Auto-routed to :8080 Web Sandbox]\n" + audit + "\n[Exit code 0]");
                            return "Opened Live Web Preview (:8080 Offline Web Sandbox) for index.html.\n" + audit;
                        }
                    }
                    String blockReason = validateTerminalCommand(cmd);
                    if (blockReason != null) {
                        appendToolBubble("🛡 Blocked unsafe command: " + blockReason);
                        return "SECURITY BLOCKED: " + blockReason + " You can only compile, run, and manage files inside the project workspace (/home/projects) and $HOME/.bin_cache. Use install_toolchain for packages.";
                    }
                    boolean allowed = isSafeAutoRunCommand(cmd)
                            || confirmAiExecution("🛡 Allow AI Terminal Command?", "The AI Assistant wants to execute:\n\n$ " + cmd);
                    if (!allowed) {
                        appendToolBubble("⛔ Denied command: " + cmd);
                        return "DENIED BY USER: The user declined to run this terminal command.";
                    }
                    String linuxErr = ensureLinuxReady();
                    if (linuxErr != null) return linuxErr;
                    return executeInAiTerminal(cmd, ws.getAbsolutePath(), cmd);
                }
                case "open_web_preview": {
                    String path = args.optString("path", "index.html").trim();
                    if (path.isEmpty()) path = "index.html";
                    File target = resolveSafe(ws, path);
                    if (target == null) return "Error: Path must be inside workspace.";
                    if (target.isDirectory()) {
                        File idx = new File(target, "index.html");
                        if (idx.exists()) target = idx;
                    }
                    if (!target.exists()) {
                        File fallback = new File(ws, "index.html");
                        if (fallback.exists()) {
                            target = fallback;
                        } else {
                            return "Error: HTML file not found: " + path;
                        }
                    }
                    final File finalTarget = target;
                    mainHandler.post(() -> callbacks.openWebPreview(finalTarget));
                    appendToolBubble("🌐 Opened Live Web Preview: " + finalTarget.getName());
                    return "Opened Live Web Preview (:8080 Offline Web Sandbox) for " + finalTarget.getName();
                }
                case "open_in_browser": {
                    String url = args.optString("url", "http://localhost:8080");
                    if (url.contains("localhost") || url.contains("127.0.0.1")) {
                        File idx = new File(ws, "index.html");
                        if (idx.exists()) {
                            mainHandler.post(() -> callbacks.openWebPreview(idx));
                            appendToolBubble("🌐 Opened Live Web Preview: index.html");
                            return "Opened Live Web Preview (:8080) for index.html";
                        }
                    }
                    mainHandler.post(() -> callbacks.openUrlInBrowser(url));
                    appendToolBubble("🌐 Opened in Browser: " + url);
                    return "Opened in Browser: " + url;
                }
                default:
                    return "Unknown tool: " + name;
            }
        } catch (Exception e) {
            return "Tool Error: " + e.getMessage();
        }
    }

    private String installToolchainSync(String target) throws Exception {
        if (ToolchainInstaller.isToolchainInstalled(context, target)) {
            return "Already installed: " + target;
        }
        updateStatus("⬇ Installing " + target + "...");
        appendToolBubble("⬇ Installing toolchain: " + target + "...");
        final String[] resultMsg = {""};
        final Object lock = new Object();
        ToolchainInstaller.install(context, target, new ToolchainInstaller.InstallCallback() {
            @Override public void onProgress(String status, int pct) {
                updateStatus("⬇ " + target + " (" + pct + "%)");
            }
            @Override public void onSuccess(String t, String disp) {
                synchronized (lock) { resultMsg[0] = "Installed " + disp; lock.notifyAll(); }
            }
            @Override public void onError(String t, String err) {
                synchronized (lock) { resultMsg[0] = "Install failed: " + err; lock.notifyAll(); }
            }
        });
        synchronized (lock) {
            if (resultMsg[0].isEmpty()) lock.wait(180_000);
        }
        return resultMsg[0];
    }

    private String resolveToolchainKey(String langName) {
        if (langName == null) return null;
        String l = langName.toLowerCase(java.util.Locale.ROOT);
        if (l.equals("c") || l.equals("c++")) return "c_cpp";
        if (l.contains("python")) return "python";
        if (l.equals("java")) return "java";
        if (l.equals("rust")) return "rust";
        if (l.equals("go") || l.equals("golang")) return "go";
        if (l.equals("javascript") || l.contains("node")) return "nodejs";
        if (l.equals("kotlin")) return "kotlin";
        if (l.equals("dart")) return "dart";
        if (l.equals("swift")) return "swift";
        if (l.equals("php")) return "php";
        if (l.equals("ruby")) return "ruby";
        if (l.equals("lua")) return "lua";
        if (l.equals("c#")) return "mono";
        if (l.equals("perl")) return "perl";
        if (l.equals("zig")) return "zig";
        if (l.equals("deno")) return "deno";
        if (l.equals("bun")) return "bun";
        if (l.equals("octave")) return "octave";
        return null;
    }

    private String readFileText(File f) {
        try {
            return new String(java.nio.file.Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    private String ensureLinuxReady() {
        if (com.rajkumar.codereditor.terminal.TermuxBootstrapInstaller.isInstalled(context)) {
            return null;
        }
        updateStatus("⬇ Installing Linux Environment...");
        appendToolBubble("⚡ Linux environment missing — auto-installing...");
        final String[] errHolder = {null};
        java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
        com.rajkumar.codereditor.terminal.TermuxBootstrapInstaller.install(context,
                new com.rajkumar.codereditor.terminal.TermuxBootstrapInstaller.InstallCallback() {
                    @Override
                    public void onProgress(String status, int percentage) {
                        updateStatus("⬇ Linux (" + percentage + "%): " + status);
                    }

                    @Override
                    public void onSuccess() {
                        if (termuxEnv != null) termuxEnv.clearAptLocks();
                        appendToolBubble("✅ Linux Environment installed!");
                        latch.countDown();
                    }

                    @Override
                    public void onError(String error) {
                        errHolder[0] = "Error: Failed to auto-install Linux environment: " + error;
                        appendToolBubble("✗ Linux install failed: " + error);
                        latch.countDown();
                    }
                });
        try {
            boolean done = latch.await(5, TimeUnit.MINUTES);
            if (!done) {
                return "Error: Linux environment installation timed out.";
            }
        } catch (InterruptedException e) {
            return "Error: Linux installation interrupted.";
        }
        return errHolder[0];
    }

    private String executeInAiTerminal(String cmd, String workDir, String label) throws Exception {
        updateStatus("▶ " + (label.length() > 38 ? label.substring(0, 38) + "..." : label));
        String wrapped = termuxEnv.wrapWithProot(cmd, workDir);
        ProcessBuilder pb = new ProcessBuilder("/system/bin/sh", "-c", wrapped);
        pb.redirectErrorStream(true);
        Map<String, String> env = pb.environment();
        env.putAll(termuxEnv.getEnvironment());
        Process p = pb.start();
        final StringBuilder out = new StringBuilder();
        final int MAX_READ_CHARS = 200 * 1024;
        final boolean[] capped = new boolean[]{false};
        Thread reader = new Thread(() -> {
            try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String l;
                while ((l = br.readLine()) != null) {
                    synchronized (out) {
                        if (out.length() + l.length() < MAX_READ_CHARS) {
                            out.append(l).append("\n");
                        } else {
                            capped[0] = true;
                            break;
                        }
                    }
                }
            } catch (Exception ignored) {}
        }, "AiTerminalReader");
        reader.setDaemon(true);
        reader.start();

        boolean finished = p.waitFor(45, TimeUnit.SECONDS);
        if (!finished) {
            p.destroyForcibly();
            try { p.getInputStream().close(); } catch (Exception ignored) {}
            try { p.getOutputStream().close(); } catch (Exception ignored) {}
            reader.join(1500);
            String partial;
            synchronized (out) { partial = out.toString().trim(); }
            appendToolBubble(">_ AI Terminal\n$ " + label + "\n⏱ Timed out after 45s.");
            return "✗ Command timed out after 45s.\nPartial Output:\n" + partial;
        }
        reader.join(2000);
        int exit = p.exitValue();
        String outputStr;
        synchronized (out) { outputStr = out.toString().trim(); }
        if (capped[0]) outputStr += "\n...[output capped at 200KB]";
        if (outputStr.length() > 4000) outputStr = outputStr.substring(0, 4000) + "\n...[truncated]";
        String cleanBox = outputStr.replaceAll("\\u001B\\[[0-9;]*[A-Za-z]", "");
        String boxPreview = cleanBox.length() > 1200 ? cleanBox.substring(0, 1200) + "\n...[truncated]" : cleanBox;
        appendToolBubble(">_ AI Terminal\n$ " + label + "\n" + (boxPreview.isEmpty() ? "(no output)" : boxPreview) + "\n[Exit code " + exit + "]");
        final String termLog = "\n$ " + label + "\n" + outputStr + "\n[Exit code " + exit + "]\n";
        mainHandler.post(() -> {
            if (callbacks.getTerminalView() != null) callbacks.getTerminalView().appendOutput(termLog);
        });
        return "Exit code: " + exit + "\nOutput:\n" + outputStr;
    }

    private boolean isLocalWebServerCommand(String cmd) {
        if (cmd == null) return false;
        String norm = cmd.toLowerCase(java.util.Locale.ROOT);
        return norm.contains("http.server") || norm.contains("simplehttpserver")
                || norm.contains("php -s") || norm.contains("live-server") || norm.contains("npx serve");
    }

    private boolean deleteRecursively(File f) {
        if (f.isDirectory()) {
            File[] children = f.listFiles();
            if (children != null) {
                for (File c : children) deleteRecursively(c);
            }
        }
        return f.delete();
    }

    private String auditHtmlResponsiveness(File htmlFile) {
        try {
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(htmlFile), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) sb.append(line).append("\n");
            }
            String html = sb.toString().toLowerCase(java.util.Locale.ROOT);
            boolean hasViewport = html.contains("name=\"viewport\"") || html.contains("name='viewport'");
            boolean hasMediaOrFlex = html.contains("@media") || html.contains("flex") || html.contains("grid");
            File dir = htmlFile.getParentFile();
            if (dir != null) {
                File css = new File(dir, "style.css");
                if (css.exists()) {
                    StringBuilder csb = new StringBuilder();
                    try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(css), StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = br.readLine()) != null) csb.append(line).append("\n");
                    }
                    String cssTxt = csb.toString().toLowerCase(java.util.Locale.ROOT);
                    if (cssTxt.contains("@media") || cssTxt.contains("flex") || cssTxt.contains("grid")) {
                        hasMediaOrFlex = true;
                    }
                }
            }
            return "Web Audit: viewport_meta=" + (hasViewport ? "OK" : "MISSING (add <meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">)")
                    + ", responsive_layout=" + (hasMediaOrFlex ? "OK" : "CHECK (consider flex/grid/@media)");
        } catch (Exception e) {
            return "Web Audit: OK";
        }
    }

    private boolean confirmAiExecution(String title, String message) throws InterruptedException {
        final boolean[] allowed = new boolean[]{false};
        java.util.concurrent.CountDownLatch confirmLatch = new java.util.concurrent.CountDownLatch(1);
        mainHandler.post(() -> new AlertDialog.Builder(context)
                .setTitle(title)
                .setMessage(message)
                .setCancelable(false)
                .setPositiveButton("Allow once", (d, w) -> {
                    allowed[0] = true;
                    confirmLatch.countDown();
                })
                .setNegativeButton("Deny", (d, w) -> {
                    allowed[0] = false;
                    confirmLatch.countDown();
                })
                .show());
        confirmLatch.await();
        return allowed[0];
    }

    private boolean isSafeAutoRunCommand(String cmd) {
        if (cmd == null) return false;
        String norm = cmd.toLowerCase(java.util.Locale.ROOT).trim();
        // Reject any shell chaining, redirection, or command substitution
        if (norm.contains(";") || norm.contains("|") || norm.contains("&")
                || norm.contains(">") || norm.contains("<") || norm.contains("`")
                || norm.contains("$(") || norm.contains("\n") || norm.contains("\r")) {
            return false;
        }
        // Only strictly read-only workspace inspection commands auto-run without prompt
        String[] readOnlyPrefixes = {"ls", "pwd", "git status", "git log"};
        for (String p : readOnlyPrefixes) {
            if (norm.equals(p) || norm.startsWith(p + " ")) return true;
        }
        return false;
    }

    private String validateTerminalCommand(String cmd) {
        if (cmd == null || cmd.trim().isEmpty()) return "Empty command";
        String norm = cmd.toLowerCase(java.util.Locale.ROOT).replaceAll("\\s+", " ").trim();

        // 1. Block access to Android app internal storage, prefs, keystores, or system partitions
        String[] forbiddenPaths = {"/data/data", "shared_prefs", "ai_chats", "termcode_ai_secure_prefs",
                ".jks", "keystore", "/system", "/vendor", "/sbin", "/proc/", "/sys/", "/dev/block"};
        for (String fp : forbiddenPaths) {
            if (norm.contains(fp)) return "Protected app/system path access is blocked (" + fp + ").";
        }

        // 2. Block fork bombs, process killers, privilege escalation, and remote piped scripts
        if (norm.contains(":(){") || norm.contains("pkill") || norm.contains("killall")
                || norm.contains("kill -9") || norm.startsWith("su ") || norm.contains(" sudo ")
                || norm.contains("mkfs") || norm.contains("dd if=")) {
            return "System/process control command is blocked for app safety.";
        }
        if (norm.matches(".*\\b(curl|wget)\\b.*\\|\\s*(sh|bash|zsh|fish|python).*")) {
            return "Piping remote scripts directly into a shell is blocked.";
        }
        if (norm.matches(".*\\b(pkg|apt|apt-get|dpkg)\\s+(remove|uninstall|purge|-r|--remove)\\b.*")) {
            return "Removing installed system packages via AI terminal is blocked.";
        }

        // 3. Block mutating/destructive commands targeting $PREFIX or Linux system directories
        String stripped = norm.replace("2>/dev/null", "").replace(">/dev/null", "");
        boolean hasSysDir = stripped.contains("/usr") || stripped.contains("$prefix")
                || stripped.contains("${prefix}") || stripped.contains("/etc/")
                || stripped.contains("/var/") || stripped.contains("/lib/")
                || stripped.contains("/bin/") || stripped.contains("/opt/");
        boolean hasMutator = stripped.matches(".*\\b(rm|rmdir|mv|cp|ln|chmod|chown|truncate|tee|sed -i)\\b.*")
                || stripped.contains(" > ") || stripped.contains(" >> ");
        if (hasSysDir && hasMutator) {
            // Allow only read-only safe chmod 755 on known compiler dirs if needed by runners
            boolean safeChmod = stripped.startsWith("chmod -r 755")
                    && (stripped.contains("lib/go") || stripped.contains("opt/kotlin")
                        || stripped.contains("lib/jvm") || stripped.contains("lib/dotnet")
                        || stripped.contains("lib/powershell"))
                    && !stripped.contains("rm ") && !stripped.contains("mv ");
            if (!safeChmod) {
                return "Modifying or deleting files inside $PREFIX / /usr is blocked. Only workspace (/home) and $HOME/.bin_cache are writable.";
            }
        }
        return null;
    }

    private File resolveSafe(File ws, String relPath) {
        if (relPath == null || relPath.trim().isEmpty()) return ws;
        File f = new File(relPath.startsWith("/") ? relPath : new File(ws, relPath).getAbsolutePath());
        try {
            String wsCanon = ws.getCanonicalPath();
            String fCanon = f.getCanonicalPath();
            if (fCanon.equals(wsCanon) || fCanon.startsWith(wsCanon + File.separator)) return f;
        } catch (Exception ignored) {}
        return null;
    }

    private void appendAssistantMessage(String text) {
        synchronized (currentSession.messages) {
            currentSession.messages.add(new AiChatStore.ChatMessage("assistant", text, System.currentTimeMillis()));
            chatStore.saveSession(currentSession);
        }
        mainHandler.post(this::renderMessages);
    }

    private void appendToolBubble(String text) {
        synchronized (currentSession.messages) {
            currentSession.messages.add(new AiChatStore.ChatMessage("tool", text, System.currentTimeMillis()));
            chatStore.saveSession(currentSession);
        }
        mainHandler.post(this::renderMessages);
    }

    private void renderMessages() {
        binding.llAiMessages.removeAllViews();
        List<AiChatStore.ChatMessage> snapshot = new ArrayList<>();
        if (currentSession != null) {
            synchronized (currentSession.messages) {
                snapshot.addAll(currentSession.messages);
            }
        }
        if (currentSession == null || snapshot.isEmpty()) {
            LinearLayout card = new LinearLayout(context);
            card.setOrientation(LinearLayout.VERTICAL);
            int p = (int) (12 * context.getResources().getDisplayMetrics().density);
            card.setPadding(p, p, p, p);
            android.graphics.drawable.GradientDrawable cardBg = new android.graphics.drawable.GradientDrawable();
            cardBg.setColor(Color.parseColor("#21252B"));
            cardBg.setCornerRadius(10 * context.getResources().getDisplayMetrics().density);
            cardBg.setStroke((int) context.getResources().getDisplayMetrics().density, Color.parseColor("#2A2E39"));
            card.setBackground(cardBg);

            TextView role = new TextView(context);
            role.setText("CodeEditor AI");
            role.setTextColor(Color.parseColor("#7AA2F7"));
            role.setTextSize(12f);
            role.setTypeface(null, Typeface.BOLD);
            card.addView(role);

            TextView sub = new TextView(context);
            sub.setText("Ask me to refactor, explain code, attach files/screenshots, or generate code in your active project.");
            sub.setTextColor(Color.parseColor("#ABB2BF"));
            sub.setTextSize(12.5f);
            sub.setPadding(0, (int) (4 * context.getResources().getDisplayMetrics().density), 0, 0);
            card.addView(sub);

            binding.llAiMessages.addView(card);
            return;
        }
        float d = context.getResources().getDisplayMetrics().density;
        for (AiChatStore.ChatMessage m : snapshot) {
            LinearLayout bubble = new LinearLayout(context);
            bubble.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = (int) (8 * d);
            int pH = (int) (12 * d);
            int pV = (int) (9 * d);
            bubble.setPadding(pH, pV, pH, pV);

            android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
            bg.setCornerRadius(10 * d);

            TextView roleTv = new TextView(context);
            roleTv.setTextSize(11f);
            roleTv.setTypeface(null, Typeface.BOLD);

            TextView tv = new TextView(context);
            tv.setText(m.text);
            tv.setTextIsSelectable(true);

            if ("user".equals(m.role)) {
                bg.setColor(Color.parseColor("#232732"));
                bg.setStroke((int) d, Color.parseColor("#3B82F6"));
                roleTv.setText("You");
                roleTv.setTextColor(Color.parseColor("#7AA2F7"));
                tv.setTextColor(Color.parseColor("#E6EDF3"));
                tv.setTextSize(13f);
                lp.leftMargin = (int) (32 * d);
            } else if ("tool".equals(m.role)) {
                boolean isTermBox = m.text != null && m.text.startsWith(">_ AI Terminal");
                boolean termFailed = isTermBox && !m.text.contains("[Exit code 0]");
                bg.setColor(Color.parseColor(isTermBox ? "#0D1117" : "#16181E"));
                bg.setStroke((int) d, Color.parseColor(isTermBox ? (termFailed ? "#7F1D1D" : "#1F4D2E") : "#2A2E39"));
                roleTv.setText(isTermBox ? (termFailed ? ">_ AI Terminal • Error" : ">_ AI Terminal • Exit 0") : "Tool");
                roleTv.setTextColor(Color.parseColor(isTermBox ? (termFailed ? "#F87171" : "#4ADE80") : "#6EE7B7"));
                tv.setText(isTermBox ? m.text.substring(">_ AI Terminal".length()).trim() : m.text);
                tv.setTextColor(Color.parseColor(isTermBox ? "#E6EDF3" : "#ABB2BF"));
                tv.setTypeface(Typeface.MONOSPACE);
                tv.setTextSize(11f);
            } else {
                bg.setColor(Color.parseColor("#21252B"));
                bg.setStroke((int) d, Color.parseColor("#2A2E39"));
                roleTv.setText("CodeEditor AI");
                roleTv.setTextColor(Color.parseColor("#6EE7B7"));
                tv.setTextColor(Color.parseColor("#E6EDF3"));
                tv.setTextSize(12.5f);
                lp.rightMargin = (int) (16 * d);
            }
            bubble.setBackground(bg);
            bubble.addView(roleTv);
            bubble.addView(tv);
            bubble.setLayoutParams(lp);
            binding.llAiMessages.addView(bubble);
        }
        binding.svAiChat.post(() -> binding.svAiChat.fullScroll(View.FOCUS_DOWN));
    }

    private void updateStatus(String msg) {
        mainHandler.post(() -> binding.tvAiRunningStatus.setText(msg));
    }

    private String buildSystemPrompt() {
        return "You are the embedded AI Coding Agent inside CodeEditor IDE (Android aarch64 Termux Linux userland).\n"
                + "Workspace directory: " + callbacks.getWorkspaceDir() + " (mapped to /home/projects/... in PRoot).\n"
                + "Supported 43 offline languages & targets for install_toolchain/pkg install:\n"
                + "c_cpp (C/C++ clang/clang++), python, java, nodejs (JS), deno (TS), bun, go, rust, kotlin, csharp (mono), php, ruby, lua, perl, dart, zig, prolog (swipl), nasm, tcl, elixir (elixir/erl), groovy, racket, nim, crystal, fortran (lfortran), gawk, swift, ldc (ldc2), scala (dotty), gleam, valac, gnucobol, guile, sbcl, gforth, powershell, zsh, fish, octave.\n"
                + "CRITICAL WORKFLOW & RUN RULES:\n"
                + "1. NATURAL WRITE-FIRST FLOW: For any coding task (C, C++, Java, Python, Go, Rust, etc.), FIRST write the code file using `write_file`. Do NOT call `install_toolchain` before writing the file.\n"
                + "2. AUTO-DETECT & RUN: After writing the file, ALWAYS call `run_project_file(path)`. It automatically checks whether the Linux environment and required language toolchain are installed, auto-installs any missing package if needed, compiles & runs your file in the AI Terminal, and returns the live output.\n"
                + "3. VERIFY & FIX: Verify the output and exit code from `run_project_file`. Only edit and re-run if there is a compile/runtime error. Use `install_toolchain(target)` manually ONLY if `run_terminal` needs an extra tool.\n"
                + "4. WEBSITES: To build and preview an HTML/CSS/JS website, write the files with `write_file` and ALWAYS call `open_web_preview(path)` (never start python/node HTTP servers in `run_terminal`).\n"
                + "- Go: `chmod -R 755 \"$PREFIX/lib/go\" 2>/dev/null; mkdir -p \"$HOME/.bin_cache/go-build\" \"$HOME/.bin_cache/go-tmp\" && GOCACHE=\"$HOME/.bin_cache/go-build\" GOTMPDIR=\"$HOME/.bin_cache/go-tmp\" go build -o \"$HOME/.bin_cache/go_out\" main.go && chmod +x \"$HOME/.bin_cache/go_out\" && \"$HOME/.bin_cache/go_out\"`\n"
                + "- PHP: `export LD_LIBRARY_PATH=\"$PREFIX/lib:$LD_LIBRARY_PATH\" && php main.php`\n"
                + "- Kotlin: `chmod -R 755 \"$PREFIX/opt/kotlin\" \"$PREFIX/lib/jvm\" 2>/dev/null; mkdir -p \"$HOME/.bin_cache\" && java -Djansi.graceful=true -Dkotlin.colors.enabled=false -jar \"$PREFIX/opt/kotlin/lib/kotlin-compiler.jar\" main.kt -include-runtime -d \"$HOME/.bin_cache/app.jar\" && java -jar \"$HOME/.bin_cache/app.jar\"`\n"
                + "- Dart: `export PATH=\"$PREFIX/lib/dart-sdk/bin:$PATH\" && dart run main.dart`\n"
                + "- Swift: `export LD_LIBRARY_PATH=\"$PREFIX/lib:$PREFIX/opt/ndk-multilib/aarch64-linux-android/lib:$PREFIX/lib/swift/android:$PREFIX/lib/swift/host:$PREFIX/lib/swift/host/compiler:$LD_LIBRARY_PATH\" && mkdir -p \"$HOME/.bin_cache\" && swiftc -L \"$PREFIX/opt/ndk-multilib/aarch64-linux-android/lib\" -L \"$PREFIX/lib/swift/android\" main.swift -o \"$HOME/.bin_cache/swift_out\" && chmod +x \"$HOME/.bin_cache/swift_out\" && \"$HOME/.bin_cache/swift_out\"`\n"
                + "Capabilities: create_folder, write_file, read_file, delete_file, list_files, install_toolchain, run_project_file, run_terminal, open_web_preview, open_in_browser.\n";
    }

    private JSONArray buildGeminiHistory() throws Exception {
        JSONArray arr = new JSONArray();
        List<AiChatStore.ChatMessage> snapshot;
        synchronized (currentSession.messages) {
            snapshot = new ArrayList<>(currentSession.messages);
        }
        for (AiChatStore.ChatMessage m : snapshot) {
            if ("tool".equals(m.role)) continue;
            String role = "user".equals(m.role) ? "user" : "model";
            arr.put(new JSONObject().put("role", role).put("parts", new JSONArray().put(new JSONObject().put("text", m.text))));
        }
        return arr;
    }

    private JSONArray buildOpenAiHistory() throws Exception {
        JSONArray arr = new JSONArray();
        arr.put(new JSONObject().put("role", "system").put("content", buildSystemPrompt()));
        List<AiChatStore.ChatMessage> snapshot;
        synchronized (currentSession.messages) {
            snapshot = new ArrayList<>(currentSession.messages);
        }
        for (AiChatStore.ChatMessage m : snapshot) {
            if ("tool".equals(m.role)) continue;
            arr.put(new JSONObject().put("role", "user".equals(m.role) ? "user" : "assistant").put("content", m.text));
        }
        return arr;
    }

    private JSONArray buildGeminiTools() throws Exception {
        JSONArray decls = new JSONArray();
        decls.put(toolDecl("create_folder", "Create a folder inside workspace", prop1("path", "Relative folder path")));
        decls.put(toolDecl("write_file", "Create or overwrite a file in workspace", prop2("path", "Relative file path", "content", "File contents")));
        decls.put(toolDecl("read_file", "Read a file in workspace", prop1("path", "Relative file path")));
        decls.put(toolDecl("list_files", "List files and folders in workspace", prop1("path", "Relative path (empty for root)")));
        decls.put(toolDecl("delete_file", "Delete a file or folder inside workspace", prop1("path", "Relative file/folder path")));
        decls.put(toolDecl("run_project_file", "Compile and run a workspace file (C, C++, Java, Python, HTML, etc.) using the IDE runner", prop1("path", "Relative file path e.g. main.cpp or index.html")));
        decls.put(toolDecl("install_toolchain", "Install a compiler/language toolchain from CDN", prop1("target", "Toolchain key e.g. python, c_cpp, swift, octave")));
        decls.put(toolDecl("run_terminal", "Run a shell/compiler command in Termux PRoot and return stdout/stderr/exit code", prop1("command", "Shell command to execute")));
        decls.put(toolDecl("open_web_preview", "Open an HTML/CSS/JS website in the built-in :8080 Offline Web Sandbox Preview", prop1("path", "Relative path to HTML file (e.g. index.html or site/index.html)")));
        decls.put(toolDecl("open_in_browser", "Open an external https URL in browser", prop1("url", "External URL")));
        return new JSONArray().put(new JSONObject().put("functionDeclarations", decls));
    }

    private JSONArray buildOpenAiTools() throws Exception {
        JSONArray gDecls = buildGeminiTools().getJSONObject(0).getJSONArray("functionDeclarations");
        JSONArray out = new JSONArray();
        for (int i = 0; i < gDecls.length(); i++) {
            out.put(new JSONObject().put("type", "function").put("function", gDecls.getJSONObject(i)));
        }
        return out;
    }

    private JSONObject toolDecl(String name, String desc, JSONObject params) throws Exception {
        return new JSONObject().put("name", name).put("description", desc).put("parameters", params);
    }

    private JSONObject prop1(String k, String d) throws Exception {
        return new JSONObject().put("type", "object")
                .put("properties", new JSONObject().put(k, new JSONObject().put("type", "string").put("description", d)))
                .put("required", new JSONArray().put(k));
    }

    private JSONObject prop2(String k1, String d1, String k2, String d2) throws Exception {
        return new JSONObject().put("type", "object")
                .put("properties", new JSONObject()
                        .put(k1, new JSONObject().put("type", "string").put("description", d1))
                        .put(k2, new JSONObject().put("type", "string").put("description", d2)))
                .put("required", new JSONArray().put(k1).put(k2));
    }

    private String baseUrlFor(String provider, String customUrl) {
        switch (provider) {
            case "groq": return "https://api.groq.com/openai/v1";
            case "openrouter": return "https://openrouter.ai/api/v1";
            case "custom": return customUrl.isEmpty() ? "http://localhost:11434/v1" : customUrl.replaceAll("/+$", "");
            default: return "https://api.openai.com/v1";
        }
    }

    private String defaultModelFor(String provider) {
        switch (provider) {
            case "groq": return "llama-3.3-70b-versatile";
            case "openrouter": return "google/gemini-2.0-flash-exp:free";
            case "openai": return "gpt-4o-mini";
            default: return "gemini-2.5-flash";
        }
    }

    private boolean isChatCapableModel(String id) {
        String l = id.toLowerCase(java.util.Locale.ROOT);
        String[] blocked = {"tts", "whisper", "audio", "image", "imagen", "veo", "dall-e",
                "embedding", "moderation", "robotics", "computer-use", "aqa", "bison", "gecko", "learnlm"};
        for (String b : blocked) {
            if (l.contains(b)) return false;
        }
        return true;
    }

    private void prioritizeCandidates(List<String> candidates) {
        java.util.Collections.sort(candidates, (a, b) -> Integer.compare(modelScore(b), modelScore(a)));
    }

    private int modelScore(String id) {
        String l = id.toLowerCase(java.util.Locale.ROOT);
        int score = 0;
        if (l.contains("flash")) score += 30;
        if (l.contains("3.8") || l.contains("3.5") || l.contains("4-") || l.contains("4o-mini")) score += 25;
        if (l.contains("1.5-flash") || l.contains("llama-3.3") || l.contains("deepseek")) score += 20;
        if (l.contains("pro")) score += 10;
        if (l.contains("lite")) score += 5;
        if (l.contains("preview") || l.contains("exp")) score -= 8;
        return score;
    }

    private int probeModelWorking(String provider, String apiKey, String customUrl, String model) {
        try {
            OkHttpClient probeClient = httpClient.newBuilder()
                    .connectTimeout(8, TimeUnit.SECONDS)
                    .readTimeout(10, TimeUnit.SECONDS)
                    .build();
            Request req;
            if ("gemini".equals(provider)) {
                String url = "https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent?key=" + apiKey;
                JSONObject payload = new JSONObject()
                        .put("contents", new JSONArray().put(new JSONObject()
                                .put("role", "user")
                                .put("parts", new JSONArray().put(new JSONObject().put("text", "hi")))))
                        .put("generationConfig", new JSONObject().put("maxOutputTokens", 1));
                req = new Request.Builder().url(url).post(RequestBody.create(payload.toString(), JSON_MT)).build();
            } else {
                String url = baseUrlFor(provider, customUrl) + "/chat/completions";
                JSONObject payload = new JSONObject()
                        .put("model", model)
                        .put("messages", new JSONArray().put(new JSONObject().put("role", "user").put("content", "hi")))
                        .put("max_tokens", 1);
                req = new Request.Builder().url(url)
                        .addHeader("Authorization", "Bearer " + com.rajkumar.codereditor.util.SecureTokenVault.sanitizeToken(apiKey))
                        .post(RequestBody.create(payload.toString(), JSON_MT)).build();
            }
            try (Response resp = probeClient.newCall(req).execute()) {
                return resp.code();
            }
        } catch (Exception e) {
            return -1;
        }
    }

    private String pickBestDefault(String provider, List<String> models) {
        for (String m : models) {
            if (m.contains("3.8-flash") || m.contains("3.5-flash") || m.contains("1.5-flash")
                    || m.contains("4o-mini") || m.contains("llama-3.3")) return m;
        }
        return models.isEmpty() ? defaultModelFor(provider) : models.get(0);
    }

    private boolean isQuotaOrRateLimit(int code, String body) {
        if (code == 429) return true;
        if (body == null) return false;
        String lower = body.toLowerCase(java.util.Locale.ROOT);
        return lower.contains("resource_exhausted")
                || lower.contains("insufficient_quota")
                || lower.contains("rate_limit")
                || lower.contains("quota")
                || lower.contains("exceeded");
    }

    private void handleApiHttpError(String providerName, int code, String body) {
        if (isQuotaOrRateLimit(code, body)) {
            appendAssistantMessage("⚠ API Quota / Rate Limit Hit (HTTP " + code + ")\n"
                    + "Aapki API key ki limit khatam ho chuki hai ya rate limit hit ho gayi hai.\n"
                    + "Model switch karein ya nayi API key dalein.\n\nDetails: " + trimErr(body));
            mainHandler.post(() -> new AlertDialog.Builder(context)
                    .setTitle("⚠ API Key Limit Hit")
                    .setMessage("Aapki " + providerName + " API key ki quota/rate limit khatam ho gayi hai (HTTP " + code + ").\n\nAap model switch kar sakte hain ya nayi API key dal sakte hain.")
                    .setPositiveButton("Change API Key", (d, w) -> showApiKeyDialog())
                    .setNeutralButton("Switch Model", (d, w) -> showModelPickerDialog())
                    .setNegativeButton("Dismiss", null)
                    .show());
        } else if (code == 503) {
            appendAssistantMessage("⏳ " + providerName + " Model Busy (503):\nYe model abhi high demand par hai. Header mein model pill par tap karke dusra verified model select karein.\n\nDetails: " + trimErr(body));
            mainHandler.post(() -> new AlertDialog.Builder(context)
                    .setTitle("⏳ Model Temporarily Busy (503)")
                    .setMessage("Is model par abhi high traffic hai. Aap dusra verified working model switch kar sakte hain.")
                    .setPositiveButton("Switch Model", (d, w) -> showModelPickerDialog())
                    .setNegativeButton("Dismiss", null)
                    .show());
        } else {
            appendAssistantMessage("✗ " + providerName + " Error (" + code + "):\n" + trimErr(body));
        }
    }

    private String trimErr(String s) {
        return s.length() > 500 ? s.substring(0, 500) + "..." : s;
    }
}
