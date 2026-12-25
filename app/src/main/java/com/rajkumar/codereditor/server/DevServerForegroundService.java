package com.rajkumar.codereditor.server;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import com.rajkumar.codereditor.MainActivity;
import com.rajkumar.codereditor.R;
import com.rajkumar.codereditor.terminal.TermuxEnvironment;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Persistent Foreground Service keeping both the Native Static Server (LocalWebServer)
 * and Full-Stack Backend Servers (Node.js / Flask / PHP / Deno) alive in background
 * so http://localhost:<port> stays reachable in BOTH the In-App Browser and External Mobile Chrome.
 */
public class DevServerForegroundService extends Service {

    private static final String TAG = "DevServerService";
    private static final String CHANNEL_ID = "codeeditor_dev_server";
    private static final int NOTIFICATION_ID = 4108;

    private static final String ACTION_START_STATIC = "com.rajkumar.codereditor.ACTION_START_STATIC";
    private static final String ACTION_START_BACKEND = "com.rajkumar.codereditor.ACTION_START_BACKEND";
    private static final String ACTION_STOP_SERVER = "com.rajkumar.codereditor.ACTION_STOP_SERVER";

    private static final String EXTRA_ROOT_DIR = "root_dir";
    private static final String EXTRA_PORT = "port";
    private static final String EXTRA_COMMAND = "command";

    public interface OutputListener {
        void onLog(String line);
    }

    private static volatile LocalWebServer staticServer;
    private static volatile Process backendProcess;
    private static volatile int activePort = 8080;
    private static volatile String activeUrl = "http://localhost:8080";
    private static volatile OutputListener backendOutputListener;

    public static void setBackendOutputListener(OutputListener listener) {
        backendOutputListener = listener;
    }

    /**
     * Synchronously ensures LocalWebServer is bound immediately AND starts ForegroundService
     * so Android keeps it alive when the user switches to external Chrome.
     */
    public static int ensureStaticServerRunning(Context context, File rootDir, int preferredPort) {
        try {
            if (staticServer == null) {
                staticServer = new LocalWebServer(rootDir);
            } else {
                staticServer.setDocumentRoot(rootDir);
            }
            if (!staticServer.isRunning()) {
                activePort = staticServer.start(preferredPort);
            } else {
                activePort = staticServer.getActivePort();
            }
            activeUrl = "http://localhost:" + activePort;

            Intent intent = new Intent(context, DevServerForegroundService.class);
            intent.setAction(ACTION_START_STATIC);
            intent.putExtra(EXTRA_ROOT_DIR, rootDir.getAbsolutePath());
            intent.putExtra(EXTRA_PORT, activePort);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent);
            } else {
                context.startService(intent);
            }
            return activePort;
        } catch (Exception e) {
            Log.e(TAG, "Failed to start LocalWebServer", e);
            return -1;
        }
    }

    public static void startBackendServer(Context context, String command, String workingDir, int port) {
        activePort = port > 0 ? port : 3000;
        activeUrl = "http://localhost:" + activePort;
        Intent intent = new Intent(context, DevServerForegroundService.class);
        intent.setAction(ACTION_START_BACKEND);
        intent.putExtra(EXTRA_COMMAND, command);
        intent.putExtra(EXTRA_ROOT_DIR, workingDir);
        intent.putExtra(EXTRA_PORT, activePort);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent);
        } else {
            context.startService(intent);
        }
    }

    public static void stopAll(Context context) {
        stopBackendProcess();
        if (staticServer != null) {
            staticServer.stop();
        }
        Intent stopIntent = new Intent(context, DevServerForegroundService.class);
        stopIntent.setAction(ACTION_STOP_SERVER);
        context.stopService(stopIntent);
    }

    public static String getActiveUrl() {
        return activeUrl;
    }

    public static int getActivePort() {
        return activePort;
    }

    public static boolean isBackendRunning() {
        if (backendProcess == null) return false;
        try {
            backendProcess.exitValue();
            return false;
        } catch (IllegalThreadStateException e) {
            return true;
        }
    }

    public static void stopBackend(Context context) {
        stopBackendProcess();
        if (staticServer == null || !staticServer.isRunning()) {
            Intent stopIntent = new Intent(context, DevServerForegroundService.class);
            stopIntent.setAction(ACTION_STOP_SERVER);
            context.stopService(stopIntent);
        }
    }

    private static synchronized void stopBackendProcess() {
        if (backendProcess != null) {
            try {
                backendProcess.destroyForcibly();
            } catch (Exception ignored) {}
            backendProcess = null;
        }
        try {
            Process kill = Runtime.getRuntime().exec(new String[]{"/system/bin/sh", "-c",
                    "pkill -f 'server\\.js' 2>/dev/null; pkill -f 'vite\\.js' 2>/dev/null; pkill -f 'concurrently' 2>/dev/null"});
            kill.waitFor();
        } catch (Exception ignored) {}
    }

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : ACTION_START_STATIC;
        if (ACTION_STOP_SERVER.equals(action)) {
            stopBackendProcess();
            if (staticServer != null) staticServer.stop();
            stopForeground(true);
            stopSelf();
            return START_NOT_STICKY;
        }

        String rootPath = intent != null ? intent.getStringExtra(EXTRA_ROOT_DIR) : null;
        int port = intent != null ? intent.getIntExtra(EXTRA_PORT, 8080) : 8080;
        activePort = port;
        activeUrl = "http://localhost:" + activePort;

        startForeground(NOTIFICATION_ID, buildNotification("Local Server Live: " + activeUrl));

        if (ACTION_START_STATIC.equals(action) && rootPath != null) {
            try {
                File rootDir = new File(rootPath);
                if (staticServer == null) {
                    staticServer = new LocalWebServer(rootDir);
                } else {
                    staticServer.setDocumentRoot(rootDir);
                }
                if (!staticServer.isRunning()) {
                    activePort = staticServer.start(port);
                    activeUrl = "http://localhost:" + activePort;
                }
            } catch (Exception e) {
                Log.e(TAG, "Error ensuring static server in service", e);
            }
        } else if (ACTION_START_BACKEND.equals(action) && intent != null) {
            String cmd = intent.getStringExtra(EXTRA_COMMAND);
            if (cmd != null && rootPath != null) {
                launchBackendInBackground(cmd, rootPath);
            }
        }

        return START_STICKY;
    }

    private void launchBackendInBackground(String rawCmd, String workingDir) {
        stopBackendProcess();
        new Thread(() -> {
            try {
                TermuxEnvironment envHelper = new TermuxEnvironment(getApplicationContext());
                Map<String, String> env = envHelper.getEnvironment();
                String wrapped = envHelper.wrapWithProot(rawCmd, workingDir);
                String shell = envHelper.getDefaultShell();
                if (shell == null || !new File(shell).exists()) {
                    shell = "/system/bin/sh";
                }

                Process p;
                try {
                    ProcessBuilder pb = new ProcessBuilder(shell, "-c", wrapped);
                    pb.directory(new File(workingDir));
                    pb.environment().putAll(env);
                    pb.redirectErrorStream(true);
                    p = pb.start();
                } catch (Exception seLinux) {
                    ProcessBuilder pb = new ProcessBuilder("/system/bin/sh", "-c", wrapped);
                    pb.directory(new File(workingDir));
                    pb.environment().putAll(env);
                    pb.redirectErrorStream(true);
                    p = pb.start();
                }

                backendProcess = p;
                notifyLog("\n\u001B[32m[Persistent DevServer Live @ " + activeUrl + "]\u001B[0m\n");
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        notifyLog(line + "\n");
                    }
                }
                int code = p.waitFor();
                notifyLog("\n\u001B[33m[DevServer exited with code " + code + "]\u001B[0m\n");
            } catch (Exception e) {
                notifyLog("\n\u001B[31m[DevServer error: " + e.getMessage() + "]\u001B[0m\n");
            }
        }, "DevServer-Backend").start();
    }

    private void notifyLog(String msg) {
        OutputListener l = backendOutputListener;
        if (l != null) {
            l.onLog(msg);
        }
    }

    private Notification buildNotification(String text) {
        Intent appIntent = new Intent(this, MainActivity.class);
        PendingIntent appPi = PendingIntent.getActivity(
                this, 0, appIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent chromeIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(activeUrl));
        PendingIntent chromePi = PendingIntent.getActivity(
                this, 1, chromeIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent stopIntent = new Intent(this, DevServerForegroundService.class);
        stopIntent.setAction(ACTION_STOP_SERVER);
        PendingIntent stopPi = PendingIntent.getService(
                this, 2, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("CodeEditor IDE Server")
                .setContentText(text)
                .setSmallIcon(R.drawable.ic_tab_browser)
                .setOngoing(true)
                .setContentIntent(appPi)
                .addAction(0, "Open in Chrome", chromePi)
                .addAction(0, "Stop", stopPi)
                .build();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID, "CodeEditor Local Server", NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("Keeps localhost web servers running for In-App Browser and Chrome.");
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) {
                nm.createNotificationChannel(ch);
            }
        }
    }

    @Override
    public void onDestroy() {
        stopBackendProcess();
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
