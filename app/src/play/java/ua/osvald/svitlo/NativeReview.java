package ua.osvald.svitlo;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Build;
import com.google.android.play.core.review.ReviewManagerFactory;

/** Store review is an attempt, not a promise that Play shows a prompt. */
final class NativeReview {
    static final long WAIT_MS = 21 * 24 * 60 * 60 * 1000L;
    private static boolean pending;
    private static boolean requestedThisRun;

    private static SharedPreferences prefs(Activity a) {
        return a.getSharedPreferences("native_review_v1", Activity.MODE_PRIVATE);
    }

    static void observe(Activity a) {
        SharedPreferences p = prefs(a);
        if (!p.contains("first")) p.edit().putLong("first", System.currentTimeMillis()).apply();
    }

    static boolean due(long first, long now, boolean attempted) {
        return !attempted && first > 0 && now >= first && now - first >= WAIT_MS;
    }

    private static boolean playInstall(Activity a) {
        try {
            String installer = Build.VERSION.SDK_INT >= 30
                    ? a.getPackageManager().getInstallSourceInfo(a.getPackageName()).getInstallingPackageName()
                    : a.getPackageManager().getInstallerPackageName(a.getPackageName());
            return "com.android.vending".equals(installer);
        } catch (Exception unavailable) {
            return false;
        }
    }

    static void afterInteraction(Activity a) {
        SharedPreferences p = prefs(a);
        if (pending || requestedThisRun || !due(p.getLong("first", 0), System.currentTimeMillis(),
                p.getBoolean("attempted", false))) return;
        pending = true;
        a.getWindow().getDecorView().postDelayed(() -> {
            pending = false;
            if (requestedThisRun || a.isFinishing() || a.isDestroyed() || !a.hasWindowFocus() || !playInstall(a)) return;
            requestedThisRun = true;
            try {
                com.google.android.play.core.review.ReviewManager manager = ReviewManagerFactory.create(a);
                manager.requestReviewFlow().addOnSuccessListener(a, info -> {
                    if (!a.isFinishing() && !a.isDestroyed() && a.hasWindowFocus()
                            && !p.getBoolean("attempted", false)
                            && p.edit().putBoolean("attempted", true).commit()) {
                        manager.launchReviewFlow(a, info);
                    }
                });
            } catch (RuntimeException unavailable) {
                // Never fall back to an automatic dialog or store-page redirect.
            }
        }, 1200);
    }
}
