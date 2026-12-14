package org.grasscutter.launcher;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Process;
import android.util.Log;
import java.util.Locale;

/** Shows our window on the first screen and restarts the game when settings changed. */
final class Launcher {
    static final String TAG = "GCLauncher";
    private static final String PREFS = "gc_launcher";
    private static Application app;
    private static boolean shown;
    private static Boolean skips;

    private Launcher() {}

    static void start() {
        app = application();
        if (app == null) {
            Log.w(TAG, "no Application, window not shown");
            return;
        }
        SharedPreferences own = prefs();
        Texts.set(own.contains("lang") ? own.getInt("lang", 0)
                : Texts.forLocale(Locale.getDefault()));
        AgpWindow.watch();
        if (skipsWindow()) {
            // This start is our own restart after saving; the player already confirmed.
            own.edit().remove("skipOnce").commit();
            Log.i(TAG, "restarted with new settings, window skipped once");
            return;
        }
        LoginHold.install();
        app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            @Override
            public void onActivityResumed(Activity activity) {
                show(activity);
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
                LauncherDialog.onDestroyed(a);
            }
        });
        Activity resumed = resumedActivity();
        if (resumed != null) show(resumed);
    }

    private static void show(Activity activity) {
        if (shown && !LauncherDialog.needsNewOwner(activity)) return;
        shown = LauncherDialog.show(activity) || shown;
    }

    /** Whether this start is our own restart after saving. Asked before and after start(). */
    static boolean skipsWindow() {
        if (skips == null) {
            Application a = app != null ? app : application();
            if (a == null) return false;
            skips = a.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .getBoolean("skipOnce", false);
        }
        return skips;
    }

    static SharedPreferences prefs() {
        return app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static Application app() {
        return app;
    }

    /** Starts the game again so AnimeGamesProxy reads the new settings at its start. */
    static void restart(Activity activity) {
        prefs().edit().putBoolean("skipOnce", true).commit();
        openGame(activity);
        // At once, on the main thread: Android waits for this process to pause its old screen
        // before it creates the new one. Any later and the new screen dies with the process.
        Process.killProcess(Process.myPid());
        System.exit(0);
    }

    /** Opens the app's first screen in a fresh task. */
    static void openGame(Activity activity) {
        Intent launch = activity.getPackageManager().getLaunchIntentForPackage(
                activity.getPackageName());
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            activity.startActivity(launch);
        }
    }

    private static Application application() {
        try {
            return (Application) Class.forName("android.app.ActivityThread")
                    .getMethod("currentApplication").invoke(null);
        } catch (Throwable t) {
            Log.w(TAG, "currentApplication: " + t);
            return null;
        }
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
            Log.w(TAG, "resumed activity lookup: " + t);
        }
        return null;
    }
}
