package org.grasscutter.launcher;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.IBinder;
import android.util.Log;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * Keeps the game's login window back while our window is open. The game loads on behind our
 * window and asks for its login screen after a few seconds; that start is held here and made
 * once the player pressed Start. Hooks Android's Instrumentation.execStartActivity, which every
 * activity start goes through; only the account SDK's screens are held.
 */
final class LoginHold {
    static final String SDK_PREFIX = "com.mihoyoos.sdk.";

    private static final class Start {
        Context who;
        Activity target;
        Intent intent;
        int requestCode;
        Bundle options;
    }

    private static final List<Start> held = new ArrayList<>();
    private static boolean holding;

    private LoginHold() {}

    static void install() {
        try {
            Method m = Instrumentation.class.getMethod("execStartActivity", Context.class,
                    IBinder.class, IBinder.class, Activity.class, Intent.class, int.class,
                    Bundle.class);
            XposedBridge.hookMethod(m, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    Intent intent = (Intent) param.args[4];
                    if (!holding || !isLogin(intent)) return;
                    Start s = new Start();
                    s.who = (Context) param.args[0];
                    s.target = (Activity) param.args[3];
                    s.intent = intent;
                    s.requestCode = (Integer) param.args[5];
                    s.options = (Bundle) param.args[6];
                    synchronized (held) {
                        held.add(s);
                    }
                    param.setResult(null);
                    Log.i(Launcher.TAG, "login screen held until Start: "
                            + intent.getComponent().getClassName());
                }
            });
            holding = true;
        } catch (Throwable t) {
            Log.w(Launcher.TAG, "login hold not installed: " + t);
        }
    }

    static boolean isLogin(Intent intent) {
        ComponentName c = intent == null ? null : intent.getComponent();
        return c != null && c.getClassName().startsWith(SDK_PREFIX);
    }

    /** Lets the login through and makes the starts that were held. Runs on the main thread. */
    static void release() {
        holding = false;
        List<Start> starts;
        synchronized (held) {
            starts = new ArrayList<>(held);
            held.clear();
        }
        for (Start s : starts) {
            try {
                if (s.target != null && !s.target.isFinishing()) {
                    s.target.startActivityForResult(s.intent, s.requestCode, s.options);
                } else {
                    Intent i = new Intent(s.intent);
                    if (!(s.who instanceof Activity)) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    s.who.startActivity(i, s.options);
                }
                Log.i(Launcher.TAG, "login screen started: "
                        + s.intent.getComponent().getClassName());
            } catch (Throwable t) {
                Log.e(Launcher.TAG, "held login start failed", t);
            }
        }
    }
}
