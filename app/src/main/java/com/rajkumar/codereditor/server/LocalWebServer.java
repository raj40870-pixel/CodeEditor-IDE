package com.rajkumar.codereditor.server;

import android.util.Log;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Built-in Zero-Dependency HTTP/1.1 Static Web Server running inside the IDE process.
 * Binds to 0.0.0.0 so both the In-App Browser and External Mobile Chrome (http://localhost:8080)
 * work instantaneously without needing external Python/Node binaries.
 */
public class LocalWebServer {

    private static final String TAG = "LocalWebServer";

    private volatile File documentRoot;
    private volatile int activePort = -1;
    private volatile boolean running = false;
    private ServerSocket serverSocket;
    private Thread acceptThread;
    private ExecutorService workerPool;

    public LocalWebServer(File initialRoot) {
        this.documentRoot = initialRoot;
    }

    public void setDocumentRoot(File root) {
        if (root != null) {
            this.documentRoot = root;
        }
    }

    public File getDocumentRoot() {
        return documentRoot;
    }

    public int getActivePort() {
        return activePort;
    }

    public boolean isRunning() {
        return running && serverSocket != null && !serverSocket.isClosed();
    }

    public synchronized int start(int preferredPort) throws IOException {
        if (isRunning()) {
            return activePort;
        }

        IOException lastEx = null;
        int[] candidatePorts = {preferredPort, 8080, 8081, 8088, 9090, 0};
        for (int port : candidatePorts) {
            try {
                ServerSocket ss = new ServerSocket(port, 50, InetAddress.getByName("127.0.0.1"));
                ss.setReuseAddress(true);
                this.serverSocket = ss;
                this.activePort = ss.getLocalPort();
                break;
            } catch (IOException e) {
                lastEx = e;
            }
        }
        if (this.serverSocket == null) {
            throw (lastEx != null ? lastEx : new IOException("Could not bind LocalWebServer port"));
        }

        this.running = true;
        this.workerPool = Executors.newCachedThreadPool();
        this.acceptThread = new Thread(() -> {
            while (running && serverSocket != null && !serverSocket.isClosed()) {
                try {
                    Socket client = serverSocket.accept();
                    workerPool.execute(() -> handleClient(client));
                } catch (IOException e) {
                    if (running) {
                        Log.w(TAG, "Accept error: " + e.getMessage());
                    }
                }
            }
        }, "CodeEditor-LocalWebServer");
        this.acceptThread.setDaemon(true);
        this.acceptThread.start();
        Log.i(TAG, "LocalWebServer started on 0.0.0.0:" + activePort);
        return activePort;
    }

    public synchronized void stop() {
        running = false;
        activePort = -1;
        if (serverSocket != null) {
            try {
                serverSocket.close();
            } catch (Exception ignored) {}
            serverSocket = null;
        }
        if (workerPool != null) {
            workerPool.shutdownNow();
            workerPool = null;
        }
    }

    private void handleClient(Socket socket) {
        try (Socket s = socket) {
            s.setSoTimeout(10000);
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
            OutputStream out = s.getOutputStream();

            String requestLine = reader.readLine();
            if (requestLine == null || requestLine.isEmpty()) return;

            // Consume HTTP headers cleanly
            String header;
            while ((header = reader.readLine()) != null && !header.isEmpty()) {
                // skip
            }

            String[] parts = requestLine.split(" ");
            String method = parts.length > 0 ? parts[0].toUpperCase(Locale.US) : "GET";
            String rawTarget = parts.length > 1 ? parts[1] : "/";

            if ("OPTIONS".equals(method)) {
                writeHeaders(out, 204, "text/plain; charset=utf-8", 0);
                out.flush();
                return;
            }

            int qIdx = rawTarget.indexOf('?');
            if (qIdx >= 0) {
                rawTarget = rawTarget.substring(0, qIdx);
            }
            String decodedPath = URLDecoder.decode(rawTarget, StandardCharsets.UTF_8.name());
            if (decodedPath.startsWith("/")) {
                decodedPath = decodedPath.substring(1);
            }

            // Block dotfiles and dot-directories (.env, .git, .ssh, etc.)
            for (String seg : decodedPath.split("/")) {
                if (seg.startsWith(".")) {
                    sendText(out, 403, "text/plain; charset=utf-8", "403 Forbidden");
                    return;
                }
            }

            File root = this.documentRoot;
            if (root == null || !root.exists()) {
                sendText(out, 404, "text/html; charset=utf-8",
                        "<h2>CodeEditor Server</h2><p>Active project directory does not exist.</p>");
                return;
            }

            File rootCanon = root.getCanonicalFile();
            File requested = decodedPath.isEmpty()
                    ? rootCanon
                    : new File(rootCanon, decodedPath).getCanonicalFile();

            // Path traversal security guard (require File.separator boundary)
            String rootPath = rootCanon.getPath();
            String reqPath = requested.getPath();
            if (!reqPath.equals(rootPath) && !reqPath.startsWith(rootPath + File.separator)) {
                sendText(out, 403, "text/plain; charset=utf-8", "403 Forbidden");
                return;
            }

            if (requested.isDirectory()) {
                File indexFile = findCaseInsensitiveIndex(requested);
                if (indexFile != null) {
                    requested = indexFile;
                } else {
                    sendText(out, 200, "text/html; charset=utf-8", buildDirectoryListingHtml(requested, decodedPath));
                    return;
                }
            } else if (!requested.exists()) {
                File matched = findCaseInsensitiveSibling(requested);
                if (matched != null) {
                    requested = matched;
                }
            }

            if (!requested.exists() || !requested.isFile()) {
                sendText(out, 404, "text/html; charset=utf-8",
                        "<html><body style='background:#181818;color:#eee;font-family:sans-serif;padding:24px'>"
                                + "<h3>404 Not Found</h3><p><code>/" + escapeHtml(decodedPath) + "</code> not found in project.</p>"
                                + "<p><a href='/' style='color:#5B9DF5'>Back to project root</a></p></body></html>");
                return;
            }

            byte[] data = readFileBytes(requested);
            String mime = detectMimeType(requested.getName());
            writeHeaders(out, 200, mime, data.length);
            if (!"HEAD".equals(method)) {
                out.write(data);
            }
            out.flush();
        } catch (Exception ignored) {}
    }

    private void writeHeaders(OutputStream out, int code, String contentType, long len) throws IOException {
        String statusText = code == 200 ? "OK" : (code == 204 ? "No Content" : (code == 404 ? "Not Found" : "Error"));
        String headers = "HTTP/1.1 " + code + " " + statusText + "\r\n"
                + "Content-Type: " + contentType + "\r\n"
                + "Content-Length: " + len + "\r\n"
                + "Access-Control-Allow-Methods: GET, POST, OPTIONS, HEAD\r\n"
                + "Cache-Control: no-store, no-cache, must-revalidate\r\n"
                + "Connection: close\r\n\r\n";
        out.write(headers.getBytes(StandardCharsets.UTF_8));
    }

    private void sendText(OutputStream out, int code, String mime, String text) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        writeHeaders(out, code, mime, bytes.length);
        out.write(bytes);
        out.flush();
    }

    private byte[] readFileBytes(File file) throws IOException {
        try (FileInputStream fis = new FileInputStream(file);
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[16384];
            int n;
            while ((n = fis.read(buf)) != -1) {
                bos.write(buf, 0, n);
            }
            return bos.toByteArray();
        }
    }

    private File findCaseInsensitiveIndex(File dir) {
        File[] files = dir.listFiles();
        if (files == null) return null;
        for (File f : files) {
            if (f.isFile() && f.getName().equalsIgnoreCase("index.html")) return f;
        }
        for (File f : files) {
            if (f.isFile() && f.getName().equalsIgnoreCase("index.htm")) return f;
        }
        return null;
    }

    private File findCaseInsensitiveSibling(File target) {
        File parent = target.getParentFile();
        if (parent == null || !parent.isDirectory()) return null;
        String wanted = target.getName();
        File[] files = parent.listFiles();
        if (files == null) return null;
        for (File f : files) {
            if (f.isFile() && f.getName().equalsIgnoreCase(wanted)) return f;
        }
        return null;
    }

    private boolean isWebListingVisible(File f) {
        if (f.isDirectory()) return !f.getName().startsWith(".");
        String l = f.getName().toLowerCase(Locale.US);
        return l.endsWith(".html") || l.endsWith(".htm") || l.endsWith(".css")
                || l.endsWith(".js") || l.endsWith(".mjs") || l.endsWith(".json")
                || l.endsWith(".svg") || l.endsWith(".png") || l.endsWith(".jpg");
    }

    private String buildDirectoryListingHtml(File dir, String relPath) {
        StringBuilder sb = new StringBuilder();
        sb.append("<!DOCTYPE html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<style>body{background:#181818;color:#e4e4e7;font-family:sans-serif;padding:20px;}"
                + "a{display:block;padding:10px 12px;margin:6px 0;background:#222228;color:#80D8FF;"
                + "text-decoration:none;border-radius:8px;font-family:monospace;}</style></head><body>");
        sb.append("<h3>Web Files (/").append(escapeHtml(relPath)).append(")</h3>");
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) {
                if (!isWebListingVisible(f)) continue;
                String name = f.getName() + (f.isDirectory() ? "/" : "");
                String href = (relPath.isEmpty() ? "" : "/" + relPath + "/") + name;
                if (!href.startsWith("/")) href = "/" + href;
                sb.append("<a href='").append(escapeHtml(href)).append("'>").append(escapeHtml(name)).append("</a>");
            }
        }
        sb.append("</body></html>");
        return sb.toString();
    }

    private static String escapeHtml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("'", "&#39;");
    }

    private static String detectMimeType(String name) {
        String l = name.toLowerCase(Locale.US);
        if (l.endsWith(".html") || l.endsWith(".htm")) return "text/html; charset=utf-8";
        if (l.endsWith(".css")) return "text/css; charset=utf-8";
        if (l.endsWith(".js") || l.endsWith(".mjs")) return "application/javascript; charset=utf-8";
        if (l.endsWith(".json")) return "application/json; charset=utf-8";
        if (l.endsWith(".svg")) return "image/svg+xml";
        if (l.endsWith(".png")) return "image/png";
        if (l.endsWith(".jpg") || l.endsWith(".jpeg")) return "image/jpeg";
        if (l.endsWith(".gif")) return "image/gif";
        if (l.endsWith(".webp")) return "image/webp";
        if (l.endsWith(".ico")) return "image/x-icon";
        if (l.endsWith(".wasm")) return "application/wasm";
        if (l.endsWith(".xml")) return "application/xml; charset=utf-8";
        if (l.endsWith(".txt") || l.endsWith(".md") || l.endsWith(".log")) return "text/plain; charset=utf-8";
        return "application/octet-stream";
    }
}
