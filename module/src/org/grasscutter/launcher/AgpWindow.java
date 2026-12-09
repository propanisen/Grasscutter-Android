package org.grasscutter.launcher;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.util.List;

/**
 * Hides AnimeGamesProxy's small "--> Settings <--" box that it shows at every game start.
 * Our window already covers all of its settings, so the box is only in the way.
 */
final class AgpWindow {
    private static final String MARK = "Settings <--";
    private static final long WATCH_MS = 20000;
    private static final long STEP_MS = 150;

    private AgpWindow() {}

    /** Watches the app's windows for a while after start and hides the box when it appears. */
    static void watch() {
        final Handler main = new Handler(Looper.getMainLooper());
        final long end = SystemClock.uptimeMillis() + WATCH_MS;
        main.post(new Runnable() {
            @Override
            public void run() {
                hide();
                if (SystemClock.uptimeMillis() < end) main.postDelayed(this, STEP_MS);
            }
        });
    }

    private static void hide() {
        for (View root : roots()) {
            if (root.getVisibility() == View.VISIBLE && contains(root)) {
                root.setVisibility(View.GONE);
                Log.i(Launcher.TAG, "AGP start box hidden");
            }
        }
    }

    private static boolean contains(View view) {
        if (view instanceof TextView) {
            CharSequence text = ((TextView) view).getText();
            return text != null && text.toString().contains(MARK);
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                if (contains(group.getChildAt(i))) return true;
            }
        }
        return false;
    }

    /** All window root views of this process, read from Android's WindowManagerGlobal. */
    @SuppressWarnings("unchecked")
    private static List<View> roots() {
        try {
            Class<?> c = Class.forName("android.view.WindowManagerGlobal");
            Object global = c.getMethod("getInstance").invoke(null);
            java.lang.reflect.Field f = c.getDeclaredField("mViews");
            f.setAccessible(true);
            return new java.util.ArrayList<>((List<View>) f.get(global));
        } catch (Throwable t) {
            Log.w(Launcher.TAG, "window list: " + t);
            return java.util.Collections.emptyList();
        }
    }
}
