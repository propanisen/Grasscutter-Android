package org.grasscutter.launcher;

import android.content.res.Resources;
import android.util.Log;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;

/**
 * Lets the game run under its own app id. It looks up its texts and layouts by name with the id
 * of the app, but its resource table still carries the original id; the lookup is translated.
 */
final class OwnId {
    private OwnId() {}

    static void install() {
        try {
            XposedBridge.hookMethod(Resources.class.getMethod("getIdentifier", String.class,
                    String.class, String.class), new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    param.args[0] = original((String) param.args[0]);
                    param.args[2] = original((String) param.args[2]);
                }
            });
        } catch (Throwable t) {
            Log.w(Launcher.TAG, "resource lookup not translated: " + t);
        }
    }

    /** "our.id" and "our.id:type/name" with the original id instead of ours. */
    static String original(String text) {
        if (text == null || !text.startsWith(Entry.OURS)) return text;
        String rest = text.substring(Entry.OURS.length());
        return rest.isEmpty() || rest.startsWith(":") ? Entry.GAME + rest : text;
    }
}
