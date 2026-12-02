package com.recorderx.app.security;

import android.content.Context;
import com.recorderx.app.BuildConfig;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;
import java.security.MessageDigest;
import java.util.Locale;

/** Local, offline release-integrity checks. Debug builds intentionally use a separate policy. */
public final class SecurityGate {
    private SecurityGate() {}

    public static boolean verify(Context context) {
        try {
            if (NativeGuard.guardVersion() != 0x52583201) return false;
            if (BuildConfig.DEBUG) return true;
            if ((context.getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) return false;

            String expected = BuildConfig.EXPECTED_SIGNER_SHA256;
            if (expected == null || expected.trim().isEmpty()) return false;
            expected = normalize(expected);
            if (expected.length() != 64) return false;

            PackageManager pm = context.getPackageManager();
            PackageInfo info;
            if (Build.VERSION.SDK_INT >= 28) {
                info = pm.getPackageInfo(context.getPackageName(), PackageManager.GET_SIGNING_CERTIFICATES);
                if (info.signingInfo == null) return false;
                Signature[] current = info.signingInfo.getApkContentsSigners();
                if (matches(current, expected)) return true;
                // Accept a legitimate signing-certificate rotation history.
                return matches(info.signingInfo.getSigningCertificateHistory(), expected);
            }
            // Defensive fallback for platform signing metadata.
            info = pm.getPackageInfo(context.getPackageName(), PackageManager.GET_SIGNATURES);
            return matches(info.signatures, expected);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean matches(Signature[] signatures, String expected) throws Exception {
        if (signatures == null) return false;
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        for (Signature signature : signatures) {
            String actual = toHex(digest.digest(signature.toByteArray()));
            if (NativeGuard.verifySigner(actual, expected)) return true;
        }
        return false;
    }

    private static String normalize(String value) {
        return value.replace(":", "").replace(" ", "").toUpperCase(Locale.ROOT);
    }

    private static String toHex(byte[] bytes) {
        StringBuilder out = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) out.append(String.format(Locale.ROOT, "%02X", b & 0xff));
        return out.toString();
    }
}
