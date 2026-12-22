// Standalone decision example. Run with Java 17+ and assertions enabled (-ea).
final class RelayClaim {
    record Claim(String token, boolean sent) {
        Claim acknowledge(String worker, boolean confirmed) {
            return !sent && confirmed && token.equals(worker) ? new Claim(token, true) : this;
        }
    }

    public static void main(String[] args) {
        var claim = new Claim("new", false);
        assert !claim.acknowledge("stale", true).sent();
        assert !claim.acknowledge("new", false).sent();
        assert claim.acknowledge("new", true).sent();
    }
}
