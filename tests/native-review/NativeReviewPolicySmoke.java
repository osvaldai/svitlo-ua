package ua.osvald.svitlo;

public final class NativeReviewPolicySmoke {
    public static void main(String[] args) {
        long first = 1770000000000L;
        long day = 24L * 60 * 60 * 1000;
        check(!NativeReviewPolicy.due(first, first, false), "not on first observation");
        check(!NativeReviewPolicy.due(first, first + 21 * day - 1, false), "one millisecond before threshold");
        check(NativeReviewPolicy.due(first, first + 21 * day, false), "at exactly 21 days");
        check(NativeReviewPolicy.due(first, first + 42 * day, false), "still eligible later");
        check(!NativeReviewPolicy.due(first, first + 42 * day, true), "persisted attempt suppresses another");
        check(!NativeReviewPolicy.due(0, first, false), "missing timestamp");
        check(!NativeReviewPolicy.due(first, first - 1, false), "clock moved backwards");
        System.out.println("NativeReviewPolicy: 7 checks passed");
    }

    private static void check(boolean ok, String scenario) {
        if (!ok) throw new AssertionError(scenario);
    }
}
