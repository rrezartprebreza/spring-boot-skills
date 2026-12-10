package example.contract;

import io.restassured.module.mockmvc.RestAssuredMockMvc;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;

public abstract class ContractBase {
    @BeforeEach public void setup() { RestAssuredMockMvc.standaloneSetup(new OrderEndpoint()); }
    @AfterEach public void cleanup() { RestAssuredMockMvc.reset(); }
}
