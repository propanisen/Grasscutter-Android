package org.grasscutter.launcher;

import java.util.Locale;
import java.util.Set;

/** Plain-Java checks run by the build; no Android device needed. */
public final class LauncherTest {
    public static void main(String[] args) {
        String problem = Texts.check();
        if (problem != null) fail("texts: " + problem);
        expect(Texts.NAMES[Texts.forLocale(Locale.GERMANY)], "Deutsch");
        expect(Texts.NAMES[Texts.forLocale(Locale.forLanguageTag("zh-TW"))], "繁體中文");
        expect(Texts.NAMES[Texts.forLocale(Locale.forLanguageTag("zh-CN"))], "简体中文");
        expect(Texts.NAMES[Texts.forLocale(new Locale("in", "ID"))], "Bahasa Indonesia");
        expect(Texts.NAMES[Texts.forLocale(Locale.forLanguageTag("nl-NL"))], "English");
        for (int i = 0; i < Texts.CODES.length; i++) {
            Texts.set(i);
            Texts.format(Texts.ONLINE, "7.2.0", 3);
            Texts.format(Texts.CHECKING, "http://x:1");
            Texts.format(Texts.OFFLINE, "x");
        }
        Set<String> hosts = LauncherDialog.lines(" a.com\n\nb.com , c.com\r\n");
        expect(String.join("|", hosts), "a.com|b.com|c.com");
        expect(String.valueOf(Options.SWITCHES.length), "17");
        expect(OwnId.original(Entry.OURS), Entry.GAME);
        expect(OwnId.original(Entry.OURS + ":string/a"), Entry.GAME + ":string/a");
        expect(OwnId.original("android"), "android");
        expect(String.valueOf(Entry.OURS.length()), String.valueOf(Entry.GAME.length()));
        try {
            java.security.KeyFactory rsa = java.security.KeyFactory.getInstance("RSA");
            rsa.generatePublic(new java.security.spec.X509EncodedKeySpec(PasswordKey.OFFICIAL));
            rsa.generatePublic(new java.security.spec.X509EncodedKeySpec(PasswordKey.SERVER));
        } catch (Exception e) {
            fail("password keys: " + e);
        }
        expect(String.valueOf(java.util.Arrays.equals(PasswordKey.swap(PasswordKey.OFFICIAL),
                PasswordKey.SERVER)), "true");
        byte[] other = {1, 2, 3};
        expect(String.valueOf(PasswordKey.swap(other) == other), "true");
        System.out.println("LauncherTest OK");
    }

    private static void expect(String actual, String wanted) {
        if (!wanted.equals(actual)) fail("expected " + wanted + " but got " + actual);
    }

    private static void fail(String message) {
        System.err.println("LauncherTest FAILED: " + message);
        System.exit(1);
    }
}
