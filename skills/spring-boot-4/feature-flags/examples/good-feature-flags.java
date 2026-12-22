// Standalone decision example. Run with Java 17+ and assertions enabled (-ea).
final class Rollout {
    static boolean enabled(boolean allowed, boolean stopped, Integer bucket, int percent) {
        if (percent < 0 || percent > 100) throw new IllegalArgumentException();
        return allowed && !stopped && bucket != null && bucket >= 0 && bucket < percent;
    }

    public static void main(String[] args) {
        assert enabled(true, false, 4, 5);
        assert !enabled(true, false, 5, 5);
        assert !enabled(true, true, 0, 100);
        assert !enabled(false, false, 0, 100);
        assert !enabled(true, false, null, 100);
    }
}
