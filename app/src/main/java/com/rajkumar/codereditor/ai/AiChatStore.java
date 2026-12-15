package com.rajkumar.codereditor.ai;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileWriter;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Local JSON persistence for AI chat sessions and full conversation memory.
 */
public class AiChatStore {

    public static class ChatMessage {
        public final String role; // "user", "assistant", "tool"
        public final String text;
        public final long timestamp;

        public ChatMessage(String role, String text, long timestamp) {
            this.role = role;
            this.text = text != null ? text : "";
            this.timestamp = timestamp;
        }
    }

    public static class ChatSession {
        public final String id;
        public String title;
        public long updatedAt;
        public final List<ChatMessage> messages = new ArrayList<>();

        public ChatSession(String id, String title, long updatedAt) {
            this.id = id;
            this.title = title;
            this.updatedAt = updatedAt;
        }
    }

    private final File storeDir;

    public AiChatStore(Context context) {
        this.storeDir = new File(context.getFilesDir(), "ai_chats");
        if (!storeDir.exists()) storeDir.mkdirs();
    }

    public ChatSession createSession(String title) {
        ChatSession s = new ChatSession(UUID.randomUUID().toString(), title != null ? title : "New Chat", System.currentTimeMillis());
        saveSession(s);
        return s;
    }

    public void saveSession(ChatSession s) {
        if (s == null) return;
        s.updatedAt = System.currentTimeMillis();
        try {
            JSONObject obj = new JSONObject();
            obj.put("id", s.id);
            obj.put("title", s.title);
            obj.put("updatedAt", s.updatedAt);
            JSONArray arr = new JSONArray();
            for (ChatMessage m : s.messages) {
                JSONObject mo = new JSONObject();
                mo.put("role", m.role);
                mo.put("text", m.text);
                mo.put("timestamp", m.timestamp);
                arr.put(mo);
            }
            obj.put("messages", arr);
            try (FileWriter fw = new FileWriter(new File(storeDir, s.id + ".json"))) {
                fw.write(obj.toString());
            }
        } catch (Exception ignored) {}
    }

    public List<ChatSession> listSessions() {
        List<ChatSession> list = new ArrayList<>();
        File[] files = storeDir.listFiles((dir, name) -> name.endsWith(".json"));
        if (files == null) return list;
        for (File f : files) {
            ChatSession s = loadFromFile(f);
            if (s != null) list.add(s);
        }
        Collections.sort(list, (a, b) -> Long.compare(b.updatedAt, a.updatedAt));
        return list;
    }

    public void deleteSession(String id) {
        if (id == null) return;
        File f = new File(storeDir, id + ".json");
        if (f.exists()) f.delete();
    }

    private ChatSession loadFromFile(File f) {
        try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            JSONObject obj = new JSONObject(sb.toString());
            ChatSession s = new ChatSession(
                    obj.getString("id"),
                    obj.optString("title", "New Chat"),
                    obj.optLong("updatedAt", f.lastModified()));
            JSONArray arr = obj.optJSONArray("messages");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject mo = arr.getJSONObject(i);
                    s.messages.add(new ChatMessage(
                            mo.optString("role", "user"),
                            mo.optString("text", ""),
                            mo.optLong("timestamp", 0L)));
                }
            }
            return s;
        } catch (Exception e) {
            return null;
        }
    }
}
