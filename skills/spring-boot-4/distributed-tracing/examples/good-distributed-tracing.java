// Standalone decision example. Run with Java 17+ and assertions enabled (-ea).
final class TraceTags {
    static String route(String matchedPattern) {
        return matchedPattern == null || matchedPattern.isBlank() ? "UNMATCHED" : matchedPattern;
    }

    public static void main(String[] args) {
        assert route(null).equals("UNMATCHED");
        assert route("/orders/{id}").equals("/orders/{id}");
    }
}
