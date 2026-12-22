// Standalone decision example. Run with Java 17+ and assertions enabled (-ea).
final class CitationPolicy {
    static boolean grounded(java.util.Set<String> authorizedContext, java.util.List<String> cited) {
        return !cited.isEmpty() && authorizedContext.containsAll(cited);
    }

    public static void main(String[] args) {
        var allowed = java.util.Set.of("a:42:v2");
        assert grounded(allowed, java.util.List.of("a:42:v2"));
        assert !grounded(allowed, java.util.List.of("a:42:v1"));
        assert !grounded(allowed, java.util.List.of("b:42:v2"));
        assert !grounded(allowed, java.util.List.of());
    }
}
