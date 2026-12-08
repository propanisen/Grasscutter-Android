package com.yuuki.patch;

import android.os.Looper;
import java.util.Locale;

/**
 * Sends every HoYoverse address to the chosen Grasscutter server, as the PC patch does.
 *
 * <p>The game calls rewrite from okhttp (both copies), the account web view and
 * UnityWebRequest. Nothing on the official domains is left out: login, dispatch, telemetry,
 * log upload and web pages all go to the server, which answers unknown paths with an empty OK.
 * Downloads go to the server's /mirror.
 */
public final class UrlHook {
    private static final String[] DOMAINS = {
        "yuanshen.com", "hoyoverse.com", "mihoyo.com", "hoyolab.com", "mihoyocloud.com"
    };

    private UrlHook() {}

    public static String rewrite(String url) {
        if (url == null) return null;
        try {
            String out = rewriteWith(url, currentBase());
            if (!out.equals(url)) Loader.log("URL " + url + " -> " + out);
            return out;
        } catch (Throwable t) {
            Loader.log("rewrite failed for " + url + ": " + t);
            return url;
        }
    }

    private static String currentBase() {
        String base = ServerConfig.base();
        // Worker threads wait for the dialog; the main thread must not, or the dialog hangs.
        if (!ServerConfig.isConfirmed() && Looper.myLooper() != Looper.getMainLooper()) {
            base = ServerConfig.awaitBase();
        }
        return base;
    }

    /** Pure rewrite, kept free of Android calls so it can be tested on a PC. */
    static String rewriteWith(String url, String base) {
        if (base == null) return url;
        int schemeEnd = url.indexOf("://");
        if (schemeEnd < 0) return url;
        int hostStart = schemeEnd + 3;
        int hostEnd = hostStart;
        while (hostEnd < url.length() && "/?#".indexOf(url.charAt(hostEnd)) < 0) hostEnd++;
        String authority = url.substring(hostStart, hostEnd);
        String host = authority.contains(":")
                ? authority.substring(0, authority.indexOf(':'))
                : authority;
        host = host.toLowerCase(Locale.ROOT);
        if (!isOfficial(host)) return url;
        String rest = url.substring(hostEnd);
        if (isDownload(host)) return base + "/mirror" + rest;
        return base + rest;
    }

    static boolean isOfficial(String host) {
        for (String domain : DOMAINS) {
            if (host.equals(domain) || host.endsWith("." + domain)) return true;
        }
        return false;
    }

    static boolean isDownload(String host) {
        return host.startsWith("autopatch") || host.contains("download");
    }
}
