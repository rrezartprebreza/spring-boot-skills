import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// GOOD: this shipped slice runs in verification/contracts with explicit application fixtures.
@WebMvcTest(OrderController.class)
@Import(OrderController.class)
@ContextConfiguration(classes = SliceApplication.class)
class OrderControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean OrderService service;

    @Test @WithMockUser
    void validWriteReturnsCreated() throws Exception {
        when(service.create("sample")).thenReturn(Map.of("id", 42));
        mvc.perform(post("/api/orders").with(csrf()).contentType("application/json")
                .content("{\"name\":\"sample\"}"))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(42));
        verify(service).create("sample");
    }

    @Test @WithMockUser
    void missingCsrfDoesNotReachService() throws Exception {
        mvc.perform(post("/api/orders").contentType("application/json").content("{\"name\":\"sample\"}"))
            .andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test @WithMockUser
    void invalidBodyDoesNotReachService() throws Exception {
        mvc.perform(post("/api/orders").with(csrf()).contentType("application/json").content("{}"))
            .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test void anonymousReadRequiresAuthentication() throws Exception {
        mvc.perform(get("/api/orders")).andExpect(status().isUnauthorized());
    }
}
