package org.grasscutter.launcher;

/**
 * The AnimeGamesProxy 4.6 settings shown in our window. Keys and values are the ones AGP writes
 * into its preferences (seen in its own "Export Configuration").
 */
final class Options {
    static final String SERVER = "Server";
    static final String RULE = "ProxyRule";
    static final String[] RULE_VALUES = {"NORMAL", "STRICT"};
    static final int[] RULE_TEXTS = {Texts.RULE_NORMAL, Texts.RULE_STRICT};
    static final String LIST_MODE = "AllowDenyListStatus";
    static final String[] LIST_VALUES = {"DENYLIST", "ALLOWLIST", "DISABLED"};
    static final int[] LIST_TEXTS = {Texts.LIST_DENY, Texts.LIST_ALLOW, Texts.LIST_OFF};
    /** AGP keeps one set per mode; only the one for the chosen mode is shown. */
    static final String BLACK_LIST = "BlackList";
    static final String WHITE_LIST = "WhiteList";

    /** A switch: preference key, text, our recommended value, and the page it is on. */
    static final class Switch {
        final String key;
        final int text;
        final boolean recommended;
        final boolean other;

        Switch(String key, int text, boolean recommended, boolean other) {
            this.key = key;
            this.text = text;
            this.recommended = recommended;
            this.other = other;
        }
    }

    /**
     * Recommended: what we tested with Grasscutter 7.2. The proxy and the RSA patch are needed to
     * play; skipping the network check, blocking log uploads and the old login API keep the game
     * away from the official servers. Everything else stays at AGP's default.
     */
    static final Switch[] SWITCHES = {
        new Switch("isProxyEnabled", Texts.O_PROXY, true, false),
        new Switch("isRSAPatchEnabled", Texts.O_RSA, true, false),
        new Switch("shouldBypassNetworkCheck", Texts.O_NET, true, false),
        new Switch("isLogReportingDisabled", Texts.O_LOG, true, false),
        new Switch("DisableABTest", Texts.O_AB, true, false),
        new Switch("SSLCertBypass", Texts.O_SSL, false, false),
        new Switch("isNeedFix404Error", Texts.O_404, false, false),
        new Switch("FixConnTimeout", Texts.O_TIMEOUT, false, false),
        new Switch("ChannelConfigHook", Texts.O_CHANNEL, false, false),
        new Switch("shouldTestServerReachable", Texts.O_TEST, false, true),
        new Switch("shouldBypassCaptcha", Texts.O_CAPTCHA, false, true),
        new Switch("ShowFloatingBall", Texts.O_BALL, false, true),
        new Switch("isOverlayFadeEnabledOnIdle", Texts.O_FADE, false, true),
        new Switch("shouldPauseForDialog", Texts.O_PAUSE, false, true),
        new Switch("shouldBypassRealname", Texts.O_REALNAME, false, true),
        new Switch("useDefaultTheme", Texts.O_THEME, false, true),
        new Switch("isDebug", Texts.O_DEBUG, false, true),
    };

    static final String RECOMMENDED_RULE = "NORMAL";
    static final String RECOMMENDED_LIST_MODE = "DENYLIST";

    /** AGP 4.6's own blacklist; it is used until the list is changed. */
    static final String[] DEFAULT_BLACK_LIST = {
        "localhost", "prod-noticeindex.bluearchiveyostar.com", "prod-voice.bluearchiveyostar.com",
        "prod-notice.bluearchiveyostar.com", "*.aliyun.com", "*.jpush.cn", "*.qq.com",
        "prod-clientpatch.bluearchiveyostar.com", "android.crashsight.wetest.net",
        "autopatchcn.yuanshen.com", "*.listdl.com", "autopatchhk.yuanshen.com", "ak.hycdn.cn",
        "ba.dn.nexoncdn.co.kr", "accounts.tapapis.cn", "autopatchos.starrails.com",
        "*.aliyuncs.com", "www.gstatic.com", "autopatchcn.bhsr.com", "*.anticheatexpert.com"
    };

    private Options() {}

    static int indexOf(String[] values, String value, int fallback) {
        for (int i = 0; i < values.length; i++) if (values[i].equals(value)) return i;
        return fallback;
    }
}
