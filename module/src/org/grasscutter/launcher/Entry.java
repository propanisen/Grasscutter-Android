package org.grasscutter.launcher;

import android.os.Handler;
import android.os.Looper;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * Module entry, called by LSPatch inside the game process. It shows our window before the game's
 * first screen. Two hooks on Android hold the game until Start: its first screen (Gate) and, should
 * that fail, its login (LoginHold). A third one is needed for the game's own app id (OwnId), and
 * a fourth lets the server check the login password (PasswordKey).
 */
public final class Entry implements IXposedHookLoadPackage {
    static final String GAME = "com.miHoYo.GenshinImpact";
    /** The app id the build gives the game, so it can be installed next to the official one. */
    static final String OURS = "org.grasscutter.game_730";

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        String id = lpparam.packageName;
        if (!GAME.equals(id) && !OURS.equals(id)) return;
        if (lpparam.processName != null && !id.equals(lpparam.processName)) return;
        if (OURS.equals(id)) OwnId.install();
        Gate.install();
        PasswordKey.install();
        AgpWindow.guardRemoval();
        // Runs once the game's Application is created, before its first screen.
        new Handler(Looper.getMainLooper()).post(Launcher::start);
    }
}
