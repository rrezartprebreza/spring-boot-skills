// Standalone decision example. Run with Java 17+ and assertions enabled (-ea).
final class ConfigSnapshot {
    record Timeouts(int connectMs, int readMs) {
        Timeouts {
            if (connectMs < 1 || readMs < connectMs || readMs > 30000) throw new IllegalArgumentException();
        }
    }

    public static void main(String[] args) {
        var current = new java.util.concurrent.atomic.AtomicReference<>(new Timeouts(100, 500));
        try {
            current.set(new Timeouts(100, 50));
            throw new AssertionError();
        } catch (IllegalArgumentException expected) { assert current.get().readMs() == 500; }
    }
}
