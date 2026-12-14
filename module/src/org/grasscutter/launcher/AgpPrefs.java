package org.grasscutter.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.File;
import java.io.FileInputStream;
import java.util.Map;

/**
 * AnimeGamesProxy's settings. AGP keeps them as ordinary SharedPreferences inside the game's
 * data folder; we find the file by its content, so we do not depend on its name.
 */
final class AgpPrefs {
    /** The name AGP 4.6 uses; needed on a fresh install, where AGP has not written it yet. */
    static final String DEFAULT = "ModuleConfig";

    private AgpPrefs() {}

    /** The preferences file name (without .xml) that holds AGP's settings, or null. */
    static String find(Context ctx) {
        File dir = new File(ctx.getApplicationInfo().dataDir, "shared_prefs");
        File[] files = dir.listFiles();
        if (files == null) return null;
        for (File f : files) {
            String name = f.getName();
            if (!name.endsWith(".xml")) continue;
            String text = read(f);
            if (text.contains("name=\"isProxyEnabled\"") || text.contains("name=\"Server\"")) {
                return name.substring(0, name.length() - 4);
            }
        }
        return null;
    }

    /** Lists the preference files, for the log when AGP's file is not found. */
    static String list(Context ctx) {
        File dir = new File(ctx.getApplicationInfo().dataDir, "shared_prefs");
        String[] names = dir.list();
        return names == null ? "(none)" : String.join(", ", names);
    }

    static SharedPreferences open(Context ctx, String name) {
        return ctx.getSharedPreferences(name, Context.MODE_PRIVATE);
    }

    static Map<String, ?> all(SharedPreferences prefs) {
        return prefs.getAll();
    }

    private static String read(File f) {
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[(int) Math.min(f.length(), 1 << 20)];
            int n = 0;
            while (n < buf.length) {
                int r = in.read(buf, n, buf.length - n);
                if (r < 0) break;
                n += r;
            }
            return new String(buf, 0, n, "UTF-8");
        } catch (Throwable t) {
            return "";
        }
    }
}
