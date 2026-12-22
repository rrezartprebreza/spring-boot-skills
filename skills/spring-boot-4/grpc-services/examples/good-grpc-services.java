// Standalone decision example. Run with Java 17+ and assertions enabled (-ea).
final class RpcBudget {
    static long childMillis(long remaining, long cap, long reserve) {
        if (reserve < 0 || cap <= 0) throw new IllegalArgumentException();
        return remaining <= reserve ? 0 : Math.min(cap, remaining - reserve);
    }

    public static void main(String[] args) {
        assert childMillis(120, 500, 20) == 100;
        assert childMillis(10, 500, 20) == 0;
        assert childMillis(900, 100, 20) == 100;
    }
}
