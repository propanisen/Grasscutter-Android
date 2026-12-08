package com.yuuki.patch;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import java.io.File;
import java.io.FileOutputStream;

/**
 * Entry point. The game calls Loader.init from ComboApplication.attachBaseContext.
 *
 * <p>The class and method names are kept from the YuukiPS clone, because the game code of that
 * APK calls them. Everything behind them is ours: the server comes from the dialog, not from a
 * built-in host.
 */
public final class Loader {
    static final String TAG = "GCPatch";
    static Context sCtx;
    static String sPkg = "?";

    private Loader() {}

    public static void init(Context ctx) {
        sCtx = ctx;
        try {
            sPkg = ctx.getPackageName();
        } catch (Throwable ignored) {
        }
        ServerConfig.load(ctx);
        try {
            // Creates Android/data/<package>/files; apps cannot create it with a plain mkdirs.
            ctx.getExternalFilesDir(null);
        } catch (Throwable t) {
            log("external files dir: " + t);
        }
        writeNativeConf();
        log("init pkg=" + sPkg + " server=" + ServerConfig.base());
        try {
            // Swaps the official RSA key for the Grasscutter key; reads gios_patch.conf itself.
            System.loadLibrary("yuukiverifyfix");
        } catch (Throwable t) {
            log("loadLibrary failed: " + t);
        }
        if (ctx instanceof Application) {
            watchActivities((Application) ctx);
        } else {
            new Handler(Looper.getMainLooper()).post(Loader::watchActivitiesLater);
        }
    }

    public static String pkg() {
        return sPkg;
    }

    /** The native key swap is skipped when its config says "official"; we never use that mode. */
    private static void writeNativeConf() {
        try {
            File conf = new File("/sdcard/Android/data/" + sPkg + "/files/gios_patch.conf");
            File dir = conf.getParentFile();
            if (dir != null) dir.mkdirs();
            try (FileOutputStream out = new FileOutputStream(conf)) {
                out.write("mode=private\n".getBytes());
            }
        } catch (Throwable t) {
            log("gios_patch.conf: " + t);
        }
    }

    /** Shows the server dialog on the first activity, before the game talks to any server. */
    private static void watchActivitiesLater() {
        Application app = application();
        if (app == null) {
            log("no Application, the dialog waits for the login screen");
            return;
        }
        watchActivities(app);
        // Android may restore the task straight into the game activity, which can resume
        // before this post runs; show the dialog on it as well.
        Activity resumed = resumedActivity();
        if (resumed != null) {
            log("already resumed " + resumed.getClass().getName());
            ServerDialog.show(resumed);
        }
    }

    private static void watchActivities(Application app) {
        app.registerActivityLifecycleCallbacks(
                new Application.ActivityLifecycleCallbacks() {
                    @Override
                    public void onActivityResumed(Activity activity) {
                        log("resumed " + activity.getClass().getName());
                        ServerDialog.show(activity);
                    }

                    @Override
                    public void onActivityCreated(Activity a, Bundle b) {}

                    @Override
                    public void onActivityStarted(Activity a) {}

                    @Override
                    public void onActivityPaused(Activity a) {}

                    @Override
                    public void onActivityStopped(Activity a) {}

                    @Override
                    public void onActivitySaveInstanceState(Activity a, Bundle b) {}

                    @Override
                    public void onActivityDestroyed(Activity a) {
                        ServerDialog.onDestroyed(a);
                    }
                });
    }

    /** The activity in front, read from ActivityThread; null if Android hides it. */
    private static Activity resumedActivity() {
        try {
            Class<?> at = Class.forName("android.app.ActivityThread");
            Object thread = at.getMethod("currentActivityThread").invoke(null);
            java.lang.reflect.Field f = at.getDeclaredField("mActivities");
            f.setAccessible(true);
            for (Object record : ((java.util.Map<?, ?>) f.get(thread)).values()) {
                Class<?> rc = record.getClass();
                java.lang.reflect.Field paused = rc.getDeclaredField("paused");
                paused.setAccessible(true);
                if (paused.getBoolean(record)) continue;
                java.lang.reflect.Field act = rc.getDeclaredField("activity");
                act.setAccessible(true);
                Object a = act.get(record);
                if (a instanceof Activity) return (Activity) a;
            }
        } catch (Throwable t) {
            log("resumed activity lookup: " + t);
        }
        return null;
    }

    private static Application application() {
        if (sCtx != null && sCtx.getApplicationContext() instanceof Application) {
            return (Application) sCtx.getApplicationContext();
        }
        try {
            return (Application)
                    Class.forName("android.app.ActivityThread")
                            .getMethod("currentApplication")
                            .invoke(null);
        } catch (Throwable t) {
            return null;
        }
    }

    static void log(String msg) {
        Log.i(TAG, msg);
        try {
            File f = new File("/sdcard/Android/data/" + sPkg + "/files/gc_patch.log");
            try (FileOutputStream out = new FileOutputStream(f, true)) {
                out.write((System.currentTimeMillis() + " " + msg + "\n").getBytes());
            }
        } catch (Throwable ignored) {
        }
    }
}
