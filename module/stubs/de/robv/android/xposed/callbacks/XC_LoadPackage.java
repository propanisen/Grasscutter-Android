package de.robv.android.xposed.callbacks;

/** Compile-time stand-in for the Xposed API that LSPatch provides at run time. Not packaged. */
public abstract class XC_LoadPackage {
    public static final class LoadPackageParam {
        public String packageName;
        public String processName;
        public ClassLoader classLoader;
        public boolean isFirstApplication;
    }
}
