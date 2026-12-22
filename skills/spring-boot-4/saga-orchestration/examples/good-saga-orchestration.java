// Standalone decision example. Run with Java 17+ and assertions enabled (-ea).
final class SagaDecision {
    enum State { RESERVED, PAID, RELEASING }
    enum Reply { APPROVED, DECLINED, UNKNOWN }
    static State onPayment(State state, Reply reply) {
        if (state != State.RESERVED) return state;
        return switch (reply) {
            case APPROVED -> State.PAID;
            case DECLINED -> State.RELEASING;
            case UNKNOWN -> State.RESERVED;
        };
    }

    public static void main(String[] args) {
        assert onPayment(State.RESERVED, Reply.UNKNOWN) == State.RESERVED;
        assert onPayment(State.PAID, Reply.DECLINED) == State.PAID;
        assert onPayment(State.RESERVED, Reply.DECLINED) == State.RELEASING;
    }
}
