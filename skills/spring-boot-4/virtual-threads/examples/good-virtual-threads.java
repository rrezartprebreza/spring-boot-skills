// Standalone decision example. Run with Java 17+ and assertions enabled (-ea).
final class Admission {
    static boolean submit(java.util.concurrent.Semaphore slots, Runnable work) {
        if (!slots.tryAcquire()) return false;
        try { work.run(); return true; }
        finally { slots.release(); }
    }

    public static void main(String[] args) {
        var slots = new java.util.concurrent.Semaphore(1);
        try {
            submit(slots, () -> {
                assert !submit(slots, () -> {});
                throw new IllegalStateException();
            });
            throw new AssertionError();
        } catch (IllegalStateException expected) { assert slots.availablePermits() == 1; }
    }
}
