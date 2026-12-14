package org.grasscutter.launcher;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.util.Log;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;

/**
 * Keeps the game from starting while our window is open. Android creates every screen of the app
 * through Instrumentation.newActivity; until the player pressed Start it gets an empty screen of
 * ours there instead of the game's first one. Start then opens the app's first screen again, this
 * time the real one. If the hook cannot be set, the window opens over the running game as before.
 */
final class Gate {
    /** The empty screen behind our window. */
    static final class Screen extends Activity {
        @Override
        protected void onCreate(Bundle saved) {
            super.onCreate(null);
            getWindow().setBackgroundDrawable(new ColorDrawable(Color.rgb(16, 20, 30)));
        }
    }

    private static volatile boolean closed;

    private Gate() {}

    /** Must run before Android creates the first screen. */
    static void install() {
        try {
            XposedBridge.hookMethod(Instrumentation.class.getMethod("newActivity",
                    ClassLoader.class, String.class, Intent.class), new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (!closed || Launcher.skipsWindow()) return;
                    Log.i(Launcher.TAG, "game screen held until Start: " + param.args[1]);
                    param.setResult(new Screen());
                }
            });
            closed = true;
        } catch (Throwable t) {
            Log.w(Launcher.TAG, "gate not installed: " + t);
        }
    }

    /** Lets the game start. Without an empty screen of ours the game is already running. */
    static void open(Activity activity) {
        closed = false;
        if (!(activity instanceof Screen)) return;
        Log.i(Launcher.TAG, "starting the game");
        AgpWindow.watch();
        Launcher.openGame(activity);
    }
}
