// Standalone decision example. Run with Java 17+ and assertions enabled (-ea).
final class BatchOrder {
    static java.util.List<String> restore(java.util.List<Long> keys, java.util.Map<Long,String> scoped) {
        return keys.stream().map(scoped::get).toList();
    }

    public static void main(String[] args) {
        var values = restore(java.util.List.of(2L, 1L, 2L), java.util.Map.of(2L, "Ada"));
        assert values.equals(java.util.Arrays.asList("Ada", null, "Ada"));
    }
}
