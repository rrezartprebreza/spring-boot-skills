package example.contract;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Minimal provider mapping used by generated contract tests, not a complete order API. */
@RestController
public class OrderEndpoint {
    @GetMapping("/api/orders/42")
    public Map<String, Object> get() { return Map.of("id", 42, "status", "PLACED"); }
}
