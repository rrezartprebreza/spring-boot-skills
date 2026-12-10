package example.contract;

import io.restassured.module.mockmvc.RestAssuredMockMvc;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ContractMutationTest {
    @AfterEach void reset() { RestAssuredMockMvc.reset(); }

    /** Invoke the actual generated assertion against an intentionally broken provider. */
    @Test void generatedContractRejectsChangedBusinessStatus() throws Exception {
        RestAssuredMockMvc.standaloneSetup(new BrokenEndpoint());
        var generated = Class.forName("example.generated.ContractVerifierTest");
        var test = generated.getDeclaredConstructor().newInstance();
        var method = generated.getMethod("validate_get_existing_order");
        assertThatThrownBy(() -> method.invoke(test))
            .hasRootCauseInstanceOf(IllegalStateException.class)
            .hasStackTraceContaining("doesn't match the JSON path")
            .hasStackTraceContaining("PLACED");
    }

    @RestController static class BrokenEndpoint {
        @GetMapping("/api/orders/42") public Map<String, Object> get() {
            return Map.of("id", 42, "status", "CANCELLED");
        }
    }
}
