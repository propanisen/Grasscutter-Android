package com.yuuki.patch;

import android.app.Activity;

/** Called by the game's login screen (SdkActivity.onCreate). */
public final class ModeDialog {
    private ModeDialog() {}

    public static void show(Activity activity) {
        ServerDialog.show(activity);
    }
}
