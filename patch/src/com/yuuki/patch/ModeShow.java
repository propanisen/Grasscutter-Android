package com.yuuki.patch;

import android.app.Activity;

/** Posted by the game's login screen (SdkActivity.onCreate); shows the server dialog if needed. */
public final class ModeShow implements Runnable {
    private final Activity a;

    public ModeShow(Activity activity) {
        this.a = activity;
    }

    @Override
    public void run() {
        ServerDialog.show(a);
    }
}
