package com.recorderx.app.security;

/** Small native verification layer. This raises the cost of casual patching; it is not unbypassable. */
public final class NativeGuard {
    static {
        System.loadLibrary("recorderx_guard");
    }

    private NativeGuard() {}

    public static native boolean verifySigner(String actualSha256, String expectedSha256);
    public static native int guardVersion();
}
