package com.yuuki.patch;

/** Plain-Java check of the address rules; run by build.sh before building the APK. */
public final class UrlHookTest {
    private static int failures;

    public static void main(String[] args) {
        String base = "http://192.168.178.30:8088";
        expect("https://dispatchosglobal.yuanshen.com/query_region_list?version=OSRELAndroid7.2.0",
                "http://192.168.178.30:8088/query_region_list?version=OSRELAndroid7.2.0", base);
        expect("https://hk4e-sdk-os.hoyoverse.com/hk4e_global/mdk/shield/api/login",
                "http://192.168.178.30:8088/hk4e_global/mdk/shield/api/login", base);
        expect("https://log-upload-os.hoyoverse.com:443/crash/dataUpload",
                "http://192.168.178.30:8088/crash/dataUpload", base);
        expect("https://webstatic.mihoyo.com", "http://192.168.178.30:8088", base);
        expect("https://autopatchhk.yuanshen.com/client_game_res/7.2_live/output_49008628_644b3d946e"
                        + "/client/Android/res_versions_external",
                "http://192.168.178.30:8088/mirror/client_game_res/7.2_live/output_49008628_644b3d946e"
                        + "/client/Android/res_versions_external", base);
        // Not official: left alone.
        expect("http://192.168.178.30:8088/mirror/x", "http://192.168.178.30:8088/mirror/x", base);
        expect("https://example.com/yuanshen.com", "https://example.com/yuanshen.com", base);
        expect("https://notyuanshen.com/a", "https://notyuanshen.com/a", base);
        // No server chosen yet: unchanged.
        expect("https://dispatchosglobal.yuanshen.com/x", "https://dispatchosglobal.yuanshen.com/x", null);
        if (failures > 0) {
            System.err.println(failures + " UrlHook checks failed");
            System.exit(1);
        }
        System.out.println("UrlHook checks passed");
    }

    private static void expect(String in, String want, String base) {
        String got = UrlHook.rewriteWith(in, base);
        if (!want.equals(got)) {
            failures++;
            System.err.println("FAIL " + in + "\n  want " + want + "\n  got  " + got);
        }
    }
}
