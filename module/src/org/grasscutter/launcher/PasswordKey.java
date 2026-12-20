package org.grasscutter.launcher;

import android.util.Log;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;

/**
 * Lets the server check the password of an Android login. The game's login encrypts the password
 * with the official account key, which only the official servers can decrypt; the server then had
 * to let the login in without a password check. The key is swapped for the public half of the
 * server's SDK key (keys/private_key.der in Grasscutter) when the game builds it.
 */
final class PasswordKey {
    private PasswordKey() {}

    /** The official account key in the game (7.3.0), as the game keeps it in its code. */
    static final byte[] OFFICIAL = base64(
            "MIGfMA0GCSqGSIb3DQEBAQUAA4GNADCBiQKBgQDDvekdPMHN3AYhm/vktJT+YJr7cI5DcsNKqdsx5DZX0gDuWFuIjzd"
            + "wButrIYPNmRJ1G8ybDIF7oDW2eEpm5sMbL9zs9ExXCdvqrn51qELbqj0XxtMTIpaCHFSI50PfPpTFV9Xt/hmyV"
            + "wokoOXFlAEgCn+QCgGs52bFoYMtyi+xEQIDAQAB");

    /** The public half of Grasscutter's keys/private_key.der. */
    static final byte[] SERVER = base64(
            "MIGfMA0GCSqGSIb3DQEBAQUAA4GNADCBiQKBgQCER6CcohKANqzlVO5EFSWLEH5u+Y+9cpreRU7bZQRmM8YxQUuY"
            + "iXcOEf52xmjuomf8Z8kJSQ/UUDQwnkGPw9fwhq0skogn10wI12cCWRdOUyDzpBACEdk3ze8/izCPkgtysY0qXd"
            + "gBnj1+/OjueF65O3T/jR/QeQd01rV1QcQIGwIDAQAB");

    /** Plain base64 without padding errors; java.util.Base64 needs Android 8. */
    static byte[] base64(String text) {
        String abc = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        int bits = 0, n = 0;
        for (char c : text.toCharArray()) {
            int v = abc.indexOf(c);
            if (v < 0) continue;
            bits = (bits << 6) | v;
            n += 6;
            if (n >= 8) {
                n -= 8;
                out.write((bits >> n) & 0xff);
            }
        }
        return out.toByteArray();
    }

    static void install() {
        try {
            XposedBridge.hookMethod(X509EncodedKeySpec.class.getConstructor(byte[].class),
                    new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    byte[] swapped = swap((byte[]) param.args[0]);
                    if (swapped != param.args[0]) {
                        param.args[0] = swapped;
                        Log.i(Launcher.TAG, "password key set to the server's");
                    }
                }
            });
        } catch (Throwable t) {
            Log.w(Launcher.TAG, "password key not swapped: " + t);
        }
    }

    /** The server's key for the official one; any other key unchanged (the same array). */
    static byte[] swap(byte[] key) {
        return key != null && Arrays.equals(key, OFFICIAL) ? SERVER.clone() : key;
    }
}
