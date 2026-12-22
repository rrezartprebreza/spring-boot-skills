// Standalone decision example. Run with Java 17+ and assertions enabled (-ea).
final class PoolBudget {
    static int ceiling(int limit, int reserved, int peakReplicas) {
        if (peakReplicas < 1 || reserved < 0 || limit < reserved) throw new IllegalArgumentException();
        return (limit - reserved) / peakReplicas;
    }

    public static void main(String[] args) {
        assert ceiling(100, 28, 6) == 12;
        assert ceiling(100, 29, 6) == 11;
        assert ceiling(5, 4, 2) == 0; // no viable deployment at this size
    }
}
