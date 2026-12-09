package org.grasscutter.launcher;

import android.os.Handler;
import android.os.Looper;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * Module entry, called by LSPatch inside the game process. It waits for the first game screen
 * and shows our window there; its only hook holds the login screen until Start (LoginHold).
 */
public final class Entry implements IXposedHookLoadPackage {
    static final String GAME = "com.miHoYo.GenshinImpact";

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!GAME.equals(lpparam.packageName)) return;
        if (lpparam.processName != null && !GAME.equals(lpparam.processName)) return;
        // Runs once the game's Application is created, before its first screen.
        new Handler(Looper.getMainLooper()).post(Launcher::start);
    }
}
