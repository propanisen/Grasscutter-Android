package com.yuuki.patch;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** The server the player chose, kept between starts. */
final class ServerConfig {
    private static SharedPreferences prefs;
    private static volatile String base;
    private static final CountDownLatch confirmed = new CountDownLatch(1);

    private ServerConfig() {}

    static void load(Context ctx) {
        try {
            prefs = ctx.getSharedPreferences("gc_server", Context.MODE_PRIVATE);
            if (!host().isEmpty()) base = build(host(), port(), https());
        } catch (Throwable t) {
            Loader.log("prefs: " + t);
        }
    }

    static String host() {
        return prefs == null ? "" : prefs.getString("host", "");
    }

    static int port() {
        return prefs == null ? 8088 : prefs.getInt("port", 8088);
    }

    static boolean https() {
        return prefs != null && prefs.getBoolean("https", false);
    }

    static String build(String host, int port, boolean https) {
        return (https ? "https://" : "http://") + host + ":" + port;
    }

    /** Last confirmed or saved server, e.g. http://192.168.178.30:8088; null if none yet. */
    static String base() {
        return base;
    }

    static boolean isConfirmed() {
        return confirmed.getCount() == 0;
    }

    static void confirm(String host, int port, boolean https) {
        if (prefs != null) {
            prefs.edit()
                    .putString("host", host)
                    .putInt("port", port)
                    .putBoolean("https", https)
                    .apply();
        }
        base = build(host, port, https);
        confirmed.countDown();
        Loader.log("server confirmed: " + base);
    }

    /** Waits on worker threads until the player confirmed a server in the dialog. */
    static String awaitBase() {
        try {
            confirmed.await(10, TimeUnit.MINUTES);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        return base;
    }
}
