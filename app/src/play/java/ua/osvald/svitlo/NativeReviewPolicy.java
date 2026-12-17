package ua.osvald.svitlo;

/** Pure policy shared by the Android adapter and its standalone test. */
final class NativeReviewPolicy {
    private static final long WAIT_MS = 21 * 24 * 60 * 60 * 1000L;

    private NativeReviewPolicy() {}

    static boolean due(long first, long now, boolean attempted) {
        return !attempted && first > 0 && now >= first && now - first >= WAIT_MS;
    }
}
